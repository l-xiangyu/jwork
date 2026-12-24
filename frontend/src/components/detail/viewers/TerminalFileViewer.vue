<template>
  <div class="terminal-file-viewer" data-testid="terminal-file-viewer">
    <div class="terminal-screen">
      <div v-if="commandLines.length" class="terminal-command-block">
        <div
          v-for="(line, index) in commandLines"
          :key="'cmd-' + index"
          class="terminal-line"
        >
          <template v-if="line.startsWith('#')">
            <span class="terminal-comment">{{ line }}</span>
          </template>
          <template v-else>
            <span class="terminal-prompt">$</span>
            <span class="terminal-command">{{ line }}</span>
          </template>
        </div>
      </div>
      <pre v-if="output" class="terminal-output">{{ output }}</pre>
      <div v-if="hasExitCode" class="terminal-exit">
        Exit code:
        <span :class="exitCode === 0 ? 'exit-success' : 'exit-error'">{{ exitCode }}</span>
      </div>
      <div v-if="!command && !output" class="viewer-empty" data-testid="terminal-empty">
        暂无终端输出
      </div>
    </div>
  </div>
</template>

<script>
export default {
  name: 'TerminalFileViewer',
  props: {
    data: { type: Object, default: () => ({}) },
  },
  computed: {
    command() {
      return (this.data && this.data.command) || ''
    },
    output() {
      return (this.data && this.data.output) || ''
    },
    exitCode() {
      const code = this.data && (this.data.exit_code != null ? this.data.exit_code : this.data.exitCode)
      return code
    },
    hasExitCode() {
      return this.exitCode !== undefined && this.exitCode !== null && this.exitCode !== ''
    },
    commandLines() {
      if (!this.command) return []
      return this.command.split('\n').filter((line, index, arr) => line.trim() || index < arr.length - 1)
    },
  },
}
</script>

<style scoped>
.terminal-file-viewer {
  height: 100%;
  min-height: 0;
  overflow: auto;
  background: #1e2127;
}
.terminal-screen {
  padding: 16px 20px;
  font-family: 'SF Mono', Menlo, Monaco, Consolas, monospace;
  font-size: 13px;
  line-height: 1.6;
  color: #abb2bf;
}
.terminal-line {
  display: flex;
  gap: 8px;
  align-items: flex-start;
  margin-bottom: 2px;
}
.terminal-prompt {
  color: #98c379;
  flex-shrink: 0;
}
.terminal-command {
  color: #61afef;
  white-space: pre-wrap;
  word-break: break-word;
}
.terminal-comment {
  color: #5c6370;
}
.terminal-output {
  margin: 12px 0 0;
  white-space: pre-wrap;
  word-break: break-word;
  color: #abb2bf;
  font-family: inherit;
  font-size: inherit;
}
.terminal-exit {
  margin-top: 12px;
  color: #d19a66;
}
.exit-success { color: #98c379; }
.exit-error { color: #e06c75; }
.viewer-empty {
  color: #5c6370;
  text-align: center;
  padding: 40px 16px;
}
</style>
