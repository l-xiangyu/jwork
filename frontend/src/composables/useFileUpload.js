/**
 * useFileUpload — 文件上传 composable
 * 对齐原版 + A：选文件即传到临时目录，上传中禁用发送并展示进度。
 */

import { ref } from '@vue/composition-api'
import { FileApi } from '@/api/modules/file'
import { genAppMessageId } from '@/utils/random'
import { uploadSingleFile } from './useUpload'

var nanoid = genAppMessageId

/**
 * @typedef {Object} FileData
 * @property {string} id
 * @property {string} name
 * @property {File|null} file
 * @property {number} size
 * @property {'init'|'uploading'|'done'|'error'} status
 * @property {number} progress
 * @property {{key: string, name: string, size: number}|undefined} result
 * @property {Error|undefined} error
 * @property {Function|undefined} cancel
 */

export function genFileData(file) {
  return {
    id: nanoid(),
    name: file.name,
    size: file.size,
    file: file,
    status: 'init',
    progress: 0,
  }
}

export function genPreviousFileData(item) {
  return {
    id: item.file_id,
    name: item.file_name || '',
    size: item.file_size || 0,
    file: null,
    status: 'done',
    progress: 100,
    result: {
      key: item.file_id,
      name: item.file_name || '',
      size: item.file_size || 0,
    },
  }
}

/** 列表中是否仍有未就绪附件（用于禁用发送） */
export function hasUnreadyFiles(fileList) {
  if (!fileList || !fileList.length) return false
  for (var i = 0; i < fileList.length; i++) {
    var f = fileList[i]
    if (!f) continue
    if (f.status !== 'done') return true
  }
  return false
}

function dataUrlToFile(dataUrl, fileName) {
  var parts = dataUrl.split(',')
  var header = parts[0] || ''
  var base64 = parts[1] || ''
  var mimeMatch = header.match(/data:(.+);base64/)
  var mime = (mimeMatch && mimeMatch[1]) || 'application/octet-stream'
  var binary = atob(base64)
  var len = binary.length
  var bytes = new Uint8Array(len)
  for (var i = 0; i < len; i += 1) bytes[i] = binary.charCodeAt(i)
  return new File([bytes], fileName, { type: mime })
}

function fileToBase64(file) {
  return new Promise(function (resolve, reject) {
    var reader = new FileReader()
    reader.onload = function () { resolve(reader.result) }
    reader.onerror = reject
    reader.readAsDataURL(file)
  })
}

