/**
 * useUpload — 通用文件上传 composable
 * 简化版，使用 XHR 进行文件上传
 */

import { ref } from '@vue/composition-api'

/**
 * 上传单个文件（暂存到 /api/v1/file/upload）
 * @param {File} file
 * @param {Function} onProgress
 * @returns {Promise<{key: string, name: string, size: number}>}
 */
export function uploadSingleFile(file, onProgress) {
  return new Promise(function (resolve, reject) {
    var formData = new FormData()
    formData.append('file', file)
    formData.append('storage', 'private')

    var xhr = new XMLHttpRequest()
    xhr.open('POST', '/api/v1/file/upload')

    xhr.upload.addEventListener('progress', function (e) {
      if (e.lengthComputable) {
        var percent = Math.round((e.loaded / e.total) * 100)
        if (onProgress) onProgress(percent)
      }
    })

    xhr.addEventListener('load', function () {
      if (xhr.status >= 200 && xhr.status < 300) {
        try {
          var response = JSON.parse(xhr.responseText)
          var path = (response.data && response.data.path) || response.path
          resolve({ key: path, name: file.name, size: file.size })
        } catch (e) {
          reject(new Error('Invalid response'))
        }
      } else {
        reject(new Error('Upload failed: ' + xhr.status))
      }
    })

    xhr.addEventListener('error', function () { reject(new Error('Network error')) })
    xhr.addEventListener('abort', function () { reject(new Error('Upload cancelled')) })
    xhr.send(formData)
  })
}

export function useUpload(options) {
  var opts = options || {}
  var storageType = opts.storageType || 'private'
  var onProgress = opts.onProgress
  var onSuccess = opts.onSuccess
  var onFail = opts.onFail
  var onInit = opts.onInit

  var uploading = ref(false)

  function upload(fileList) {
    var files = Array.isArray(fileList) ? fileList : [fileList]
    if (files.length === 0) {
      return Promise.resolve({ fulfilled: [], rejected: [] })
    }

    uploading.value = true

    var promises = files.map(function (fileData) {
      if (fileData.status === 'done' && fileData.result) {
        return Promise.resolve(fileData.result)
      }

      if (!fileData.file) {
        return Promise.reject(new Error('File is required'))
      }

      var cancelFn = null
      return uploadSingleFile(fileData.file, function (progress) {
        if (onProgress) onProgress(fileData, progress)
      }).then(function (result) {
        if (onSuccess) onSuccess(fileData, result)
        return result
      }).catch(function (err) {
        if (onFail) onFail(fileData, err)
        return Promise.reject({ uploadFile: fileData, message: err.message })
      })
    })

    return Promise.allSettled(promises).then(function (data) {
      uploading.value = false

      var fulfilled = data.filter(function (d) { return d.status === 'fulfilled' })
      var rejected = data.filter(function (d) { return d.status === 'rejected' })

      return { fulfilled: fulfilled, rejected: rejected }
    })
  }

  return { upload: upload, uploading: uploading }
}
