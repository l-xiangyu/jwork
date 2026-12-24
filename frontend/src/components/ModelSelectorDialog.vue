<template>
  <el-dialog
    title="选择模型"
    :visible.sync="dialogVisible"
    width="440px"
    append-to-body
    @close="handleClose"
  >
    <p class="hint">选择本次对话使用的语言模型。</p>
    <div v-if="loading" class="loading-wrap">
      <i class="el-icon-loading"></i>
      <span>加载中...</span>
    </div>
    <el-radio-group
      v-else-if="models.length"
      v-model="pickedName"
      class="model-list"
    >
      <label
        v-for="model in models"
        :key="model.name"
        class="model-row"
        :data-testid="'model-option-' + model.name"
      >
        <el-radio :label="model.name">
          <span class="model-name">{{ model.name }}</span>
          <span v-if="model.provider" class="model-provider">{{ model.provider }}</span>
        </el-radio>
      </label>
    </el-radio-group>
    <el-empty v-else description="暂无可用模型" />
    <span slot="footer">
      <el-button @click="handleClose">取消</el-button>
      <el-button type="primary" :disabled="!pickedName" @click="confirm">确定</el-button>
    </span>
  </el-dialog>
</template>

<script>
import {
  fetchAvailableModels,
  getSelectedModelName,
  resolveSelectedModelName,
  setSelectedModelName,
} from '@/services/chat/modelSelectionService'

export default {
  name: 'ModelSelectorDialog',
  props: {
    visible: { type: Boolean, default: false },
    value: { type: String, default: '' },
  },
  data() {
    return {
      loading: false,
      models: [],
      pickedName: '',
    }
  },
  computed: {
    dialogVisible: {
      get() {
        return this.visible
      },
      set(val) {
        if (!val) this.$emit('close')
      },
    },
  },
  watch: {
    visible(val) {
      if (val) {
        this.pickedName = this.value || getSelectedModelName()
        void this.loadModels()
      }
    },
  },
  methods: {
    async loadModels() {
      this.loading = true
      try {
        this.models = await fetchAvailableModels()
        const resolved = resolveSelectedModelName(this.models)
        if (!this.pickedName || !this.models.some((m) => m.name === this.pickedName)) {
          this.pickedName = resolved
        }
      } catch (e) {
        if (this.$message) this.$message.error('获取模型列表失败')
        this.models = []
      } finally {
        this.loading = false
      }
    },
    confirm() {
      if (!this.pickedName) return
      setSelectedModelName(this.pickedName)
      this.$emit('input', this.pickedName)
      this.$emit('change', this.pickedName)
      this.$emit('close')
    },
    handleClose() {
      this.$emit('close')
    },
  },
}
</script>

<style scoped>
.hint {
  font-size: 13px;
  color: #888;
  margin: 0 0 12px;
}
.loading-wrap {
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 24px 0;
  color: #666;
}
.model-list {
  display: flex;
  flex-direction: column;
  gap: 4px;
  width: 100%;
  max-height: 360px;
  overflow-y: auto;
}
.model-row {
  display: block;
  padding: 8px 10px;
  border-radius: 8px;
  cursor: pointer;
}
.model-row:hover {
  background: #f5f7fa;
}
.model-name {
  font-size: 14px;
  color: #1f2937;
  margin-right: 8px;
}
.model-provider {
  font-size: 12px;
  color: #9ca3af;
}
</style>
