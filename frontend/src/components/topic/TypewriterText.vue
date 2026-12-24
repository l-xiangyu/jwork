<template>
  <span :class="className">{{ displayText }}</span>
</template>

<script>
/** 1:1 对齐原版 TypewriterText.tsx */
const PUNCTUATION = ['。', '，', '！', '？', '.', ',', '!', '?']

export default {
  name: 'TypewriterText',
  props: {
    text: { type: String, required: true },
    className: { type: String, default: '' },
    speed: { type: Number, default: 50 },
    punctuationDelay: { type: Number, default: 800 },
  },
  data() {
    return {
      displayText: '',
      currentIndex: 0,
      timer: null,
    }
  },
  watch: {
    text: {
      immediate: true,
      handler() {
        this.reset()
        this.tick()
      },
    },
  },
  beforeDestroy() {
    this.clearTimer()
  },
  methods: {
    clearTimer() {
      if (this.timer) {
        clearTimeout(this.timer)
        this.timer = null
      }
    },
    reset() {
      this.clearTimer()
      this.displayText = ''
      this.currentIndex = 0
    },
    tick() {
      if (this.currentIndex >= this.text.length) return
      const ch = this.text[this.currentIndex]
      const isPunctuation = PUNCTUATION.includes(ch)
      const delay = isPunctuation ? this.punctuationDelay : this.speed
      this.timer = setTimeout(() => {
        this.displayText += ch
        this.currentIndex += 1
        this.tick()
      }, delay)
    },
  },
}
</script>
