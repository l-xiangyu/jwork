<template>
  <!--
    方案 2 专用：write 类工具卡片（路径 + 正文同步预览）。
    由 topicToolStreamRegistry SPECIAL_TOOL_VIEWS.write_file 挂载；
    注释该注册后本组件不会被选中（退回 DefaultToolView = 方案 1）。
  -->
  <topic-tool-card
    :name="toolData.name"
    :action="actionLabel"
    :status="toolData.status"
    :loading="loading"
    variant="write_file"
    :default-expanded="loading || !!preview.preview"
    :suffix="preview.filePath"
    :has-detail="hasDetail"
  >
    <template #detail>
      <div class="write-file-detail">
        <div v-if="preview.filePath" class="file-path">{{ preview.filePath }}</div>
        <div v-if="loading && preview.preview" class="write-progress">
          已生成 {{ preview.preview.length }} 字
        </div>
        <!-- 正文流式增长时自动滚到底 -->
        <pre
          v-if="preview.preview"
          ref="previewEl"
          class="code-preview"
        >{{ preview.preview }}</pre>
        <!-- 无正文预览时展示工具结果（如「已写入 …」），避免展开空白 -->
        <pre
          v-else-if="resultText"
          class="code-preview result"
        >{{ resultText }}</pre>
        <div v-else-if="loading" class="write-waiting">正在生成内容…</div>
      </div>
    </template>
  </topic-tool-card>
</template>

<script>
import TopicToolCard from '@/components/topic/message/tools/TopicToolCard'
import {
  buildToolData,
  isToolLoading,
  parseWriteFilePreview,
  resolveToolDisplayAction,
} from '@/utils/topicToolMessage'

export default {
  name: 'WriteFileToolView',
  components: { TopicToolCard },
  props: {
    toolCall: { type: Object, default: null },
    toolResponse: { type: Object, default: null },
  },
  computed: {
    /** 统一工具展示数据 */
    toolData() { return buildToolData(this.toolCall, this.toolResponse) },
    /** 写入参数仍在流 / 工具仍在跑 */
    loading() { return isToolLoading(this.toolData) },
    /**
     * 用户可见标题：loading 用进行时，否则走统一中文标签（禁止露出 write_file）。
     * @returns {string}
     */
    actionLabel() {
      if (this.loading) return '正在写入文件…'
      return resolveToolDisplayAction(this.toolData.name, this.toolData.action || '生成文件')
    },
    /**
     * 路径 + 正文预览。
     * @returns {{ filePath: string, preview: string }}
     */
    preview() { return parseWriteFilePreview(this.toolData) },
    /**
     * 工具执行结果文案（无 content 预览时的兜底详情）。
     * @returns {string}
     */
    resultText() {
      const data = this.toolData.detail && this.toolData.detail.data
      if (data && data.result != null && String(data.result).trim()) {
        return String(data.result)
      }
      return (this.toolData.remark || '').trim()
    },
    /** 有路径/正文/结果/加载中才允许展开，避免空壳 */
    hasDetail() {
      return !!(this.preview.preview || this.preview.filePath || this.resultText || this.loading)
    },
  },
  watch: {
    // 正文增长 → 预览区自动滚到底，避免手动拖
    'preview.preview'() {
      this.$nextTick(() => this.scrollPreviewToBottom())
    },
    loading: {
      immediate: true,
      handler(val) {
        if (val) this.$nextTick(() => this.scrollPreviewToBottom())
      },
    },
  },
  methods: {
    /** 将代码预览区滚到最新一行 */
    scrollPreviewToBottom() {
      const el = this.$refs.previewEl
      if (!el) return
      el.scrollTop = el.scrollHeight
    },
  },
}
</script>

<style scoped>
.file-path { font-size: 11px; color: #6b7280; margin-bottom: 6px; word-break: break-all; }
.write-progress { font-size: 11px; color: #9ca3af; margin-bottom: 6px; }
.write-waiting { font-size: 12px; color: #9ca3af; padding: 4px 0; }
.code-preview {
  margin: 0;
  max-height: 160px;
  overflow: auto;
  font-size: 11px;
  line-height: 1.5;
  white-space: pre-wrap;
  word-break: break-word;
  font-family: 'SF Mono', Menlo, monospace;
  background: #f5f5f5;
  padding: 8px;
  border-radius: 4px;
}
.code-preview.result {
  color: #4b5563;
}
</style>
