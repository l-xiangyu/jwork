<template>
  <div class="timeout-tips" data-testid="topic-loading-timeout-tips">
    <div class="timeout-tips-main">任务执行时间过长，可能是如下原因导致：</div>
    <ul class="timeout-tips-list">
      <li v-for="(reason, index) in reasonList" :key="'r-' + index">{{ reason }}</li>
    </ul>
    <div class="timeout-tips-status">若您暂不操作，AI 会继续尝试</div>
    <div class="timeout-tips-action-box">
      <div class="timeout-tips-action-title">若您希望主动干预</div>
      <ul class="timeout-tips-list">
        <li v-for="(action, index) in actionList" :key="'a-' + index">{{ action }}</li>
      </ul>
    </div>
  </div>
</template>

<script>
export default {
  name: 'TopicLoadingTimeoutTips',
  data() {
    return {
      reasonList: ['AI 处理复杂任务中', '网络连接不稳定'],
      actionList: [
        '点击「重试」，发送继续指令让 AI 恢复生成',
        '点击「重新开始」，中断当前生成并重新提问',
      ],
    }
  },
}
</script>

<style scoped>
.timeout-tips {
  display: flex;
  flex-direction: column;
  gap: 10px;
  width: 100%;
  font-size: 14px;
  line-height: 20px;
  color: #374151;
}
.timeout-tips-list {
  margin: 0;
  padding: 0 0 0 18px;
}
.timeout-tips-list li {
  margin: 2px 0;
}
.timeout-tips-status {
  color: #374151;
}
.timeout-tips-action-box {
  display: flex;
  flex-direction: column;
  gap: 10px;
  padding: 14px;
  background: #fff;
  border: 1px solid #e5e7eb;
  border-radius: 8px;
}
.timeout-tips-action-title {
  font-weight: 600;
}
</style>