export function useFileUpload(options) {
  var opts = options || {}
  var maxUploadCount = opts.maxUploadCount || 20
  var onFilesChange = opts.onFilesChange
  var editorRef = opts.editorRef

  var files = ref([])
  var uploading = ref(false)
  /** 并发 upload() 批次计数，避免先结束的一批把 uploading 提前置 false */
  var uploadInflight = 0

  function setFiles(list) {
    var newList = typeof list === 'function' ? list(files.value) : list
    if (newList.length > maxUploadCount) {
      files.value = newList.slice(0, maxUploadCount)
    } else {
      files.value = newList
    }
    if (onFilesChange) onFilesChange()
  }

  /** 替换数组项，保证 Vue2 对嵌套字段变更可感知 */
  function patchFileById(id, patch) {
    var next = files.value.slice()
    for (var i = 0; i < next.length; i++) {
      if (next[i].id === id) {
        next[i] = Object.assign({}, next[i], patch)
        files.value = next
        return
      }
    }
  }

  function beginUploadBatch() {
    uploadInflight += 1
    uploading.value = true
  }

  function endUploadBatch() {
    uploadInflight = Math.max(0, uploadInflight - 1)
    if (uploadInflight === 0) {
      uploading.value = false
    }
  }

  function upload(fileList) {
    var fileArr = Array.isArray(fileList) ? fileList : [fileList]
    if (fileArr.length === 0) {
      return Promise.resolve({ fulfilled: [], rejected: [] })
    }

    beginUploadBatch()

    var promises = fileArr.map(function (fileData) {
      if (fileData.status === 'done' && fileData.result) {
        return Promise.resolve(fileData.result)
      }

      if (!fileData.file) {
        return Promise.reject(new Error('File is required'))
      }

      patchFileById(fileData.id, { status: 'uploading', progress: fileData.progress || 0 })

      return uploadSingleFile(fileData.file, function (progress) {
        patchFileById(fileData.id, { status: 'uploading', progress: progress })
      }).then(function (result) {
        patchFileById(fileData.id, {
          status: 'done',
          progress: 100,
          result: result,
          error: undefined,
        })
        return result
      }).catch(function (err) {
        patchFileById(fileData.id, {
          status: 'error',
          progress: 0,
          error: err,
        })
        return Promise.reject({ uploadFile: fileData, message: err.message })
      })
    })

    return Promise.allSettled(promises).then(function (results) {
      endUploadBatch()
      var fulfilled = results.filter(function (r) { return r.status === 'fulfilled' })
      var rejected = results.filter(function (r) { return r.status === 'rejected' })
      return { fulfilled: fulfilled, rejected: rejected }
    })
  }

  /** 加入列表并立刻传到临时目录 */
  function enqueueAndUpload(items) {
    if (!items || !items.length) return Promise.resolve({ fulfilled: [], rejected: [] })
    setFiles(function (prev) { return prev.concat(items) })
    return upload(items)
  }

  function uploadFilesForSend(jsonValue) {
    // 未完成的再传；已 done 的 upload() 会直接 resolve result
    var pendingFiles = files.value.filter(function (f) { return f && f.file })
    return upload(pendingFiles).then(function (result) {
      if (result.rejected.length > 0) {
        throw new Error('File upload failed')
      }
      if (hasUnreadyFiles(files.value)) {
        throw new Error('文件仍在上传中，请稍候')
      }

      var reportedFiles = []
      var promise = Promise.resolve()
      if (result.fulfilled.length > 0) {
        promise = FileApi.reportFileUploads(
          result.fulfilled.map(function (d) {
            return {
              file_extension: (d.value.name || '').split('.').pop() || '',
              file_key: d.value.key,
              file_size: d.value.size,
              file_name: d.value.name,
            }
          })
        ).then(function (res) {
          reportedFiles = res
        })
      }

      return promise.then(function () {
        var transformed = jsonValue
        var pendingImages = []

        function findImages(content) {
          if (!content) return content
          var result = JSON.parse(JSON.stringify(content))
          if (result.attrs && result.attrs.src && !result.attrs.file_id) {
            pendingImages.push({ node: result, src: result.attrs.src, name: result.attrs.file_name || ('image_' + Date.now()) })
          }
          if (result.content && Array.isArray(result.content)) {
            result.content = result.content.map(findImages)
          }
          return result
        }

        if (jsonValue) {
          transformed = findImages(jsonValue)
        }

        if (pendingImages.length === 0) {
          return { transformedJsonContent: transformed, reportedFiles: reportedFiles }
        }

        // 编辑器内嵌图片仍在发送时上传（与附件芯片分流）
        var imagePromises = pendingImages.map(function (entry) {
          if (entry.src.startsWith('data:')) {
            return Promise.resolve(dataUrlToFile(entry.src, entry.name))
          }
          return fetch(entry.src).then(function (res) { return res.blob() }).then(function (blob) {
            return new File([blob], entry.name, { type: blob.type })
          })
        })

        return Promise.all(imagePromises).then(function (imageFiles) {
          var imageItems = imageFiles.map(genFileData)
          return upload(imageItems).then(function (imgResult) {
            if (imgResult.rejected.length > 0) throw new Error('Image upload failed')

            return FileApi.reportFileUploads(
              imgResult.fulfilled.map(function (d, idx) {
                var file = imageFiles[idx]
                return {
                  file_extension: (file.type.split('/').pop() || ''),
                  file_key: d.value.key,
                  file_size: d.value.size,
                  file_name: d.value.name,
                }
              })
            ).then(function (imgReports) {
              pendingImages.forEach(function (entry, idx) {
                var file = imageFiles[idx]
                var res = imgReports[idx]
                var node = entry.node
                node.attrs = Object.assign({}, node.attrs, {
                  src: '',
                  file_id: (res && res.file_id) || '',
                  file_extension: (file.type.split('/').pop() || ''),
                  file_size: file.size,
                  file_name: file.name,
                })
              })
              return { transformedJsonContent: transformed, reportedFiles: reportedFiles }
            })
          })
        })
      })
    })
  }

  function onFileChange(fileList) {
    var editor = editorRef && editorRef.value ? editorRef.value.editor : null
    if (!editor) {
      var items = Array.from(fileList || []).map(genFileData)
      enqueueAndUpload(items)
      return
    }

    var imageExts = ['png', 'gif', 'jpg', 'jpeg', 'svg', 'webp']
    var imageFiles = []
    var otherFiles = []

    for (var i = 0; i < fileList.length; i++) {
      var file = fileList[i]
      var ext = (file.name.split('.').pop() || '').toLowerCase()
      if (imageExts.indexOf(ext) !== -1 || (file.type && file.type.indexOf('image/') === 0)) {
        imageFiles.push(file)
      } else {
        otherFiles.push(file)
      }
    }

    if (imageFiles.length > 0 && editor) {
      var pos = editor.state.selection.$from.pos || 0
      var imageInsertPromises = imageFiles.map(function (imgFile) {
        var imgExt = (imgFile.type.split('/').pop() || '')
        return fileToBase64(imgFile).then(function (src) {
          editor.commands.insertContentAt(pos, {
            type: 'image',
            attrs: {
              src: src,
              file_name: imgFile.name,
              file_size: imgFile.size,
              file_extension: imgExt,
            },
          })
        })
      })
      Promise.all(imageInsertPromises).then(function () {
        editor.commands.focus(pos + imageFiles.length)
      })
    }

    if (otherFiles.length > 0) {
      enqueueAndUpload(otherFiles.map(genFileData))
    }

    if (editor) { editor.chain().focus().run() }
  }

  function handlePasteFileFail(errors) {
    var fileList = []
    for (var i = 0; i < errors.length; i++) {
      var error = errors[i]
      if (error.reason === 'type' && error.file instanceof File) {
        fileList.push(genFileData(error.file))
      }
    }
    if (fileList.length > 0) {
      enqueueAndUpload(fileList)
    }
  }

  function onDrop(e) {
    e.stopPropagation()
    e.preventDefault()
    var dt = e.dataTransfer
    onFileChange(dt ? dt.files : [])
  }

  function onDragOver(e) {
    e.stopPropagation()
    e.preventDefault()
  }

  return {
    files: files,
    setFiles: setFiles,
    uploading: uploading,
    upload: upload,
    enqueueAndUpload: enqueueAndUpload,
    uploadFilesForSend: uploadFilesForSend,
    onFileChange: onFileChange,
    handlePasteFileFail: handlePasteFileFail,
    onDrop: onDrop,
    onDragOver: onDragOver,
  }
}
