<template>
  <div class="dsl-editor">
    <div class="toolbar">
      <el-button size="small" @click="addStep('http')">+ HTTP 步骤</el-button>
      <el-button size="small" @click="addStep('sql')">+ SQL 步骤</el-button>
      <el-button size="small" @click="addStep('template')">+ 模板步骤</el-button>
      <el-button size="small" @click="addStep('pick')">+ 取值步骤</el-button>
      <div class="toolbar__right">
        <span class="muted">输出（output）</span>
        <el-select v-model="draft.output" size="small" placeholder="选择步骤 id" style="width: 170px">
          <el-option v-for="id in stepIds" :key="id" :label="id" :value="id" />
        </el-select>
      </div>
    </div>

    <div v-for="(step, index) in draft.steps" :key="index" class="step-card">
      <div class="step-head">
        <span class="step-index">{{ index + 1 }}</span>
        <el-input v-model="step.id" size="small" style="width: 130px" placeholder="步骤 id" />
        <el-tag size="small" effect="plain">{{ step.type }}</el-tag>
        <div class="step-head__right">
          <el-button text size="small" :disabled="index === 0" @click="move(index, -1)">上移</el-button>
          <el-button text size="small" :disabled="index === draft.steps.length - 1" @click="move(index, 1)">下移</el-button>
          <el-button text type="danger" size="small" @click="removeStep(index)">删除</el-button>
        </div>
      </div>

      <el-form label-width="96px" label-position="left" size="small">
        <template v-if="step.type === 'http'">
          <el-form-item label="请求配置">
            <el-select
              v-model="step.requestId"
              filterable
              allow-create
              default-first-option
              placeholder="选择已发布的请求配置，或直接输入 requestId"
              style="width: 100%"
            >
              <el-option
                v-for="config in requestConfigs"
                :key="config.requestId"
                :label="`${config.name}（${config.requestId}）`"
                :value="config.requestId"
              />
            </el-select>
          </el-form-item>
          <el-form-item label="请求参数">
            <JsonEditor :model-value="paramsText(step)" :rows="3" @update:model-value="(text) => setParams(step, text)" />
          </el-form-item>
          <el-form-item label="超时(ms)">
            <el-input-number v-model="step.timeoutMs" :min="1" :step="500" controls-position="right" />
          </el-form-item>
        </template>

        <template v-else-if="step.type === 'sql'">
          <el-form-item label="数据源">
            <el-select
              v-model="step.datasourceKey"
              filterable
              allow-create
              default-first-option
              placeholder="选择已发布数据源，或直接输入 datasourceKey"
              style="width: 100%"
            >
              <el-option
                v-for="source in datasources"
                :key="source.datasourceKey"
                :label="`${source.name}（${source.datasourceKey}）`"
                :value="source.datasourceKey"
              />
            </el-select>
          </el-form-item>
          <el-form-item label="只读 SQL">
            <el-input
              v-model="step.sql"
              type="textarea"
              :rows="4"
              placeholder="只允许单条 SELECT，参数用 #{input.xxx} 占位"
            />
          </el-form-item>
          <el-form-item label="最大行数">
            <el-input-number v-model="step.maxRows" :min="1" :max="1000" :step="10" controls-position="right" />
            <span class="muted" style="margin-left: 8px">上限受平台配置约束</span>
          </el-form-item>
          <el-form-item label="超时(ms)">
            <el-input-number v-model="step.timeoutMs" :min="1" :step="500" controls-position="right" />
          </el-form-item>
          <el-form-item label="SQL 参数">
            <JsonEditor :model-value="paramsText(step)" :rows="3" @update:model-value="(text) => setParams(step, text)" />
          </el-form-item>
        </template>

        <template v-else-if="step.type === 'template'">
          <el-form-item label="模板文本">
            <el-input
              v-model="step.text"
              type="textarea"
              :rows="4"
              placeholder="支持 ${input.xxx} 与 ${步骤id.字段} 引用"
            />
          </el-form-item>
        </template>

        <template v-else>
          <el-form-item label="来源步骤">
            <el-select v-model="step.from" placeholder="选择 input 或前序步骤" style="width: 100%">
              <el-option label="input" value="input" />
              <el-option v-for="id in priorIds(index)" :key="id" :label="id" :value="id" />
            </el-select>
          </el-form-item>
          <el-form-item label="取值路径">
            <el-input v-model="step.path" placeholder="如 rows[0].name" />
          </el-form-item>
        </template>
      </el-form>
    </div>

    <el-empty v-if="!draft.steps.length" description="还没有步骤，先加一个" :image-size="60" />

    <el-alert v-if="warnings.length" type="warning" :closable="false" show-icon style="margin-top: 12px">
      <div v-for="(warning, index) in warnings" :key="index">{{ warning }}</div>
    </el-alert>
  </div>
