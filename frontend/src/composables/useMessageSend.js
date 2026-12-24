/**
 * useMessageSend — 消息发送 composable
 * 1:1 对齐原版 pages/chatNew/components/MessageEditor/hooks/useMessageSend.ts
 */

import EditorService from '@/services/chat/editor/EditorService'

function generateRichText(jsonStr) {
  try {
    var json = JSON.parse(jsonStr)
    return extractText(json)
  } catch (e) {
    return jsonStr
  }
}

function extractText(node) {
  if (!node) return ''
  if (typeof node === 'string') return node
  if (node.text) return node.text
  if (node.content && Array.isArray(node.content)) {
    var result = ''
    for (var i = 0; i < node.content.length; i++) {
      result += extractText(node.content[i])
    }
    return result
  }
  return ''
}

export function useMessageSend(options) {
  var getSendDisabled = typeof options.sendDisabled === 'function'
    ? options.sendDisabled
    : function () { return !!options.sendDisabled }
  var getEditorJSON = options.getEditorJSON
  var uploadFilesForSend = options.uploadFilesForSend
  var onAfterSend = options.onAfterSend
  var onBeforeSend = options.onBeforeSend

  var sending = false
  var throttleTimer = null

  function handleSendWithoutCheck(jsonValue, onlyTextContent) {
    try {
      sending = true

      var json
      var onlyText
      var normalValue

      if (jsonValue !== undefined && onlyTextContent !== undefined) {
        json = jsonValue
        onlyText = onlyTextContent
        normalValue = generateRichText(JSON.stringify(json))
      } else {
        var editorContent = getEditorJSON()
        json = editorContent.json
        onlyText = editorContent.onlyText
        normalValue = generateRichText(JSON.stringify(json))
      }

      // Check long message
      if (normalValue && normalValue.length > 5000) {
        var confirmed = confirm('消息内容较长，是否继续发送？')
        if (!confirmed) return
      }

      // Before send hook
      var beforePromise = onBeforeSend ? onBeforeSend() : Promise.resolve()
      beforePromise.then(function () {
        // Upload files & transform
        return uploadFilesForSend(json).then(function (result) {
          var transformedJsonContent = result.transformedJsonContent
          var reportedFiles = result.reportedFiles
          var finalNormalValue = generateRichText(JSON.stringify(transformedJsonContent))
          var isLongMessage = (finalNormalValue || '').length > 5000

          EditorService.send({
            jsonValue: transformedJsonContent,
            normalValue: finalNormalValue,
            files: reportedFiles,
            onlyTextContent: onlyText,
            isLongMessage: isLongMessage,
          })
        }).catch(function (uploadError) {
          console.error('File upload failed:', uploadError)
        }).then(function () {
          if (onAfterSend) onAfterSend()
        })
      }).catch(function (error) {
        console.error('handleSend error:', error)
      }).finally(function () {
        sending = false
      })
    } catch (error) {
      console.error('handleSend error:', error)
      sending = false
    }
  }

  function handleSend(jsonValue, onlyTextContent) {
    if (getSendDisabled() || sending) return

    if (throttleTimer) {
      clearTimeout(throttleTimer)
    }

    throttleTimer = setTimeout(function () {
      handleSendWithoutCheck(jsonValue, onlyTextContent)
    }, 200)
  }

  return {
    handleSend: handleSend,
    handleSendWithoutCheck: handleSendWithoutCheck,
    sending: sending,
  }
}
