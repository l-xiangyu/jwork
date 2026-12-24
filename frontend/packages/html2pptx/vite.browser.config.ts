import { resolve } from "node:path"
import { defineConfig } from "vite"

/** 浏览器 UMD 单文件包 — 供 Vue2 / 旧 webpack 通过 <script> 加载 */
export default defineConfig({
  publicDir: false,
  build: {
    outDir: "dist-browser",
    emptyOutDir: true,
    sourcemap: true,
    minify: "esbuild",
    lib: {
      entry: resolve(__dirname, "src/index.ts"),
      name: "Html2Pptx",
      fileName: "html2pptx",
      formats: ["umd"],
    },
    rollupOptions: {
      output: {
        inlineDynamicImports: true,
      },
    },
  },
})