</template>

<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import JsonEditor from '@/components/JsonEditor.vue'
import type { DataSourceRes, DslDefinition, DslStep, DslStepType, RequestConfigRes } from '@/types'

const props = defineProps<{
  dsl: DslDefinition | null
  datasources?: DataSourceRes[]
  requestConfigs?: RequestConfigRes[]
}>()
const emit = defineEmits<{ (e: 'update:dsl', value: DslDefinition): void }>()

function clone(value: DslDefinition | null): DslDefinition {
  if (!value) return { dslVersion: 1, steps: [], output: '' }
  return JSON.parse(JSON.stringify(value))
}

const draft = ref<DslDefinition>(clone(props.dsl))

watch(
  () => props.dsl,
  (value) => {
    if (JSON.stringify(value || null) === JSON.stringify(draft.value)) return
    draft.value = clone(value)
  },
  { deep: true }
)

watch(
  draft,
  () => {
    const out = clone(draft.value)
    if (JSON.stringify(out) === JSON.stringify(props.dsl || null)) return
    emit('update:dsl', out)
  },
  { deep: true }
)

const stepIds = computed(() => draft.value.steps.map((step) => step.id).filter(Boolean))
const datasources = computed(() => props.datasources || [])
const requestConfigs = computed(() => props.requestConfigs || [])

const warnings = computed(() => {
  const list: string[] = []
  const ids = draft.value.steps.map((step) => step.id.trim())
  if (!ids.length) list.push('至少需要一个步骤')
  ids.forEach((id, index) => {
    if (!id) list.push(`第 ${index + 1} 个步骤缺少 id`)
    else if (id === 'input') list.push(`步骤 id 不能使用保留名 input`)
    else if (ids.indexOf(id) !== index) list.push(`步骤 id 重复：${id}`)
  })
  if (ids.length && !ids.includes(draft.value.output)) list.push('output 必须指向某个步骤 id')
  draft.value.steps.forEach((step, index) => {
    if (step.type === 'http' && !step.requestId) list.push(`步骤 ${step.id || index + 1} 缺少请求配置`)
    if (step.type === 'sql') {
      if (!step.datasourceKey) list.push(`步骤 ${step.id || index + 1} 缺少数据源`)
      if (!step.sql) list.push(`步骤 ${step.id || index + 1} 缺少 SQL`)
    }
    if (step.type === 'template' && !step.text) list.push(`步骤 ${step.id || index + 1} 缺少模板文本`)
    if (step.type === 'pick' && (!step.from || !step.path)) list.push(`步骤 ${step.id || index + 1} 缺少来源或路径`)
  })
  return list
})

function priorIds(index: number): string[] {
  return draft.value.steps.slice(0, index).map((step) => step.id).filter(Boolean)
}

function addStep(type: DslStepType) {
  const prefix = type === 'http' ? 'h' : type === 'sql' ? 'q' : type === 'template' ? 't' : 'p'
  let index = draft.value.steps.length + 1
  while (draft.value.steps.some((step) => step.id === `${prefix}${index}`)) index += 1
  const step: DslStep = { id: `${prefix}${index}`, type }
  if (type === 'http' || type === 'sql') step.params = {}
  draft.value.steps.push(step)
}

function removeStep(index: number) {
  const step = draft.value.steps[index]
  if (step && draft.value.output === step.id) draft.value.output = ''
  draft.value.steps.splice(index, 1)
}

function move(index: number, delta: number) {
  const target = index + delta
  if (target < 0 || target >= draft.value.steps.length) return
  const list = draft.value.steps
  const [item] = list.splice(index, 1)
  list.splice(target, 0, item)
}

function paramsText(step: DslStep): string {
  return JSON.stringify(step.params || {}, null, 2)
}

function setParams(step: DslStep, text: string) {
  try {
    step.params = JSON.parse(text || '{}')
  } catch {
    // 非法 JSON 时不覆盖，等待用户修正
  }
}
</script>

<style scoped>
.step-head__right {
  margin-left: auto;
}

:deep(.el-form-item) {
  margin-bottom: 10px;
}
</style>
