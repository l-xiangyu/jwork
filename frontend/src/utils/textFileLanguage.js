/**
 * 根据文件名解析语法高亮语言 — 对齐原版 getMonacoLanguageByFileName / getLanguage
 */

const EXT_TO_LANGUAGE = {
  js: 'javascript',
  jsx: 'javascript',
  ts: 'typescript',
  tsx: 'typescript',
  css: 'css',
  scss: 'scss',
  less: 'less',
  sass: 'scss',
  styl: 'css',
  json: 'json',
  xml: 'xml',
  md: 'markdown',
  markdown: 'markdown',
  py: 'python',
  java: 'java',
  c: 'c',
  cpp: 'cpp',
  h: 'c',
  hpp: 'cpp',
  cs: 'csharp',
  go: 'go',
  rb: 'ruby',
  php: 'php',
  swift: 'swift',
  kt: 'kotlin',
  rs: 'rust',
  scala: 'scala',
  sh: 'bash',
  bash: 'bash',
  sql: 'sql',
  yaml: 'yaml',
  yml: 'yaml',
  toml: 'ini',
  ini: 'ini',
  vue: 'xml',
  svelte: 'xml',
  dart: 'dart',
  r: 'r',
  lua: 'lua',
  pl: 'perl',
  pm: 'perl',
  ex: 'elixir',
  exs: 'elixir',
  erl: 'erlang',
  hrl: 'erlang',
  bat: 'dos',
  cmd: 'dos',
  ps1: 'powershell',
  dockerfile: 'dockerfile',
  makefile: 'makefile',
  txt: 'plaintext',
  log: 'plaintext',
}

/** 原版 handleFIle.ts 中归类为 code 的扩展名 */
export const CODE_FILE_EXTENSIONS = new Set([
  'js', 'jsx', 'ts', 'tsx', 'css', 'scss', 'sass', 'less', 'styl',
  'json', 'xml', 'py', 'java', 'c', 'cpp', 'cs', 'go', 'rb', 'php',
  'swift', 'kt', 'rs', 'scala', 'clj', 'cljs', 'ex', 'exs', 'erl', 'hrl',
  'pl', 'pm', 'lua', 'vim', 'bat', 'cmd', 'ps1', 'm', 'mm', 'h', 'hpp',
  'vue', 'svelte', 'dart', 'r', 'sql', 'sh', 'yaml', 'yml', 'toml', 'ini',
  'dockerfile', 'makefile',
])

/**
 * @param {string} fileName
 * @returns {string}
 */
export function getLanguageFromFileName(fileName = '') {
  const parts = fileName.split('.')
  if (parts.length < 2) return 'plaintext'
  const ext = parts.pop().toLowerCase()
  if (fileName.toLowerCase() === 'dockerfile') return 'dockerfile'
  if (fileName.toLowerCase() === 'makefile') return 'makefile'
  return EXT_TO_LANGUAGE[ext] || ext
}

/**
 * @param {string} fileName
 * @returns {boolean}
 */
export function isCodeFileName(fileName = '') {
  const lower = fileName.toLowerCase()
  if (lower === 'dockerfile' || lower === 'makefile') return true
  const parts = lower.split('.')
  if (parts.length < 2) return false
  return CODE_FILE_EXTENSIONS.has(parts.pop())
}
