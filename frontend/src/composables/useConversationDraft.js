/**
 * useConversationDraft — 对话草稿管理 composable
 * 1:1 对齐原版 pages/chatNew/components/MessageEditor/hooks/useConversationDraft.ts
 */

import { ref, watch } from '@vue/composition-api'
import DraftService from '@/services/chat/editor/DraftService'
import store from '@/store'

export function useConversationDraft(options) {
  var editorRef = options.editorRef
  var files = options.files
  var setFiles = options.setFiles
  var setValue = options.setValue
  var setIsEmpty = options.setIsEmpty
  var conversationIdRef = options.conversationIdRef
  var topicIdRef = options.topicIdRef
  var editorReady = options.editorReady
  var settingContent = options.settingContent
  var debounceWait = options.debounceWait || 1000

  var initialized = ref(false)
  var writeDraftTimer = null

  function writeDraftSync(targetConversationId, targetTopicId) {
    try {
      var editor = (editorRef && editorRef.value) ? editorRef.value.editor : null
      if (!editor) return
      var content = editor.getJSON() || {}
      var processedFiles = files.value.map(function (file) {
        var result = {}
        var keys = Object.keys(file)
        for (var i = 0; i < keys.length; i++) {
          if (keys[i] !== 'error' && keys[i] !== 'cancel') {
            result[keys[i]] = file[keys[i]]
          }
        }
        return result
      })

      DraftService.writeDraft(targetConversationId, targetTopicId, {
        content: content,
        files: processedFiles,
      })
    } catch (error) {
      console.error('Error writing draft:', error)
    }
  }

  function writeCurrentDraft() {
    if (writeDraftTimer) clearTimeout(writeDraftTimer)
    var conversationId = typeof conversationIdRef === 'function'
      ? conversationIdRef()
      : (conversationIdRef && conversationIdRef.value)

    if (!conversationId) return

    writeDraftTimer = setTimeout(function () {
      var topicId = typeof topicIdRef === 'function'
        ? topicIdRef()
        : (topicIdRef && topicIdRef.value)
      writeDraftSync(conversationId, topicId || '')
    }, debounceWait)
  }

  function deleteDraft(conversationId, topicId) {
    DraftService.deleteDraft(conversationId, topicId)
  }

  function loadDraft(targetConversationId, targetTopicId) {
    if (!editorReady.value || settingContent.value) return

    settingContent.value = true

    try {
      if (DraftService.hasDraft(targetConversationId, targetTopicId)) {
        var draft = DraftService.getDraft(targetConversationId, targetTopicId)
        var editor = (editorRef && editorRef.value) ? editorRef.value.editor : null
        if (editor) {
          editor.commands.setContent((draft && draft.content) || '', { emitUpdate: true })
        }
        if (setValue) setValue(draft ? draft.content : undefined)

        var draftFiles = ((draft && draft.files) || [])
          .filter(function (f) { return f.file !== null })
          .map(function (f) { return Object.assign({}, f, { file: f.file }) })
        if (setFiles) setFiles(draftFiles)

        var text = editor ? editor.getText() : ''
        if (setIsEmpty) setIsEmpty(!text)
      } else {
        var editorClear = (editorRef && editorRef.value) ? editorRef.value.editor : null
        if (editorClear) {
          editorClear.chain().clearContent().run()
        }
        if (setIsEmpty) setIsEmpty(true)
        if (setValue) setValue(undefined)
        if (setFiles) setFiles([])
      }
    } catch (error) {
      console.error('Error loading draft:', error)
      var editorFallback = (editorRef && editorRef.value) ? editorRef.value.editor : null
      if (editorFallback) {
        editorFallback.chain().clearContent().run()
      }
      if (setIsEmpty) setIsEmpty(true)
      if (setValue) setValue(undefined)
      if (setFiles) setFiles([])
    } finally {
      settingContent.value = false
    }
  }

  // Watch for conversation/topic switching
  watch(
    [conversationIdRef, topicIdRef, editorReady],
    function (newValues) {
      var newConvId = newValues[0]
      var newTopicId = newValues[1]
      var ready = newValues[2]

      if (!newConvId || !ready || settingContent.value) return

      var lastConvId = store.state.editor.lastConversationId
      var lastTopicId = store.state.editor.lastTopicId

      if (initialized.value && lastConvId && (lastConvId !== newConvId || lastTopicId !== newTopicId)) {
        writeDraftSync(lastConvId, lastTopicId || '')
      }

      loadDraft(newConvId, newTopicId || '')

      store.dispatch('editor/setLastConversationId', newConvId)
      store.dispatch('editor/setLastTopicId', newTopicId || '')
      store.dispatch('editor/setConversationId', newConvId)
      store.dispatch('editor/setTopicId', newTopicId || '')

      initialized.value = true
    },
    { immediate: false }
  )

  return {
    writeCurrentDraft: writeCurrentDraft,
    deleteDraft: deleteDraft,
    writeDraftSync: writeDraftSync,
  }
}
