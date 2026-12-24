const path = require('path')
const crypto = require('crypto')

// Node 17+/OpenSSL 3 移除了 md4；旧 Webpack4/cache-loader 仍会调用。
// 不依赖 --openssl-legacy-provider（部分 Node 环境禁该 flag）。
const _createHash = crypto.createHash
crypto.createHash = (algorithm, ...rest) =>
  _createHash(algorithm === 'md4' ? 'sha256' : algorithm, ...rest)

module.exports = {
  // API 代理：将 /api/* 请求转发到 Java 后端 (port 8002)
  // 对齐原版 vite.config.ts 中的 http2Proxy 配置
  devServer: {
    proxy: {
      '/api': {
        target: 'http://localhost:8002',
        changeOrigin: true,
      },
      '/slides-static': {
        target: 'http://localhost:8002',
        changeOrigin: true,
      },
      '/slides-preview': {
        target: 'http://localhost:8002',
        changeOrigin: true,
      },
    },
  },
  configureWebpack: {
    output: {
      hashFunction: 'sha256',
    },
    resolve: {
      alias: {
        '@tiptap/pm': path.resolve(__dirname, 'node_modules/@tiptap/pm/dist'),
        '@tiptap/pm/commands': path.resolve(__dirname, 'node_modules/@tiptap/pm/dist/commands/index.cjs'),
        '@tiptap/pm/dropcursor': path.resolve(__dirname, 'node_modules/@tiptap/pm/dist/dropcursor/index.cjs'),
        '@tiptap/pm/gapcursor': path.resolve(__dirname, 'node_modules/@tiptap/pm/dist/gapcursor/index.cjs'),
        '@tiptap/pm/history': path.resolve(__dirname, 'node_modules/@tiptap/pm/dist/history/index.cjs'),
        '@tiptap/pm/inputrules': path.resolve(__dirname, 'node_modules/@tiptap/pm/dist/inputrules/index.cjs'),
        '@tiptap/pm/keymap': path.resolve(__dirname, 'node_modules/@tiptap/pm/dist/keymap/index.cjs'),
        '@tiptap/pm/model': path.resolve(__dirname, 'node_modules/@tiptap/pm/dist/model/index.cjs'),
        '@tiptap/pm/schema-list': path.resolve(__dirname, 'node_modules/@tiptap/pm/dist/schema-list/index.cjs'),
        '@tiptap/pm/state': path.resolve(__dirname, 'node_modules/@tiptap/pm/dist/state/index.cjs'),
        '@tiptap/pm/transform': path.resolve(__dirname, 'node_modules/@tiptap/pm/dist/transform/index.cjs'),
        '@tiptap/pm/view': path.resolve(__dirname, 'node_modules/@tiptap/pm/dist/view/index.cjs'),
        '@tiptap/pm/tables': path.resolve(__dirname, 'node_modules/@tiptap/pm/dist/tables/index.cjs'),
        '@tiptap/pm/changeset': path.resolve(__dirname, 'node_modules/@tiptap/pm/dist/changeset/index.cjs'),
      },
    },
  },
}
