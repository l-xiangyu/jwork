/**
 * 话题页真实消息发送 — 复用 /api/chat SSE（与 Home 相同后端）
 * 将 SSE 事件映射为话题消息列表所需结构
 */
import { sendChat, submitAnswer } from '@/api/agent'
import { genRequestId } from '@/utils/random'
import { resolveToolDisplayType } from '@/utils/topicToolMessage'
// 方案 2：流式参数 → detail.data；专用逻辑只在 registry，此处不写工具名 if
import { enrichToolArgsFromStream } from '@/utils/topicToolStreamRegistry'
import { isBulkyProgressText } from '@/utils/topicNarrationVisibility'
import { resolveToolActionLabel } from '@/utils/topicToolIconConfig'
import { applyInterruptToMessages } from '@/utils/topicInterrupt'
import {
  registerTopicChatAbort,
  clearTopicChatAbort,
} from '@/services/topic/topicChatAbortRegistry'

/** tool_call / approval 字段兼容 */
function resolveToolName(data) {
  if (!data) return 'tool'
  return data.name || data.tool || data.toolName || 'tool'
}

function resolveToolArgs(data) {
  if (!data) return {}
  return data.arguments != null ? data.arguments : (data.args || {})
}

function resolveToolMessageType(toolName) {
  if (toolName === 'init_virtual_machine') return 'init'
  if (toolName === 'thinking' || toolName === 'agent_think') return 'agent_think'
  return 'tool_call'
}

function nowSec() {
  return Math.floor(Date.now() / 1000)
}

function buildUserMessage(text, mentions, attachments, model, jsonValue) {
  const id = 'msg_' + genRequestId(10)
  const superAgent = {}
  if (mentions && mentions.length) {
    superAgent.mentions = mentions
  }
  if (model) {
    superAgent.model = {
      model_id: model,
      model_name: model,
    }
  }
  const extra = Object.keys(superAgent).length ? { super_agent: superAgent } : undefined
  let richText
  if (jsonValue && typeof jsonValue === 'object') {
    try {
      richText = { content: JSON.stringify(jsonValue) }
    } catch (e) {
      richText = undefined
    }
  }
  return {
    id,
    app_message_id: id,
    role: 'user',
    send_time: nowSec(),
    content: text,
    extra,
    rich_text: richText,
    attachments: attachments || [],
  }
}

function buildAssistantPlaceholder(topicId) {
  const id = 'msg_' + genRequestId(10) + '_assistant'
  return {
    id,
    app_message_id: id,
    correlation_id: id,
    role: 'assistant',
    status: 'running',
    topic_id: topicId,
    send_time: nowSec(),
    is_streaming: false,
    content: '',
  }
}

/** 本步思考段（与最终答复分开，互不覆盖） */
function buildReasoningMessage(topicId) {
  const id = 'msg_' + genRequestId(10) + '_reasoning'
  return {
    id,
    app_message_id: id,
    correlation_id: id,
    role: 'assistant',
    status: 'running',
    topic_id: topicId,
    send_time: nowSec(),
    is_streaming: true,
    content: '',
    reasoning_content: '',
    kind: 'reasoning',
    payload: { kind: 'reasoning' },
  }
}

/** 思考后的人话进度（不是「已完成」终答） */
function buildNarrationMessage(topicId) {
  const id = 'msg_' + genRequestId(10) + '_narration'
  return {
    id,
    app_message_id: id,
    correlation_id: id,
    role: 'assistant',
    status: 'running',
    topic_id: topicId,
    send_time: nowSec(),
    is_streaming: true,
    content: '',
    kind: 'narration',
    payload: { kind: 'narration' },
  }
}

function buildToolMessage(topicId, toolName, args, status) {
  const id = 'tool_' + genRequestId(10)
  const displayType = resolveToolDisplayType(toolName, null)
  let detailType = displayType
  if (displayType === 'write_file') detailType = 'write_to_file'
  return {
    id,
    app_message_id: id,
    role: 'tool',
    type: resolveToolMessageType(toolName),
    topic_id: topicId,
    send_time: nowSec(),
    status: status || 'running',
    tool: {
      id,
      name: toolName,
      // 统一中文标签；禁止把英文工具名写进 action
      action: resolveToolActionLabel(toolName, '工具调用'),
      status: status || 'running',
      remark: '',
      detail: {
        type: detailType,
        data: typeof args === 'string' ? { result: args } : (args || {}),
      },
    },
  }
}

