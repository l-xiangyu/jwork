<template>
  <!--
    LastMessageRender — 最后一条消息预览
    1:1 对齐原版 ChatSubSider/components/LastMessageRender/index.tsx

    支持：RichText（TipTap JSON 渲染摘要）和其他文本类型
  -->
  <div v-if="message" class="last-message" :style="style">
    <!-- RichText 类型：尝试渲染纯文本 -->
    <span
      v-if="message.type === 'rich_text'"
      class="last-message-text rich-text"
      v-text="plainText"
    />
    <!-- 其他类型：直接展示 text -->
    <span v-else class="last-message-text" v-text="message.text" />
  </div>
</template>

<script>
export default {
  name: 'LastMessageRender',
  props: {
    /** @type {import('@/models/chat/types').LastReceiveMessage} */
    message: {
      type: Object,
      default: null,
    },
    style: {
      type: [Object, String],
      default: undefined,
    },
  },
  computed: {
    plainText() {
      if (!this.message || !this.message.text) return ''
      // 尝试从 TipTap JSON 提取纯文本
      try {
        const doc = typeof this.message.text === 'string'
          ? JSON.parse(this.message.text)
          : this.message.text
        if (doc && doc.content) {
          return doc.content
            .map((node) => {
              if (node.content) {
                return node.content.map((n) => n.text || '').join('')
              }
              return ''
            })
            .join(' ')
            .slice(0, 50)
        }
      } catch (e) {
        // 不是 JSON，直接返回
      }
      return (this.message.text || '').slice(0, 50)
    },
  },
}
</script>

<style scoped>
.last-message {
  width: 100%;
  overflow: hidden;
  color: #999;
  font-size: 12px;
  font-weight: 400;
  line-height: 16px;
  max-height: 18px;
  user-select: none;
}

.last-message-text {
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
  display: block;
}

.last-message:empty {
  display: none;
}
</style>
