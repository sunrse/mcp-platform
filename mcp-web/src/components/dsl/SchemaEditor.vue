<template>
  <div class="schema-editor">
    <div class="schema-editor__rows">
      <div class="schema-row schema-row--head">
        <span>参数名</span><span>类型</span><span>必填</span><span>说明</span><span />
      </div>
      <div v-for="(row, index) in rows" :key="index" class="schema-row">
        <el-input v-model="row.name" size="small" placeholder="如 keyword" @change="onChange" />
        <el-select v-model="row.type" size="small" @change="onChange">
          <el-option v-for="type in TYPES" :key="type" :label="type" :value="type" />
        </el-select>
        <el-checkbox v-model="row.required" @change="onChange" />
        <el-input v-model="row.description" size="small" placeholder="参数说明" @change="onChange" />
        <el-button text type="danger" size="small" @click="removeRow(index)">删除</el-button>
      </div>
      <div v-if="!rows.length" class="muted">还没有参数，点「添加参数」新增一行</div>
    </div>

    <div class="schema-editor__bar">
      <el-button size="small" @click="addRow">添加参数</el-button>
      <el-button size="small" text @click="showRaw = !showRaw">{{ showRaw ? '收起' : '查看原始 JSON Schema' }}</el-button>
      <span class="muted">生成 type=object 的 JSON Schema</span>
    </div>

    <div v-if="showRaw" style="margin-top: 10px">
      <JsonEditor :model-value="rawText" :rows="8" @update:model-value="onRawInput" />
    </div>
  </div>
</template>

<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import JsonEditor from '@/components/JsonEditor.vue'

const props = defineProps<{ modelValue: any }>()
const emit = defineEmits<{ (e: 'update:modelValue', value: any): void }>()

const TYPES = ['string', 'number', 'integer', 'boolean', 'object', 'array']

interface Row {
  name: string
  type: string
  required: boolean
  description: string
  /** 原始属性 schema，保留 enum/format/items/default 等高级字段 */
  raw?: Record<string, any>
}

const rows = ref<Row[]>([])
const showRaw = ref(false)

const rawText = computed(() => JSON.stringify(props.modelValue || {}, null, 2))

function syncFromModel() {
  const schema = props.modelValue || {}
  const properties = schema.properties || {}
  const required: string[] = schema.required || []
  rows.value = Object.entries(properties).map(([name, value]: [string, any]) => ({
    name,
    type: value?.type || 'string',
    required: required.includes(name),
    description: value?.description || '',
    raw: value && typeof value === 'object' ? value : {}
  }))
}

watch(
  () => props.modelValue,
  () => syncFromModel(),
  { deep: true, immediate: true }
)

function build(): any {
  const properties: Record<string, any> = {}
  const required: string[] = []
  rows.value.forEach((row) => {
    const name = row.name.trim()
    if (!name) return
    const property: Record<string, any> = { ...(row.raw || {}), type: row.type }
    if (row.description) {
      property.description = row.description
    } else {
      delete property.description
    }
    properties[name] = property
    if (row.required) required.push(name)
  })
  // 展开原 schema，保留 $schema/additionalProperties/title 等字段
  return { ...(props.modelValue || {}), type: 'object', properties, required }
}

function onChange() {
  emit('update:modelValue', build())
}

function addRow() {
  rows.value.push({ name: '', type: 'string', required: false, description: '', raw: {} })
}

function removeRow(index: number) {
  rows.value.splice(index, 1)
  onChange()
}

function onRawInput(text: string) {
  try {
    const parsed = JSON.parse(text)
    emit('update:modelValue', parsed)
  } catch {
    // 非法 JSON 时等待用户继续编辑
  }
}
</script>

<style scoped>
.schema-row {
  display: grid;
  grid-template-columns: 1.2fr 0.9fr 60px 1.6fr 60px;
  gap: 8px;
  align-items: center;
  padding: 5px 0;
}

.schema-row--head {
  font-size: 12px;
  color: var(--text-soft);
  padding-bottom: 2px;
}

.schema-editor__bar {
  display: flex;
  align-items: center;
  gap: 8px;
  margin-top: 10px;
}
</style>
