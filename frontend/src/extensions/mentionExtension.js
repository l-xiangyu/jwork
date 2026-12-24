import Mention from '@tiptap/extension-mention'
import { Extension } from '@tiptap/core'
import { Plugin, PluginKey } from '@tiptap/pm/state'
import { getMentionNodeLabel } from '@/utils/mentionEditor'

/**
 * 默认 Mention schema 只有 id/label/mentionSuggestionChar。
 * 选技能/MCP 时插入的 type、data 若不注册会被 ProseMirror 丢掉，
 * 后端就收不到 skill/mcp mentions（表现为把 @xxx 当普通字或误当成 MCP）。
 */
const MentionWithMeta = Mention.extend({
  addAttributes() {
    const parentAttrs = typeof this.parent === 'function' ? this.parent() : {}
    return {
      ...parentAttrs,
      type: {
        default: null,
        parseHTML: (element) => element.getAttribute('data-mention-type'),
        renderHTML: (attributes) => {
          if (!attributes.type) return {}
          return { 'data-mention-type': attributes.type }
        },
      },
      data: {
        default: null,
        parseHTML: (element) => {
          const raw = element.getAttribute('data-mention-data')
          if (!raw) return null
          try {
            return JSON.parse(raw)
          } catch (e) {
            return null
          }
        },
        renderHTML: (attributes) => {
          if (!attributes.data || typeof attributes.data !== 'object') return {}
          try {
            return { 'data-mention-data': JSON.stringify(attributes.data) }
          } catch (e) {
            return {}
          }
        },
      },
    }
  },
})

/**
 * @mention 扩展工厂
 */
export function configureMention(suggestion) {
  return MentionWithMeta.configure({
    HTMLAttributes: {
      class: 'editor-mention',
      'data-mention-suggestion-char': '@',
    },
    deleteTriggerWithBackspace: true,
    renderLabel({ node }) {
      return getMentionNodeLabel(node && node.attrs)
    },
    suggestion,
  })
}

/**
 * @mention 触发跟踪器 — 独立扩展
 * 记录 lastAtInputAt / lastAtInputPos；并在按下 @ 时立刻写入，避免全选删除后触发失败
 */
export const MentionTriggerTracker = Extension.create({
  name: 'mentionTriggerTracker',
  addStorage() {
    return {}
  },
  addProseMirrorPlugins() {
    const ext = this
    return [
      new Plugin({
        key: new PluginKey('mentionTriggerTracker'),
        props: {
          handleTextInput(_view, from, _to, text) {
            const storage = ext.editor && ext.editor.storage && ext.editor.storage.mention
            if (!storage) return false
            const lastAtIndex = String(text || '').lastIndexOf('@')
            if (lastAtIndex !== -1) {
              storage.lastAtInputAt = Date.now()
              storage.lastAtInputPos = from + lastAtIndex
            }
            return false
          },
          handleKeyDown(view, event) {
            if (!event || event.key !== '@') return false
            if (event.metaKey || event.ctrlKey || event.altKey) return false
            const storage = ext.editor && ext.editor.storage && ext.editor.storage.mention
            if (!storage) return false
            const from = view.state.selection.from
            storage.lastAtInputAt = Date.now()
            storage.lastAtInputPos = from
            return false
          },
        },
      }),
    ]
  },
})

export { getMentionNodeLabel }
export default configureMention
