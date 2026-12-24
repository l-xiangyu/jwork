<template>
  <!--
    默认工具卡片（方案 1 能力 / 方案 2 保底）：
    未在 registry 注册专用视图的工具走这里。
    方案 2 下 write 已注册 WriteFileToolView，一般不会进本组件。
  -->
  <div class="default-tool-view" data-testid="default-tool-view">
    <topic-tool-pill
      :tool-name="toolData.name"
      :action="actionLabel"
      :remark="toolData.remark"
      :loading="loading"
      :suspended="suspended"
      :show-suffix="hasDetail"
      :clickable="hasDetail"
      @click="toggleExpand"
      @suffix-click="toggleExpand"
    />
    <!-- 流式时自动展开：参数原文 + 字数，内容增长自动滚到底 -->
    <div v-if="expanded && hasDetail" ref="detailEl" class="tool-detail">
      <div v-if="loading && argsPreview" class="args-meta">
        参数生成中 · {{ argsCharCount }} 字
      </div>
      <pre v-if="detailText" class="tool-detail-text">{{ detailText }}</pre>
    </div>
  </div>
</template>

<script>
import TopicToolPill from '@/components/topic/message/tools/TopicToolPill'
import { buildToolData, isToolLoading, isToolSuspended } from '@/utils/topicToolMessage'
import { resolveToolActionLabel } from '@/utils/topicToolIconConfig'
import { formatGenericArgsPreview } from '@/utils/topicToolStreamRegistry'

export default {
  name: 'DefaultToolView',
  components: { TopicToolPill },
  props: {
    toolCall: { type: Object, default: null },
    toolResponse: { type: Object, default: null },
    defaultExpanded: { type: Boolean, default: false },
  },
  data() {
    return { expanded: this.defaultExpanded }
  },
  computed: {
    /** 统一工具展示数据结构 */
    toolData() { return buildToolData(this.toolCall, this.toolResponse) },
    /** 是否仍在执行 / 参数流式中 */
    loading() { return isToolLoading(this.toolData) },
    suspended() { return isToolSuspended(this.toolData) },
    /**
     * loading 时给用户可读状态文案（不依赖专用卡片）。
     * @returns {string}
     */
    actionLabel() {
      if (this.loading && (this.toolData.name === 'thinking' || this.toolData.name === 'agent_think')) {
        return '思考中…'
      }
      if (this.loading && (this.toolData.name === 'write_file' || this.toolData.name === 'write_to_file')) {
        return '正在生成文件…' // 方案 1 下 write 也会走到这里
      }
      if (this.loading && this.toolData.name === 'http_request') {
        return '正在获取数据…'
      }
      if (this.loading) {
        // 平台 stage / 已下发的进度主文案：优先展示，勿盖成「正在执行…」
        const preferred = String(this.toolData.action || '').trim()
        if (
          preferred
          && preferred !== this.toolData.name
          && (
            preferred.startsWith('正在')
            || /识别中|处理中|分析中|消化中|准备中/.test(preferred)
            || this.toolData.name === 'document_recognition'
          )
        ) {
          return preferred
        }
        const base = resolveToolActionLabel(
          this.toolData.name,
          this.toolData.action || '工具调用',
        )
        if (String(base).startsWith('正在')) return base
        return '正在执行…'
      }
      // 完成态：有可读 action 用 action（如「文档识别完成」），否则走标签表
      const doneAction = String(this.toolData.action || '').trim()
      if (doneAction && doneAction !== this.toolData.name) {
        return doneAction
      }
      return resolveToolActionLabel(
        this.toolData.name,
        this.toolData.action || '工具调用',
      )
    },
    /**
     * SSE tool_args 写入的累计参数原文（通用预览数据源）。
     * @returns {string}
     */
    rawArguments() {
      return (this.toolData && this.toolData.rawArguments) || ''
    },
    /**
     * 格式化后的参数预览（pretty 或原文尾部）。
     * @returns {string}
     */
    argsPreview() {
      if (!this.rawArguments) return ''
      return formatGenericArgsPreview(this.rawArguments)
    },
    /** 已接收参数字符数（UI 元信息） */
    argsCharCount() {
      return this.rawArguments.length
    },
    /**
     * 工具执行结果文案（完成后优先展示）。
     * @returns {string}
     */
    resultText() {
      const data = this.toolData.detail && this.toolData.detail.data
      if (data && data.result) return String(data.result)
      if (data && data.output) return String(data.output)
      return this.toolData.remark || ''
    },
    /**
     * 详情区正文：流式优先参数预览，结束后有结果则显示结果。
     * @returns {string}
     */
    detailText() {
      if (this.loading && this.argsPreview) return this.argsPreview // 流式中看参数在长
      if (this.argsPreview && !this.resultText) return this.argsPreview
      return this.resultText
    },
    /** 是否有可展开详情 */
    hasDetail() {
      // 文档识别 stage：进度只在 pill 副文展示，避免 ▶ 展开后又重复一行 5/40
      if (this.toolData.name === 'document_recognition' && !this.rawArguments) {
        const data = this.toolData.detail && this.toolData.detail.data
        if (!(data && (data.result || data.output))) return false
      }
      return !!(this.detailText || this.rawArguments)
    },
  },
  watch: {
    // loading 开始：自动展开，让用户看见「在干什么」
    loading: {
      immediate: true,
      handler(val) {
        if (val && this.hasDetail) this.expanded = true
      },
    },
    // 参数增长：跟滚到底（与思考区自动滚同思路）
    detailText() {
      if (!this.loading) return
      this.expanded = true
      this.$nextTick(() => this.scrollDetailToBottom())
    },
  },
  methods: {
    /** 用户点击 pill：展开/收起详情 */
    toggleExpand() {
      if (!this.hasDetail) return
      this.expanded = !this.expanded
    },
    /** 详情区滚到底，跟随参数流式增长 */
    scrollDetailToBottom() {
      const el = this.$refs.detailEl
      if (!el) return
      el.scrollTop = el.scrollHeight
    },
  },
}
</script>

<style scoped>
.default-tool-view { margin: 4px 0; max-width: 100%; }
.tool-detail {
  margin-top: 6px;
  padding: 8px 10px;
  border: 1px solid #ececf0;
  border-radius: 8px;
  background: #fafafa;
  max-height: 240px;
  overflow: auto;
}
.args-meta {
  font-size: 11px;
  color: #9ca3af;
  margin-bottom: 6px;
}
.tool-detail-text {
  margin: 0;
  font-size: 11px;
  line-height: 1.5;
  white-space: pre-wrap;
  word-break: break-word;
  font-family: 'SF Mono', Menlo, monospace;
  color: #4b5563;
}
</style>