function patchAssistant(messages, assistantId, patch) {
  const idx = messages.findIndex(
    (m) => m.app_message_id === assistantId || m.correlation_id === assistantId,
  )
  if (idx < 0) return messages
  const next = messages.slice()
  next[idx] = { ...next[idx], ...patch }
  return next
}

/**
 * 组发给 /api/chat 的 history 兜底。
 *
 * 注意：真正带 tool 的完整历史由服务端从落库消息组装（ChatHistoryAssembler）。
 * 这里只保留 user/assistant 文本，给「库里还没有任何消息」时救急；
 * 有落库后服务端会忽略这份残缺 history，避免模型丢了上次工具调用的 url。
 */
function buildHistory(messages) {
  // 只留人对人说的话；故意不带 role=tool（完整 tool 轨迹交给后端）
  return (messages || [])
    .filter((m) => m.role === 'user' || m.role === 'assistant')
    .filter((m) => m.kind !== 'reasoning' && !(m.payload && m.payload.kind === 'reasoning'))
    .filter((m) => m.kind !== 'narration' && !(m.payload && m.payload.kind === 'narration'))
    // 最多最近 20 条，防止请求体过大（有库时后端本来也不用这份）
    .slice(-20)
    .map((m) => ({
      role: m.role,
      // 正文可能是 string，也可能挂在 text.content
      content:
        typeof m.content === 'string'
          ? m.content
          : (m.text && m.text.content) || '',
    }))
    // 没空正文的别传，省带宽
    .filter((m) => m.content)
}

/**
 * @param {object} params
 * @param {string} params.text
 * @param {string} params.skill
 * @param {string} params.topicId
 * @param {object[]} params.messages
 * @param {string[]} [params.mcpServers]
 * @param {object[]} [params.mentions]
 * @param {object[]} [params.attachments]
 * @param {object} [params.jsonValue]
 * @param {boolean} [params.skipUserInsert]
 * @param {string} [params.model]
 * @param {Function} params.onMessagesUpdate
 * @param {Function} [params.onError]
 * @param {Function} [params.onUserInputRequired] — ({ askId, question, options, multi }) => void；不传则内置 prompt
 * @param {Function} [params.onMcpElicitationRequired] — MCP elicitation（与 ask_user 分工）
 * @param {Function} [params.onMcpSamplingRequired] — MCP sampling（两阶段确认）
 * @param {object} [params.mcpContext] — Resource/Prompt 上下文
 * @param {boolean} [params.internetSearch] — 本轮是否启用联网搜索
 * @param {Function} [params.onTurnEnd] — (reason: 'done'|'error'|'aborted') => void，供刷文件树
 * @returns {Promise<{ failed: boolean, messages: object[] }>}
 */
