<template>
  <div class="json-editor">
    <el-input
      :model-value="modelValue"
      type="textarea"
      :rows="rows"
      spellcheck="false"
      :placeholder="placeholder"
      @update:model-value="onInput"
    />
    <div class="json-editor__bar">
      <el-button size="small" text @click="format">格式化</el-button>
      <el-button size="small" text @click="validate">校验</el-button>
      <span class="json-editor__hint" :class="{ error: !!error }">{{ error || hint }}</span>
    </div>
  </div>
</template>

<script setup lang="ts">
import { ref } from 'vue'

const props = defineProps<{
  modelValue: string | null | undefined
  rows?: number
  placeholder?: string
  hint?: string
  allowEmpty?: boolean
}>()
const emit = defineEmits<{ (e: 'update:modelValue', value: string): void }>()

const error = ref('')

function onInput(value: string) {
  error.value = ''
  emit('update:modelValue', value)
}

function format() {
  const raw = props.modelValue || ''
  if (!raw.trim()) {
    if (props.allowEmpty !== false) return
  }
  try {
    const parsed = JSON.parse(raw)
    emit('update:modelValue', JSON.stringify(parsed, null, 2))
    error.value = ''
  } catch (e: any) {
    error.value = `JSON 不合法：${e.message}`
  }
}

function validate() {
  const raw = props.modelValue || ''
  if (!raw.trim()) {
    error.value = props.allowEmpty === false ? '不能为空' : ''
    return
  }
  try {
    JSON.parse(raw)
    error.value = ''
  } catch (e: any) {
    error.value = `JSON 不合法：${e.message}`
  }
}
</script>

<style scoped>
.json-editor__bar {
  display: flex;
  align-items: center;
  gap: 6px;
  margin-top: 4px;
}

.json-editor__hint {
  font-size: 12px;
  color: var(--text-soft);
}

.json-editor__hint.error {
  color: #dc2626;
}

:deep(textarea) {
  font-family: Consolas, Monaco, monospace;
  font-size: 12.5px;
}
</style>
