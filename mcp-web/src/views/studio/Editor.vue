<template>
  <div v-loading="loading">
    <div class="page-header" style="display: flex; align-items: flex-start; justify-content: space-between; gap: 12px">
      <div>
        <el-button text size="small" @click="router.push(`/studio/${typeKey}`)">← 返回列表</el-button>
        <h2 class="page-title" style="margin-top: 6px">
          {{ isNew ? `新建 ${TYPE_LABEL[currentType]}` : form.name || '编辑能力' }}
        </h2>
        <div class="muted" style="display: flex; align-items: center; gap: 8px; margin-top: 4px">
          <StatusTag v-if="!isNew" :lifecycle="lifecycle" :visibility="form.visibility" />
          <span v-if="!isNew" class="mono">{{ form.capabilityCode }}</span>
          <span v-if="!isNew">更新于 {{ fmtTime(detail?.updateTime) }}</span>
        </div>
      </div>
      <div style="display: flex; gap: 8px; flex-wrap: wrap">
        <template v-if="canEdit">
          <el-button :loading="saving" @click="save">保存</el-button>
          <el-button type="primary" :loading="publishing" @click="publish">发布</el-button>
        </template>
        <el-button v-if="!isNew && lifecycle === 'PUBLISHED'" @click="offline">下线</el-button>
        <el-button v-if="!isNew" text type="danger" :disabled="lifecycle === 'PUBLISHED'" @click="remove">删除</el-button>
      </div>
    </div>

    <el-alert
      v-if="!canEdit"
      type="warning"
      :closable="false"
      show-icon
      :title="readOnlyReason"
      style="margin-bottom: 16px"
    />

    <div class="card">
      <CapabilityForm v-model="form" :type="currentType" :code-disabled="!isNew" />

      <div v-if="canEdit" class="form-foot">
        <el-button @click="router.push(`/studio/${typeKey}`)">取消</el-button>
        <el-button type="primary" :loading="saving" @click="save">保存</el-button>
      </div>
    </div>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, reactive, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { studioApi } from '@/api/access'
import type { CapabilityRes, CapabilitySaveReq, CapabilityType } from '@/types'
import CapabilityForm from '@/components/capability/CapabilityForm.vue'
import StatusTag from '@/components/StatusTag.vue'
import {
  fmtTime,
  prettyDefinition,
  TYPE_LABEL,
  TYPE_ROUTE,
  defaultCapabilityDefinition,
  validateCapabilityDefinition
} from '@/utils'

const route = useRoute()
const router = useRouter()

const typeKey = computed(() => {
  const key = String(route.params.type || 'tool')
  return ['skill', 'tool', 'prompt', 'resource'].includes(key) ? key : 'tool'
})
const currentType = computed<CapabilityType>(() => TYPE_ROUTE[typeKey.value] || 'TOOL')
const idParam = computed(() => String(route.params.id || 'new'))
const isNew = computed(() => idParam.value === 'new')

const form = reactive<CapabilitySaveReq>({
  capabilityType: 'TOOL',
  capabilityCode: '',
  name: '',
  description: '',
  category: '',
  definition: '{}',
  visibility: 'PRIVATE',
  rateLimitPerMinute: null
})

const detail = ref<CapabilityRes | null>(null)
const lifecycle = ref<'DRAFT' | 'PUBLISHED' | 'OFFLINE'>('DRAFT')
const loading = ref(false)
const saving = ref(false)
const publishing = ref(false)

const isBuiltin = computed(() => detail.value?.source === 'BUILTIN')
const canEdit = computed(() => lifecycle.value !== 'PUBLISHED' && !isBuiltin.value)
const readOnlyReason = computed(() =>
  isBuiltin.value
    ? '内置能力由服务端代码注册，这里只能查看。'
    : '已发布的能力不可编辑。需要修改请先下线，编辑后再重新发布。'
)

function resetForm() {
  form.capabilityType = currentType.value
  form.capabilityCode = ''
  form.name = ''
  form.description = ''
  form.category = ''
  form.definition = prettyDefinition(defaultCapabilityDefinition(currentType.value))
  form.visibility = 'PRIVATE'
  form.rateLimitPerMinute = null
  detail.value = null
  lifecycle.value = 'DRAFT'
}

async function load() {
  resetForm()
  if (isNew.value) return
  loading.value = true
  try {
    const res = await studioApi.detail(Number(idParam.value))
    detail.value = res
    form.capabilityType = res.capabilityType
    form.capabilityCode = res.capabilityCode
    form.name = res.name
    form.description = res.description || ''
    form.category = res.category || ''
    form.definition = prettyDefinition(res.definition)
    form.visibility = res.visibility
    form.rateLimitPerMinute = res.rateLimitPerMinute
    lifecycle.value = res.lifecycle
  } finally {
    loading.value = false
  }
}

function validate(): string | null {
  if (!form.capabilityCode.trim()) return '请填写能力编码'
  if (!form.name.trim()) return '请填写能力名称'
  return validateCapabilityDefinition(currentType.value, form.definition)
}

function payload(): CapabilitySaveReq {
  return {
    ...form,
    capabilityCode: form.capabilityCode.trim(),
    name: form.name.trim()
  }
}

async function save(silent = false): Promise<boolean> {
  const error = validate()
  if (error) {
    if (!silent) ElMessage.warning(error)
    return false
  }
  saving.value = true
  try {
    if (isNew.value) {
      const res = await studioApi.create(payload())
      ElMessage.success('已创建草稿')
      router.replace(`/studio/${typeKey.value}/${res.id}`)
      return true
    }
    await studioApi.update(Number(idParam.value), payload())
    if (!silent) ElMessage.success('已保存')
    await load()
    return true
  } catch {
    return false
  } finally {
    saving.value = false
  }
}

async function publish() {
  if (isNew.value) {
    const ok = await save(true)
    if (!ok) return
    // 新建保存后路由已切换到编辑态，发布交给用户再次点击，避免路由竞态
    ElMessage.success('草稿已保存，确认内容后再次点击发布')
    return
  }
  publishing.value = true
  try {
    const saved = await save(true)
    if (!saved) return
    await studioApi.publish(Number(idParam.value))
    ElMessage.success('已发布')
    await load()
  } finally {
    publishing.value = false
  }
}

async function offline() {
  try {
    await ElMessageBox.confirm('下线后能力对调用方不可见，但历史 Token 的勾选仍保留。确定下线？', '下线能力', {
      type: 'warning',
      confirmButtonText: '下线'
    })
  } catch {
    return
  }
  try {
    await studioApi.offline(Number(idParam.value))
    ElMessage.success('已下线')
    await load()
  } catch {
    // 统一提示
  }
}

async function remove() {
  try {
    await ElMessageBox.confirm(`确定删除「${form.name}」？`, '删除能力', {
      type: 'warning',
      confirmButtonText: '删除'
    })
  } catch {
    return
  }
  try {
    await studioApi.remove(Number(idParam.value))
    ElMessage.success('已删除')
    router.push(`/studio/${typeKey.value}`)
  } catch {
    // 统一提示
  }
}

watch(
  () => [route.params.type, route.params.id],
  () => {
    load()
  }
)

onMounted(() => {
  load()
})
</script>

<style scoped>
.mono {
  font-family: Consolas, Monaco, monospace;
  font-size: 12px;
}

.form-foot {
  display: flex;
  justify-content: flex-end;
  gap: 10px;
  margin-top: 16px;
  padding-top: 14px;
  border-top: 1px solid var(--border);
}
</style>
