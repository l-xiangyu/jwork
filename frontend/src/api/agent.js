import request from './request'
import { readFetchJson, unwrapAjaxList, unwrapAjaxObject, apiFetch } from '@/utils/ajaxResult'

// 发送聊天消息（SSE 流式）
export function sendChat(message, skill, onEvent, mcpServers, history, context, options) {
  const opts = options && typeof options === 'object' ? options : {}
  const payload = { message, skill }
  if (Array.isArray(mcpServers)) {
    payload.mcp_servers = mcpServers
  }
  if (Array.isArray(history) && history.length > 0) {
    payload.history = history
  }
  if (context && typeof context === 'object') {
    if (context.projectId) payload.project_id = context.projectId
    if (context.model) payload.model = context.model
  }
  if (Array.isArray(opts.mentions) && opts.mentions.length > 0) {
    payload.mentions = opts.mentions
  } else if (context && Array.isArray(context.mentions) && context.mentions.length > 0) {
    payload.mentions = context.mentions
  }
  if (Array.isArray(opts.attachments) && opts.attachments.length > 0) {
    payload.attachments = opts.attachments
  } else if (context && Array.isArray(context.attachments) && context.attachments.length > 0) {
    payload.attachments = context.attachments
  }
  if (opts.mcpContext && typeof opts.mcpContext === 'object') {
    payload.mcp_context = opts.mcpContext
  } else if (context && context.mcpContext && typeof context.mcpContext === 'object') {
    payload.mcp_context = context.mcpContext
  }
  if (opts.internetSearch === true || opts.internet_search === true
      || (context && (context.internetSearch === true || context.internet_search === true))) {
    payload.internet_search = true
  } else if (opts.internetSearch === false || opts.internet_search === false
      || (context && (context.internetSearch === false || context.internet_search === false))) {
    payload.internet_search = false
  }
  return apiFetch('/api/chat', {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify(payload),
    signal: opts.signal,
  }).then(async (response) => {
    if (!response.ok) {
      onEvent('error', { message: '请求失败: ' + response.status })
      return
    }
    const reader = response.body.getReader()
    const decoder = new TextDecoder()
    let buffer = ''
    let currentEvent = ''
    let currentData = ''
    const eventQueue = []
    let rafPending = false

    const flushEvents = () => {
      rafPending = false
      while (eventQueue.length > 0) {
        const item = eventQueue.shift()
        onEvent(item.event, item.data)
      }
    }

    const dispatchEvent = (event, data) => {
      if (event === 'user_input_required' || event === 'approval_required') {
        if (rafPending) {
          flushEvents()
        }
        onEvent(event, data)
        return
      }
      eventQueue.push({ event, data })
      if (!rafPending) {
        rafPending = true
        if (typeof window !== 'undefined' && window.requestAnimationFrame) {
          window.requestAnimationFrame(flushEvents)
        } else {
          flushEvents()
        }
      }
    }

    const consumeLine = (line) => {
      if (line.startsWith('event:')) {
        currentEvent = line.slice(line.indexOf(':') + 1).trim()
      } else if (line.startsWith('data:')) {
        currentData = line.slice(line.indexOf(':') + 1).trim()
      } else if (line === '' && currentEvent && currentData) {
        try {
          dispatchEvent(currentEvent, JSON.parse(currentData))
        } catch (e) {
          console.log('SSE parse error:', e, currentEvent, currentData)
        }
        currentEvent = ''
        currentData = ''
      }
    }

    while (true) {
      const { done, value } = await reader.read()
      if (done) {
        buffer += decoder.decode()
        if (buffer) {
          const rest = buffer.split('\n')
          buffer = ''
          for (const line of rest) {
            consumeLine(line)
          }
          if (currentEvent && currentData) {
            consumeLine('')
          }
        }
        break
      }

      buffer += decoder.decode(value, { stream: true })
      const lines = buffer.split('\n')
      buffer = lines.pop() || ''
      for (const line of lines) {
        consumeLine(line)
      }
    }

    flushEvents()
  }).catch((err) => {
    if (err && err.name === 'AbortError') {
      onEvent('aborted', { aborted: true })
      return { aborted: true }
    }
    onEvent('error', { message: '连接错误: ' + err.message })
    return { failed: true }
  })
}

