<template>
  <div class="cap-form">
    <el-form :model="form" label-width="112px" label-position="left">
      <el-form-item label="能力编码" required>
        <el-input v-model="form.capabilityCode" :disabled="codeDisabled" placeholder="MCP 客户端看到的名字，如 query_order" />
      </el-form-item>
      <el-form-item label="能力名称" required>
        <el-input v-model="form.name" placeholder="中文名称" />
      </el-form-item>
      <el-form-item label="能力说明">
        <el-input v-model="form.description" type="textarea" :rows="2" placeholder="会下发给 MCP 客户端，写清用途与边界" />
      </el-form-item>
      <el-form-item label="分类">
        <el-input v-model="form.category" placeholder="用于能力广场筛选，如 订单 / 知识库" />
      </el-form-item>
      <el-form-item label="可见性">
        <el-radio-group v-model="form.visibility">
          <el-radio-button value="PRIVATE">私有</el-radio-button>
          <el-radio-button value="PUBLIC">公开</el-radio-button>
        </el-radio-group>
        <span class="muted" style="margin-left: 10px">公开后进入能力广场</span>
      </el-form-item>
      <el-form-item label="每分钟限流">
        <el-input-number v-model="form.rateLimitPerMinute" :min="1" :step="10" controls-position="right" />
        <span class="muted" style="margin-left: 8px">留空用平台默认</span>
      </el-form-item>
    </el-form>

    <div class="divider" />

    <div class="def-head">
      <span class="section-title" style="margin: 0">{{ TYPE_LABEL[type] }} 定义</span>
      <span class="muted">JSON，保存前按 {{ TYPE_LABEL[type] }} 规则校验</span>
      <el-link type="primary" :underline="false" class="guide-link" @click="guideVisible = true">配置说明</el-link>
    </div>

    <el-input
      v-model="form.definition"
      type="textarea"
      class="def-input"
      :autosize="{ minRows: 16, maxRows: 32 }"
      resize="vertical"
      spellcheck="false"
      placeholder="在这里粘贴或编写定义 JSON"
    />

    <div class="def-bar">
      <el-button size="small" @click="formatJson">格式化</el-button>
      <FileUploader
        v-if="uploadable"
        :accept="uploadAccept"
        :file-name="objectKey"
        @uploaded="onUploaded"
      />
      <span class="muted def-hint">{{ hint }}</span>
    </div>

    <el-alert
      v-if="definitionError"
      :title="definitionError"
      type="error"
      :closable="false"
      show-icon
      style="margin-top: 10px"
    />

    <CapabilityGuide v-model="guideVisible" :type="type" @apply="applyExample" />
  </div>
</template>

<script setup lang="ts">
import { computed, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import FileUploader from '@/components/FileUploader.vue'
import CapabilityGuide from '@/components/capability/CapabilityGuide.vue'
import type { CapabilitySaveReq, CapabilityType, UploadRes } from '@/types'
import { TYPE_LABEL } from '@/utils'

const props = defineProps<{
  type: CapabilityType
  codeDisabled?: boolean
}>()

const form = defineModel<CapabilitySaveReq>({ required: true })

const uploadable = computed(() => props.type === 'RESOURCE' || props.type === 'SKILL')

const uploadAccept = computed(() => (props.type === 'SKILL' ? '.md,.zip,.txt' : '.md,.txt,.json,.csv,.html,.pdf'))

const hint = computed(() => {
  switch (props.type) {
    case 'TOOL':
      return '结构：inputSchema（入参 Schema）+ dsl（dslVersion / steps / output）。内置工具由服务端注册，不在编辑器里配置。'
    case 'PROMPT':
      return '结构：template + argumentsSchema，template 里 ${参数名} 会被调用参数替换。'
    case 'RESOURCE':
      return '结构：mimeType + contentText（内联文本）或 objectKey（上传后自动回填）。'
    default:
      return '结构：objectKey，上传 SKILL 文件后自动回填。'
  }
})

/** 仅做 JSON 语法与「必须是对象」的即时提示，类型规则在保存时统一校验 */
const definitionError = computed(() => {
  const text = form.value.definition || ''
  if (!text.trim()) return '能力定义不能为空'
  let parsed: unknown
  try {
    parsed = JSON.parse(text)
  } catch {
    return 'JSON 语法错误：请检查引号、逗号与括号'
  }
  if (!parsed || typeof parsed !== 'object' || Array.isArray(parsed)) return '能力定义必须是 JSON 对象'
  return ''
})

const objectKey = computed(() => {
  try {
    const parsed = JSON.parse(form.value.definition || '{}')
    return String(parsed?.objectKey || '')
  } catch {
    return ''
  }
})

function formatJson() {
  try {
    form.value.definition = JSON.stringify(JSON.parse(form.value.definition || '{}'), null, 2)
  } catch {
    ElMessage.warning('JSON 语法错误，无法格式化')
  }
}

const guideVisible = ref(false)

/** 用说明里的示例覆盖当前定义，覆盖前先确认 */
async function applyExample(example: string) {
  try {
    await ElMessageBox.confirm('会用示例覆盖当前定义内容，原内容不会保留。继续？', '填充示例', {
      type: 'warning',
      confirmButtonText: '覆盖'
    })
  } catch {
    return
  }
  form.value.definition = example
  ElMessage.success('已填入示例，按需改成自己的字段')
}

/** 上传成功后只把 objectKey 写回定义，其余内容保持用户手写的样子 */
function onUploaded(res: UploadRes) {
  let def: Record<string, any> = {}
  try {
    const parsed = JSON.parse(form.value.definition || '{}')
    if (parsed && typeof parsed === 'object' && !Array.isArray(parsed)) def = parsed
  } catch {
    def = {}
  }
  def.objectKey = res.objectKey
  form.value.definition = JSON.stringify(def, null, 2)
}
</script>

<style scoped>
.divider {
  height: 1px;
  background: var(--border);
  margin: 6px 0 16px;
}

.def-head {
  display: flex;
  align-items: baseline;
  gap: 10px;
  margin-bottom: 8px;
}

.def-input :deep(textarea) {
  font-family: Consolas, Monaco, monospace;
  font-size: 12.5px;
  line-height: 1.7;
}

.def-bar {
  display: flex;
  align-items: center;
  gap: 12px;
  flex-wrap: wrap;
  margin-top: 10px;
}

.def-hint {
  font-size: 12px;
  line-height: 1.6;
}

.guide-link {
  margin-left: auto;
  font-size: 12.5px;
}
</style>