export async function sendTopicPageMessage({
  text,
  skill,
  topicId,
  projectId,
  model,
  messages,
  mcpServers,
  mentions,
  attachments,
  jsonValue,
  skipUserInsert = false,
  onMessagesUpdate,
  onError,
  onUserInputRequired,
  onMcpElicitationRequired,
  onMcpSamplingRequired,
  mcpContext,
  internetSearch,
  onTurnEnd,
}) {
  const trimmed = String(text || '').trim()
  if (!trimmed) {
    return { failed: true, messages: messages || [] }
  }
  if (!projectId) {
    const err = new Error('缺少 projectId，无法发起对话')
    if (onError) onError(err)
    return { failed: true, messages: messages || [], errorText: err.message }
  }

  let list = Array.isArray(messages) ? messages.slice() : []
  const userMsg = buildUserMessage(trimmed, mentions, attachments, model, jsonValue)
  // 不预插助手占位：思考段 / 工具 / 答复按 SSE 顺序追加，时间线才正确
  if (!skipUserInsert) {
    list = list.concat([userMsg])
  }
  onMessagesUpdate(list, { isStreaming: false, showLoading: true })

  let assistantContent = ''
  let currentReasoningId = null
  let currentNarrationId = null
  /** 本步已丢弃超长复述：后续 content 续写不再展示 */
  let suppressBulkyNarrationRest = false
  let answerId = null
  let failed = false
  let interrupted = false
  let errorText = ''
  let streamStopped = false
  let turnEndReason = ''
  const pendingTools = []
  /** 平台 stage 卡片（文档识别），固定一个可更新 */
  let stageCardId = null
  const sessionKey = projectId && topicId ? projectId + ':' + topicId : projectId
  const abortController = typeof AbortController !== 'undefined' ? new AbortController() : null
  if (sessionKey && abortController) {
    registerTopicChatAbort(sessionKey, abortController)
  }

  const pushUpdate = (extra = {}) => {
    onMessagesUpdate(list, {
      isStreaming: extra.isStreaming !== undefined ? extra.isStreaming : true,
      showLoading: extra.showLoading !== undefined ? extra.showLoading : true,
    })
  }

  const ensureAnswerMessage = () => {
    if (answerId) return
    const assistantMsg = buildAssistantPlaceholder(topicId)
    answerId = assistantMsg.app_message_id
    list = list.concat([assistantMsg])
  }

  const finishCurrentReasoning = (text) => {
    if (!currentReasoningId) return
    const patch = {
      status: 'finished',
      is_streaming: false,
    }
    if (text != null && String(text).trim()) {
      patch.reasoning_content = String(text).trim()
    }
    list = patchAssistant(list, currentReasoningId, patch)
    currentReasoningId = null
  }

  const finishCurrentNarration = () => {
    if (!currentNarrationId) return
    list = patchAssistant(list, currentNarrationId, {
      status: 'finished',
      is_streaming: false,
    })
    currentNarrationId = null
  }

  /** 同一步跟了工具且人话是超长/HTML：从时间线移除 */
  const discardCurrentNarration = () => {
    if (!currentNarrationId) return
    const dropId = currentNarrationId
    currentNarrationId = null
    list = list.filter((m) => m && m.app_message_id !== dropId)
  }

  /** 工具到来：短进度保留；超长复述丢弃 */
  const settleNarrationBeforeTool = () => {
    if (!currentNarrationId) return
    const cur = list.find((m) => m && m.app_message_id === currentNarrationId)
    const text = cur && (typeof cur.content === 'string' ? cur.content : '')
    if (isBulkyProgressText(text)) {
      discardCurrentNarration()
      suppressBulkyNarrationRest = true
    } else {
      finishCurrentNarration()
    }
  }

  const upsertNarration = (text) => {
    if (suppressBulkyNarrationRest) return
    const body = text != null ? String(text) : ''
    if (!currentNarrationId) {
      const msg = buildNarrationMessage(topicId)
      currentNarrationId = msg.app_message_id
      msg.content = body
      list = list.concat([msg])
    } else {
      list = patchAssistant(list, currentNarrationId, {
        content: body,
        status: 'running',
        is_streaming: true,
      })
    }
  }

  const finalizeNarrationAsAnswer = (text) => {
    if (!currentNarrationId) {
      ensureAnswerMessage()
      list = patchAssistant(list, answerId, {
        content: text,
        status: 'finished',
        is_streaming: false,
        kind: undefined,
        payload: undefined,
        model_id: model || undefined,
        model_name: model || undefined,
      })
      return
    }
    answerId = currentNarrationId
    list = patchAssistant(list, currentNarrationId, {
      content: text,
      status: 'finished',
      is_streaming: false,
      kind: undefined,
      payload: {},
      model_id: model || undefined,
      model_name: model || undefined,
    })
    currentNarrationId = null
  }

  const notifyTurnEnd = (reason) => {
    if (turnEndReason) return
    turnEndReason = reason
    if (typeof onTurnEnd === 'function') {
      try {
        onTurnEnd(reason)
      } catch (e) {
        console.warn('[TopicPageSend] onTurnEnd failed:', e)
      }
    }
  }

  const promptAskUser = (askId, question, options, multi, askIndex, askTotal) => {
    if (typeof onUserInputRequired === 'function') {
      onUserInputRequired({
        askId,
        question,
        options: options || [],
        multi: !!multi,
        askIndex: askIndex > 0 ? askIndex : 1,
        askTotal: askTotal > 0 ? askTotal : 1,
      })
      return
    }
    const hint = (options && options.length)
      ? `${question || '请回答'}\n选项: ${options.join(' / ')}`
      : (question || 'Agent 需要你回答')
    const answer = typeof window !== 'undefined'
      ? window.prompt(hint, '')
      : ''
    submitAnswer(askId, answer != null ? answer : '用户取消了回答').catch((err) => {
      console.error('[TopicPageSend] submitAnswer failed:', err)
    })
  }

  const promptMcpElicit = (payload) => {
    if (typeof onMcpElicitationRequired === 'function') {
      onMcpElicitationRequired(payload)
    }
  }
  const promptMcpSampling = (payload) => {
    if (typeof onMcpSamplingRequired === 'function') {
      onMcpSamplingRequired(payload)
    }
  }

  try {
    await sendChat(
      trimmed,
      skill || '',
      (event, data) => {
        if (streamStopped) return
        switch (event) {
          case 'stage': {
            // 平台阶段进度（非 ReAct 工具）：文档识别 / OCR
            const stageName = (data && data.name) || 'document_recognition'
            const status = (data && data.status) || 'running'
            const message = (data && data.message) || ''
            const cur = data && data.current
            const tot = data && data.total
            const fileRaw = data && data.file ? String(data.file) : ''
            const fileName = fileRaw
              ? fileRaw.split(/[/\\]/).filter(Boolean).pop()
              : ''
            const finished = status === 'done' || status === 'error'
            const msgText = String(message || '')
            // OCR 页进度仍用「识别」；普通语料消化用「抽取」，避免全员像在 OCR
            const isOcrPage = msgText.includes('页')
            const isExtract = msgText.includes('抽取')
            let action = isOcrPage ? '正在识别文档…' : (isExtract ? '正在抽取文档…' : '正在处理文档…')
            if (status === 'done') action = isExtract ? '文档抽取完成' : '文档识别完成'
            if (status === 'error') action = isExtract ? '文档抽取出错' : '文档识别出错'
            let remark = ''
            if (finished) {
              remark = msgText
                .replace(/^文档(识别|抽取)(完成|失败|出错)[：:]?\s*/, '')
                .trim()
            } else if (cur != null && tot != null) {
              const progress = isOcrPage
                ? `第 ${cur}/${tot} 页`
                : msgText.includes('准备')
                  ? `准备中 ${cur}/${tot}`
                  : `${cur}/${tot}`
              remark = fileName ? `${fileName} · ${progress}` : progress
            } else if (msgText) {
              remark = msgText.replace(/^文档(识别|抽取)[中：:\s]*/, '').trim()
            }
            if (!stageCardId) {
              const toolMsg = buildToolMessage(topicId, stageName, {}, 'running')
              stageCardId = toolMsg.app_message_id
              toolMsg.tool.action = action
              toolMsg.tool.remark = remark
              toolMsg._stage = true
              list = list.concat([toolMsg])
            } else {
              list = list.map((m) => {
                if (m.app_message_id !== stageCardId) return m
                return {
                  ...m,
                  status: finished ? 'finished' : 'running',
                  tool: {
                    ...(m.tool || {}),
                    name: stageName,
                    action,
                    remark,
                    status: finished ? 'finished' : 'running',
                  },
                }
              })
              if (finished) {
                stageCardId = null
              }
            }
            pushUpdate({ isStreaming: true, showLoading: true })
            break
          }
          case 'thinking': {
            // 新一步：短人话可再展示；上一段短进度收成 finished 留在时间线
            suppressBulkyNarrationRest = false
            finishCurrentNarration()
            const stepText = (data && data.content) || ''
            if (!currentReasoningId) {
              const reasoningMsg = buildReasoningMessage(topicId)
              currentReasoningId = reasoningMsg.app_message_id
              reasoningMsg.reasoning_content = stepText
              list = list.concat([reasoningMsg])
            } else {
              list = patchAssistant(list, currentReasoningId, {
                reasoning_content: stepText,
                status: 'running',
                is_streaming: true,
              })
            }
            pushUpdate({ isStreaming: true, showLoading: true })
            break
          }
          case 'thinking_done': {
            finishCurrentReasoning((data && data.content) || '')
            pushUpdate({ isStreaming: true, showLoading: true })
            break
          }
          case 'tool_preparing': {
            // 任意工具：名字一到就先占位；短人话保留，超长复述才撤
            finishCurrentReasoning(null)
            settleNarrationBeforeTool()
            const toolName = resolveToolName(data)
            const prepId = (data && data.id) || ('prep_' + toolName)
            const existIdx = list.findIndex((m) => m.role === 'tool'
              && m.tool && m.tool.name === toolName
              && (m.tool.status === 'running' || m.status === 'running')
              && (m._preparing || m.tool.id === prepId || m.app_message_id === prepId))
            if (existIdx < 0) {
              const toolMsg = buildToolMessage(topicId, toolName, {}, 'running')
              toolMsg._preparing = true // 标记：参数尚未完整，仍在 preparing
              if (data && data.id) {
                toolMsg.tool.id = data.id
                toolMsg.app_message_id = data.id
                toolMsg.id = data.id
              }
              pendingTools.push(toolMsg.app_message_id)
              list = list.concat([toolMsg])
            }
            pushUpdate({ isStreaming: true, showLoading: true })
            break
          }
          case 'tool_args': {
            // 通用参数流（方案 2 管道）：
            // - rawArguments：累计原文（DefaultToolView / 兜底预览）
            // - detail.data：registry enrich（write 会抠 path/content）
            finishCurrentReasoning(null)
            settleNarrationBeforeTool()
            const toolName = resolveToolName(data)
            // 统一成字符串：后端推的是累计 arguments JSON 文本
            const rawArgs = (data && typeof data.arguments === 'string')
              ? data.arguments
              : (data && data.arguments != null ? JSON.stringify(data.arguments) : '')
            const partial = enrichToolArgsFromStream(toolName, rawArgs) // 查注册表 enrich
            let argsIdx = list.findIndex((m) => m.role === 'tool'
              && m.tool && m.tool.name === toolName
              && (m._preparing || m.tool.status === 'running'))
            if (argsIdx < 0 && data && data.id) {
              argsIdx = list.findIndex((m) => m.role === 'tool'
                && ((m.tool && m.tool.id === data.id) || m.app_message_id === data.id))
            }
            if (argsIdx < 0) {
              // 尚未有 preparing 卡片：补建一条（容错乱序）
              const toolMsg = buildToolMessage(topicId, toolName, partial, 'running')
              toolMsg._preparing = true
              toolMsg.tool.detail.rawArguments = rawArgs // 原文必存
              if (data && data.id) {
                toolMsg.tool.id = data.id
                toolMsg.app_message_id = data.id
                toolMsg.id = data.id
              }
              pendingTools.push(toolMsg.app_message_id)
              list = list.concat([toolMsg])
            } else {
              // 已有卡片：就地更新 rawArguments + data 增量
              const prev = list[argsIdx]
              list = list.slice()
              list[argsIdx] = {
                ...prev,
                _preparing: true,
                tool: {
                  ...prev.tool,
                  id: (data && data.id) || prev.tool.id,
                  name: toolName,
                  status: 'running',
                  action: resolveToolActionLabel(toolName, '工具调用'),
                  detail: {
                    ...prev.tool.detail,
                    rawArguments: rawArgs, // 覆盖为最新累计全文
                    data: { ...(prev.tool.detail && prev.tool.detail.data), ...partial },
                  },
                },
              }
            }
            pushUpdate({ isStreaming: true, showLoading: true })
            break
          }
          case 'tool_call': {
            // 参数流结束、正式下发完整 tool_call：把 preparing 卡片升级为可执行态
            finishCurrentReasoning(null)
            settleNarrationBeforeTool()
            const toolName = resolveToolName(data)
            const callId = (data && data.id) || ''
            const prepIdx = list.findIndex((m) => m.role === 'tool'
              && m.tool && m.tool.name === toolName
              && (m._preparing || m.tool.status === 'running'))
            if (prepIdx >= 0) {
              const prev = list[prepIdx]
              const argsObj = resolveToolArgs(data)
              // 完整参数也落到 rawArguments，保证预览/回放一致
              const rawFromCall = typeof argsObj === 'string'
                ? argsObj
                : JSON.stringify(argsObj || {})
              list = list.slice()
              list[prepIdx] = {
                ...prev,
                _preparing: false, // 参数已齐，不再是 preparing
                tool: {
                  ...prev.tool,
                  id: callId || prev.tool.id,
                  name: toolName,
                  status: 'running',
                  detail: {
                    ...prev.tool.detail,
                    rawArguments: rawFromCall,
                    data: typeof argsObj === 'string'
                      ? enrichToolArgsFromStream(toolName, argsObj)
                      : (argsObj || {}),
                  },
                },
              }
              if (callId && pendingTools[pendingTools.length - 1] !== callId) {
                // 保持 pending 指向可被 tool_result 更新的那条
                const oldId = prev.app_message_id
                const pIdx = pendingTools.lastIndexOf(oldId)
                if (pIdx >= 0) pendingTools[pIdx] = list[prepIdx].app_message_id
              }
            } else {
              // 无 preparing（短参数可能直接 tool_call）：新建 running 卡片
              const argsObj = resolveToolArgs(data)
              const toolMsg = buildToolMessage(topicId, toolName,
                typeof argsObj === 'string' ? enrichToolArgsFromStream(toolName, argsObj) : argsObj,
                'running')
              if (typeof argsObj === 'string') {
                toolMsg.tool.detail.rawArguments = argsObj
              } else if (argsObj && typeof argsObj === 'object') {
                toolMsg.tool.detail.rawArguments = JSON.stringify(argsObj)
              }
              if (callId) {
                toolMsg.tool.id = callId
              }
              pendingTools.push(toolMsg.app_message_id)
              list = list.concat([toolMsg])
            }
            pushUpdate({ isStreaming: true, showLoading: true })
            break
          }
          case 'tool_result': {
            const resultText = (data && data.result) || ''
            if (pendingTools.length) {
              const toolId = pendingTools[pendingTools.length - 1]
              const tIdx = list.findIndex((m) => m.app_message_id === toolId)
              if (tIdx >= 0) {
                const tool = list[tIdx]
                list = list.slice()
                list[tIdx] = {
                  ...tool,
                  tool: {
                    ...tool.tool,
                    status: 'finished',
                    detail: {
                      ...tool.tool.detail,
                      data: {
                        ...(tool.tool.detail && tool.tool.detail.data),
                        result: resultText,
                      },
                    },
                  },
                }
              }
            }
            pushUpdate({ isStreaming: true, showLoading: true })
            break
          }
          case 'content':
          case 'narration':
            // 短人话进度展示；仅超长复述丢弃后的续写不再展示
            if (suppressBulkyNarrationRest) break
            finishCurrentReasoning(null)
            assistantContent = (data && data.content) || assistantContent
            upsertNarration(assistantContent)
            pushUpdate({ isStreaming: true, showLoading: true })
            break
          case 'user_input_required': {
            const askId = data && data.askId
            const question = (data && data.question) || '请回答'
            const options = Array.isArray(data && data.options) ? data.options : []
            const multi = !!(data && (data.multi === true || data.multi === 'true' || data.multi === 1))
            const askIndex = Number(data && data.askIndex) || 1
            const askTotal = Number(data && data.askTotal) || 1
            if (askId) {
              finishCurrentReasoning(null)
              finishCurrentNarration()
              suppressBulkyNarrationRest = false
              ensureAnswerMessage()
              list = patchAssistant(list, answerId, {
                status: 'suspended',
                is_streaming: true,
              })
              pushUpdate({ isStreaming: true, showLoading: true })
              promptAskUser(askId, question, options, multi, askIndex, askTotal)
            }
            break
          }
          case 'mcp_elicitation_required': {
            const elicitId = data && data.elicitId
            if (elicitId) {
              finishCurrentReasoning(null)
              finishCurrentNarration()
              suppressBulkyNarrationRest = false
              ensureAnswerMessage()
              list = patchAssistant(list, answerId, {
                status: 'suspended',
                is_streaming: true,
              })
              pushUpdate({ isStreaming: true, showLoading: true })
              promptMcpElicit(data)
            }
            break
          }
          case 'mcp_sampling_required': {
            const samplingId = data && data.samplingId
            if (samplingId) {
              finishCurrentReasoning(null)
              finishCurrentNarration()
              suppressBulkyNarrationRest = false
              ensureAnswerMessage()
              list = patchAssistant(list, answerId, {
                status: 'suspended',
                is_streaming: true,
              })
              pushUpdate({ isStreaming: true, showLoading: true })
              promptMcpSampling(data)
            }
            break
          }
          case 'done':
            assistantContent = (data && data.content) || assistantContent
            finishCurrentReasoning(null)
            suppressBulkyNarrationRest = false
            finalizeNarrationAsAnswer(assistantContent)
            pushUpdate({ isStreaming: false, showLoading: false })
            notifyTurnEnd('done')
            break
          case 'error':
            failed = true
            errorText = (data && data.message) || '发送失败'
            finishCurrentReasoning(null)
            finishCurrentNarration()
            suppressBulkyNarrationRest = false
            ensureAnswerMessage()
            list = patchAssistant(list, answerId, {
              content: assistantContent || errorText,
              status: 'error',
              is_streaming: false,
            })
            pushUpdate({ isStreaming: false, showLoading: false })
            notifyTurnEnd('error')
            if (onError) onError(new Error(errorText))
            break
          case 'suspended':
            interrupted = true
            streamStopped = true
            finishCurrentReasoning(null)
            finishCurrentNarration()
            list = applyInterruptToMessages(list)
            pushUpdate({ isStreaming: false, showLoading: false })
            break
          case 'aborted':
            interrupted = true
            streamStopped = true
            finishCurrentReasoning(null)
            finishCurrentNarration()
            list = applyInterruptToMessages(list)
            pushUpdate({ isStreaming: false, showLoading: false })
            notifyTurnEnd('aborted')
            break
          default:
            break
        }
      },
      mcpServers,
      buildHistory(messages),
      {
        projectId,
        model,
        mentions,
        attachments,
        mcpContext,
        internetSearch: internetSearch === true,
      },
      {
        signal: abortController ? abortController.signal : undefined,
        mentions,
        attachments,
        mcpContext,
        internetSearch: internetSearch === true,
      },
    )
  } catch (err) {
    if (err && err.name === 'AbortError') {
      interrupted = true
      streamStopped = true
      finishCurrentReasoning(null)
      finishCurrentNarration()
      list = applyInterruptToMessages(list)
      pushUpdate({ isStreaming: false, showLoading: false })
    } else {
      failed = true
      errorText = err && err.message ? err.message : '发送失败'
      finishCurrentReasoning(null)
      finishCurrentNarration()
      ensureAnswerMessage()
      list = patchAssistant(list, answerId, {
        content: errorText,
        status: 'error',
        is_streaming: false,
      })
      pushUpdate({ isStreaming: false, showLoading: false })
      if (onError) onError(err)
    }
  } finally {
    if (sessionKey) {
      clearTopicChatAbort(sessionKey)
    }
  }

  if (interrupted) {
    list = applyInterruptToMessages(list)
    return { failed: false, interrupted: true, messages: list, errorText: '' }
  }

  if (!failed && answerId && assistantContent) {
    list = patchAssistant(list, answerId, {
      content: assistantContent,
      status: 'finished',
      is_streaming: false,
      model_id: model || undefined,
      model_name: model || undefined,
      suggestions: [],
    })
  }

  return { failed, messages: list, errorText }
}

