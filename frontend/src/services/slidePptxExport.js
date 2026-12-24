import { apiFetch } from '@/utils/ajaxResult'

let loadingPromise = null

function loadHtml2Pptx() {
  if (window.Html2Pptx && window.Html2Pptx.exportPPTX) {
    return Promise.resolve(window.Html2Pptx)
  }
  if (!loadingPromise) {
    loadingPromise = new Promise((resolve, reject) => {
      const script = document.createElement('script')
      script.src = '/html2pptx/html2pptx.umd.cjs?v=20260625g'
      script.onload = () => {
        if (window.Html2Pptx && window.Html2Pptx.exportPPTX) {
          resolve(window.Html2Pptx)
        } else {
          reject(new Error('html2pptx 加载失败'))
        }
      }
      script.onerror = () => reject(new Error('无法加载 html2pptx 脚本'))
      document.head.appendChild(script)
    })
  }
  return loadingPromise
}

function parseSlidesFromMagicJs(content) {
  const match = content.match(/slides\s*:\s*\[([\s\S]*?)\]/)
  if (!match) return []
  const inner = match[1].trim()
  if (!inner) return []
  return inner
    .split(',')
    .map((s) => s.replace(/['"]/g, '').trim())
    .filter(Boolean)
}

async function fetchSlideHtml(projectName, slideName) {
  const q = 'project=' + encodeURIComponent(projectName) + '&file=' + encodeURIComponent(slideName)
  const resp = await apiFetch('/api/slides/raw?' + q)
  if (!resp.ok) {
    throw new Error('无法加载幻灯片: ' + slideName)
  }
  return resp.text()
}

/**
 * 浏览器端导出 PPTX — 默认 wysiwyg 整页截图，与预览所见一致。
 */
export async function exportProjectToPptx(projectName, options = {}) {
  console.info('[PPTX] 开始导出，模式=wysiwyg（所见即所得截图）')
  const { exportPPTX } = await loadHtml2Pptx()
  const magicResp = await fetch('/slides-preview/' + encodeURIComponent(projectName) + '/magic.project.js')
  if (!magicResp.ok) {
    throw new Error('无法读取项目配置 magic.project.js')
  }
  const magicJs = await magicResp.text()
  const slides = parseSlidesFromMagicJs(magicJs)
  if (!slides.length) {
    throw new Error('项目中没有幻灯片页面')
  }

  const htmlSlides = []
  for (let i = 0; i < slides.length; i++) {
    htmlSlides.push(await fetchSlideHtml(projectName, slides[i]))
    if (options.onProgress) {
      options.onProgress(i + 1, slides.length)
    }
  }

  const fileName = projectName + '.pptx'
  const handle = exportPPTX(htmlSlides, {
    fileName: fileName,
    renderStrategy: 'wysiwyg',
    skipFailedPages: false,
    logLevel: 'info',
    logger: console,
    onSlideProgress: function (info) {
      if (options.onProgress) {
        options.onProgress(info.index + 1, info.total)
      }
    },
  })
  await handle.promise
  console.info('[PPTX] 导出完成:', fileName)
  return fileName
}
