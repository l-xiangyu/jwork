/**
 * 对齐原版 htmlProcessor：预览时将外链 CDN 换成本地 /slides-static，并注入 ECharts resize。
 * 用于 iframe srcdoc；有 src URL 时由 HtmlFileViewer 直接走 /api/files/ 加载。
 */

const TAILWIND_LOCAL = '/slides-static/js/tailwindcss/3.4.17/tailwind.min.js'
const ECHARTS_LOCAL = '/slides-static/js/echarts/5.6.0/echarts.min.js'

const ECHARTS_RESIZE_SHIM = `<script data-preview-echarts-resize="1">
(function () {
  var prev = window.onload;
  window.onload = function () {
    if (typeof prev === 'function') prev();
    function resizeAll() {
      if (typeof echarts === 'undefined') return;
      document.querySelectorAll('div').forEach(function (el) {
        var inst = echarts.getInstanceByDom(el);
        if (inst) inst.resize();
      });
    }
    requestAnimationFrame(function () {
      requestAnimationFrame(resizeAll);
    });
    window.addEventListener('resize', resizeAll);
  };
})();
</script>`

export function prepareHtmlForPreview(html) {
  if (!html || !String(html).trim()) return html
  let out = String(html)

  out = out.replace(
    /https:\/\/cdn\.tailwindcss\.com[^"']*/g,
    TAILWIND_LOCAL,
  )
  out = out.replace(
    /https:\/\/cdnjs\.cloudflare\.com\/ajax\/libs\/echarts\/[^"']+/g,
    ECHARTS_LOCAL,
  )

  if (out.includes('echarts.init') && !out.includes('data-preview-echarts-resize')) {
    out = out.replace(/<\/body>/i, ECHARTS_RESIZE_SHIM + '</body>')
  }

  return out
}
