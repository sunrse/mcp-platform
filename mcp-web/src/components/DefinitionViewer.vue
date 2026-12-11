<template>
  <div class="def-viewer">
    <template v-if="type === 'TOOL'">
      <div class="section-title">入参 Schema</div>
      <div v-if="schemaRows.length" class="def-table">
        <div class="def-table__head">
          <span>参数名</span><span>类型</span><span>必填</span><span>说明</span>
        </div>
        <div v-for="row in schemaRows" :key="row.name" class="def-table__row">
          <span class="mono">{{ row.name }}</span>
          <span>{{ row.type || 'any' }}</span>
          <span>{{ row.required ? '是' : '否' }}</span>
          <span class="muted">{{ row.description || '-' }}</span>
        </div>
      </div>
      <div v-else class="muted">inputSchema 未声明参数</div>

      <div class="section-title" style="margin-top: 16px">
        执行体
        <el-tag size="small" :type="def?.builtin ? 'info' : 'primary'">{{ def?.builtin ? '内置工具' : 'DSL' }}</el-tag>
      </div>
      <div v-if="def?.builtin" class="mono">{{ def.builtin }}</div>
      <div v-else-if="def?.dsl" class="def-steps">
        <div v-for="(step, index) in def.dsl.steps" :key="step.id" class="def-step">
          <span class="step-index">{{ index + 1 }}</span>
          <span class="mono">{{ step.id }}</span>
          <el-tag size="small" effect="plain">{{ step.type }}</el-tag>
          <span class="muted def-step__detail">{{ stepDetail(step) }}</span>
        </div>
        <div class="muted" style="margin-top: 8px">
          输出：<span class="mono">{{ def.dsl.output }}</span>
        </div>
      </div>
      <div v-else class="muted">未定义执行体</div>
    </template>

    <template v-else-if="type === 'PROMPT'">
      <div class="section-title">参数</div>
      <div v-if="promptArgs.length" class="def-table">
        <div class="def-table__head">
          <span>参数名</span><span>必填</span><span>说明</span>
        </div>
        <div v-for="arg in promptArgs" :key="arg.name" class="def-table__row">
          <span class="mono">{{ arg.name }}</span>
          <span>{{ arg.required ? '是' : '否' }}</span>
          <span class="muted">{{ arg.description || '-' }}</span>
        </div>
      </div>
      <div v-else class="muted">未声明参数</div>
      <div class="section-title" style="margin-top: 16px">模板</div>
      <pre class="json-box small">{{ def?.template || '（空）' }}</pre>
    </template>

    <template v-else-if="type === 'RESOURCE'">
      <div class="detail-grid">
        <span class="label">MIME 类型</span>
        <span class="mono">{{ def?.mimeType || '-' }}</span>
        <span class="label">来源</span>
        <span>{{ def?.objectKey ? '上传文件' : '内联文本' }}</span>
        <span class="label">objectKey</span>
        <span class="mono">{{ def?.objectKey || '-' }}</span>
      </div>
      <div class="section-title" style="margin-top: 16px">内容预览</div>
      <pre class="json-box small">{{ previewText }}</pre>
    </template>

    <template v-else>
      <div class="detail-grid">
        <span class="label">SKILL 文件</span>
        <span class="mono">{{ def?.objectKey || '-' }}</span>
      </div>
      <div class="section-title" style="margin-top: 16px">说明</div>
      <div class="muted">SKILL 内容为企业内部文件，仅在 MCP 调用时下发，控制台不展示正文。</div>
    </template>

    <el-collapse style="margin-top: 14px">
      <el-collapse-item title="原始定义 JSON" name="raw">
        <pre class="json-box small">{{ pretty }}</pre>
      </el-collapse-item>
    </el-collapse>
  </div>
</template>

<script setup lang="ts">
import { computed } from 'vue'
import type { CapabilityDefinition, CapabilityType, DslStep } from '@/types'
import { parseJson, prettyJson } from '@/utils'

const props = defineProps<{ type: CapabilityType; definition: string }>()

const def = computed(() => parseJson<CapabilityDefinition>(props.definition))
const pretty = computed(() => prettyJson(props.definition))

const schemaRows = computed(() => {
  const schema = def.value?.inputSchema
  const properties = schema?.properties || {}
  const required: string[] = schema?.required || []
  return Object.entries(properties).map(([name, value]: [string, any]) => ({
    name,
    type: value?.type,
    required: required.includes(name),
    description: value?.description
  }))
})

const promptArgs = computed(() => {
  const schema = def.value?.argumentsSchema
  const properties = schema?.properties || {}
  const required = schema?.required || []
  return Object.entries(properties).map(([name, value]: [string, any]) => ({
    name,
    required: required.includes(name),
    description: value?.description
  }))
})

const previewText = computed(() => {
  const text = def.value?.contentText || ''
  if (!text) return '（文件内容不在此展示）'
  return text.length > 400 ? `${text.slice(0, 400)}…` : text
})

function stepDetail(step: DslStep): string {
  if (step.type === 'http') return `请求配置 ${step.requestId}${step.params ? '，带参数' : ''}`
  if (step.type === 'sql') return `数据源 ${step.datasourceKey}，maxRows=${step.maxRows || '默认'}`
  if (step.type === 'template') return `模板输出`
  return `从 ${step.from} 取 ${step.path}`
}
</script>

<style scoped>
.mono {
  font-family: Consolas, Monaco, monospace;
  font-size: 12.5px;
}

.def-table {
  border: 1px solid var(--border);
  border-radius: 8px;
  overflow: hidden;
  font-size: 12.5px;
}

.def-table__head,
.def-table__row {
  display: grid;
  grid-template-columns: 1.2fr 0.8fr 0.6fr 2fr;
  gap: 8px;
  padding: 8px 12px;
}

.def-table__head {
  background: #f9fafb;
  color: var(--text-soft);
  font-size: 12px;
}

.def-table__row + .def-table__row {
  border-top: 1px solid var(--border);
}

.def-steps {
  display: flex;
  flex-direction: column;
  gap: 8px;
}

.def-step {
  display: flex;
  align-items: center;
  gap: 8px;
  font-size: 12.5px;
}

.def-step__detail {
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
</style>