/** 中断当前项目 AI 生成（仅 project_id，D20） */
export async function interruptChat(projectId) {
  const response = await apiFetch('/api/chat/interrupt', {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ project_id: projectId }),
  })
  return readFetchJson(response, '中断请求失败')
}

/**
 * ask_user 提交回答，唤醒引擎继续 SSE。
 * @param {string} askId
 * @param {string} answer
 */
export async function submitAnswer(askId, answer) {
  const response = await apiFetch('/api/answer', {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({
      askId,
      answer: answer != null ? String(answer) : '',
    }),
  })
  return readFetchJson(response, '提交回答失败')
}

// 提交审批结果
export function submitApproval(requestId, approved) {
  return request.post('/approve', { requestId, approved: approved ? 'true' : 'false' })
}

// 获取市场列表
export function getMarketplace() {
  return request.get('/marketplace').then(unwrapAjaxList)
}

// 获取当前用户创建的自定义员工
export function getCustomEmployees() {
  return request.get('/admin/employees/list').then((res) => unwrapAjaxList(res, 'employees'))
}

// 获取当前用户雇佣的生效员工
export function getHiredEmployees() {
  return request.get('/employees/hired').then(unwrapAjaxList)
}

// 获取技能市场
export function getSkillMarket() {
  return request.get('/skillmarket').then((res) => unwrapAjaxList(res))
}

// 获取 MCP 服务器列表
export function getMcpServers() {
  return request.get('/mcp/servers').then((res) => unwrapAjaxList(res))
}

/** MCP resources/list */
export function getMcpResources(serverName) {
  const params = {}
  if (serverName) params.server_name = serverName
  return request.get('/mcp/resources', { params }).then((res) => unwrapAjaxList(res))
}

/** MCP resources/read */
export function readMcpResource(serverName, uri) {
  return request.post('/mcp/resources/read', { server_name: serverName, uri }).then((res) => unwrapAjaxObject(res))
}

/** MCP prompts/list */
export function getMcpPrompts(serverName) {
  const params = {}
  if (serverName) params.server_name = serverName
  return request.get('/mcp/prompts', { params }).then((res) => unwrapAjaxList(res))
}

/** MCP prompts/get */
export function getMcpPrompt(serverName, promptName, argumentsObj) {
  return request.post('/mcp/prompts/get', {
    server_name: serverName,
    prompt_name: promptName,
    arguments: argumentsObj || {},
  }).then((res) => unwrapAjaxObject(res))
}

/** MCP elicitation 回复（与 /api/answer 分工） */
export async function answerMcpElicitation(elicitId, action, content) {
  const response = await apiFetch('/api/mcp/elicit/answer', {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({
      elicitId,
      action: action || 'cancel',
      content: content || {},
    }),
  })
  return readFetchJson(response)
}

/** MCP sampling 两阶段确认 */
export async function answerMcpSampling(samplingId, action, content) {
  const response = await apiFetch('/api/mcp/sampling/answer', {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({
      samplingId,
      action: action || 'cancel',
      content: content || {},
    }),
  })
  return readFetchJson(response)
}

/**
 * 管理端内置员工列表（GET /api/admin/agents）。
 *
 * @param {string} [status] published / deprecated
 */
export function fetchAdminAgents(status) {
  const params = { publisher: 'system' }
  if (status) params.status = status
  return request.get('/admin/agents', { params }).then((res) => {
    const list = unwrapAjaxObject(res, 'agents')
    return Array.isArray(list) ? list : []
  })
}

/**
 * 发布/下架内置员工（POST /api/admin/agents）。
 *
 * @param {string} agentCode
 * @param {'publish'|'deprecate'} action
 */
export function toggleAgentStatus(agentCode, action) {
  return request.post('/admin/agents', { agentCode, action })
}

// 获取审批历史
export function getApprovalHistory() {
  return request.get('/approval/history')
}
