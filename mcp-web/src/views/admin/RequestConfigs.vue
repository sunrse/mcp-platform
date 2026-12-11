<template>
  <div>
    <div class="page-header">
      <h2 class="page-title">请求配置</h2>
      <p class="page-desc">Tool 的 HTTP 步骤按 requestId 引用这里的配置。URL、Body、Headers 支持 ${参数名} 占位。</p>
    </div>

    <div class="card">
      <div class="toolbar">
        <el-input v-model="keyword" placeholder="搜索请求 ID 或名称" clearable style="width: 220px" @keyup.enter="reload" @clear="reload" />
        <el-select v-model="lifecycle" placeholder="生命周期" clearable style="width: 130px" @change="reload">
          <el-option label="草稿" value="DRAFT" />
          <el-option label="已发布" value="PUBLISHED" />
          <el-option label="已下线" value="OFFLINE" />
        </el-select>
        <el-button @click="reload">查询</el-button>
        <div class="toolbar__right">
          <el-button v-if="user.hasPerm('request-config:write')" type="primary" @click="openCreate">新建请求配置</el-button>
        </div>
      </div>

      <el-table :data="rows" v-loading="loading" size="small">
        <el-table-column label="配置" min-width="200">
          <template #default="{ row }">
            <div>{{ row.name }}</div>
            <div class="mono">{{ row.requestId }}</div>
          </template>
        </el-table-column>
        <el-table-column label="方法" width="90">
          <template #default="{ row }"><el-tag size="small" effect="plain">{{ row.method }}</el-tag></template>
        </el-table-column>
        <el-table-column prop="url" label="URL" min-width="280" show-overflow-tooltip />
        <el-table-column prop="category" label="分类" width="110" />
        <el-table-column label="状态" width="120">
          <template #default="{ row }"><StatusTag :lifecycle="row.lifecycle" /></template>
        </el-table-column>
        <el-table-column v-if="user.hasPerm('request-config:write')" label="操作" width="250" fixed="right">
          <template #default="{ row }">
            <el-button v-if="row.lifecycle !== 'PUBLISHED'" text size="small" @click="openEdit(row)">编辑</el-button>
            <el-button text size="small" @click="openTrial(row)">试调</el-button>
            <el-button v-if="row.lifecycle !== 'PUBLISHED'" text size="small" @click="publish(row)">发布</el-button>
            <el-button v-else text size="small" @click="offline(row)">下线</el-button>
            <el-button v-if="row.lifecycle !== 'PUBLISHED'" text size="small" type="danger" @click="remove(row)">删除</el-button>
          </template>
        </el-table-column>
        <template #empty><el-empty description="没有请求配置" :image-size="60" /></template>
      </el-table>

      <TablePager :page="page" :size="size" :total="total" @change="onPageChange" />
    </div>

    <el-drawer v-model="drawerVisible" :title="editing ? '编辑请求配置' : '新建请求配置'" size="760px">
      <el-form ref="formRef" :model="form" :rules="rules" label-width="120px" label-position="left">
        <el-form-item label="请求 ID" prop="requestId">
          <el-input v-model="form.requestId" :disabled="editing" placeholder="如 order_query，DSL 按它引用" />
        </el-form-item>
        <el-form-item label="名称" prop="name">
          <el-input v-model="form.name" />
        </el-form-item>
        <el-form-item label="方法" prop="method">
          <el-select v-model="form.method" style="width: 160px">
            <el-option v-for="method in ['GET', 'POST', 'PUT', 'DELETE']" :key="method" :label="method" :value="method" />
          </el-select>
        </el-form-item>
        <el-form-item label="URL" prop="url">
          <el-input v-model="form.url" placeholder="https://api.example.com/v1/orders/${id}" />
        </el-form-item>
        <el-form-item label="请求头">
          <JsonEditor v-model="form.headers" :rows="4" allow-empty hint="JSON 文本；显示为 ****** 表示沿用已保存的密钥" />
        </el-form-item>
        <el-form-item label="默认参数">
          <JsonEditor v-model="form.paramsDefault" :rows="4" allow-empty />
        </el-form-item>
        <el-form-item label="Body 模板">
          <el-input v-model="form.bodyTemplate" type="textarea" :rows="4" placeholder="支持 ${参数名} 占位" />
        </el-form-item>
        <el-form-item label="连接超时">
          <el-input-number v-model="form.connectTimeoutMs" :min="1" :step="1000" controls-position="right" />
          <span class="muted" style="margin-left: 8px">毫秒，留空用平台默认</span>
        </el-form-item>
        <el-form-item label="读取超时">
          <el-input-number v-model="form.readTimeoutMs" :min="1" :step="1000" controls-position="right" />
        </el-form-item>
        <el-form-item label="分类">
          <el-input v-model="form.category" placeholder="如 订单 / 客户" />
        </el-form-item>
        <el-form-item label="说明">
          <el-input v-model="form.description" type="textarea" :rows="2" />
        </el-form-item>
      </el-form>
      <div style="display: flex; justify-content: flex-end; gap: 8px; margin-top: 18px">
        <el-button @click="drawerVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="save">保存</el-button>
      </div>
    </el-drawer>

    <el-dialog v-model="trialVisible" title="试调" width="760px">
      <div class="muted" style="margin-top: 0">填写本次调试参数，对应 URL / Body 里的 ${参数名}。</div>
      <JsonEditor v-model="trialParams" :rows="6" />
      <div style="margin-top: 12px; display: flex; align-items: center; gap: 10px">
        <el-button type="primary" :loading="trying" @click="runTrial">发送请求</el-button>
        <span v-if="trialResult" class="muted">
          状态 {{ trialResult.status }} · 耗时 {{ trialResult.durationMs }}ms
        </span>
      </div>
      <pre v-if="trialResult" class="json-box" style="margin-top: 12px">{{ trialBody }}</pre>
      <template #footer><el-button @click="trialVisible = false">关闭</el-button></template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { requestConfigApi } from '@/api/capability'
import type { RequestConfigRes, RequestConfigSaveReq, RequestConfigTrialRes } from '@/types'
import TablePager from '@/components/TablePager.vue'
import StatusTag from '@/components/StatusTag.vue'
import JsonEditor from '@/components/JsonEditor.vue'
import { useUserStore } from '@/stores/user'
import { isJsonText, prettyJson } from '@/utils'

const user = useUserStore()

const rows = ref<RequestConfigRes[]>([])
const total = ref(0)
const page = ref(1)
const size = ref(10)
const keyword = ref('')
const lifecycle = ref('')
const loading = ref(false)

const drawerVisible = ref(false)
const editing = ref(false)
const editingId = ref<number | null>(null)
const saving = ref(false)
const formRef = ref()
const form = reactive<RequestConfigSaveReq>({
  requestId: '',
  name: '',
  method: 'GET',
  url: '',
  headers: '',
  bodyTemplate: '',
  paramsDefault: '',
  connectTimeoutMs: null,
  readTimeoutMs: null,
  description: '',
  category: ''
})
const rules = {
  requestId: [{ required: true, message: '请输入请求 ID', trigger: 'blur' }],
  name: [{ required: true, message: '请输入名称', trigger: 'blur' }],
  method: [{ required: true, message: '请选择方法', trigger: 'change' }],
  url: [{ required: true, message: '请输入 URL', trigger: 'blur' }]
}

const trialVisible = ref(false)
const trialId = ref<number | null>(null)
const trialParams = ref('{\n  \n}')
const trialResult = ref<RequestConfigTrialRes | null>(null)
const trying = ref(false)
const trialBody = computed(() => prettyJson(trialResult.value?.body || ''))

async function load() {
  loading.value = true
  try {
    const res = await requestConfigApi.page({
      keyword: keyword.value || undefined,
      lifecycle: lifecycle.value || undefined,
      page: page.value,
      size: size.value
    })
    rows.value = res.list
    total.value = res.total
  } finally {
    loading.value = false
  }
}

function reload() {
  page.value = 1
  load()
}

function onPageChange(nextPage: number, nextSize: number) {
  page.value = nextPage
  size.value = nextSize
  load()
}

function openCreate() {
  editing.value = false
  editingId.value = null
  Object.assign(form, {
    requestId: '',
    name: '',
    method: 'GET',
    url: '',
    headers: '',
    bodyTemplate: '',
    paramsDefault: '',
    connectTimeoutMs: null,
    readTimeoutMs: null,
    description: '',
    category: ''
  })
  drawerVisible.value = true
}

async function openEdit(row: RequestConfigRes) {
  editing.value = true
  editingId.value = row.id
  try {
    const detail = await requestConfigApi.detail(row.id)
    Object.assign(form, {
      requestId: detail.requestId,
      name: detail.name,
      method: detail.method,
      url: detail.url,
      headers: detail.headers || '',
      bodyTemplate: detail.bodyTemplate || '',
      paramsDefault: detail.paramsDefault || '',
      connectTimeoutMs: detail.connectTimeoutMs,
      readTimeoutMs: detail.readTimeoutMs,
      description: detail.description || '',
      category: detail.category || ''
    })
    drawerVisible.value = true
  } catch {
    // 统一提示
  }
}

async function save() {
  const valid = await formRef.value?.validate().catch(() => false)
  if (!valid) return
  // "******" 是后端回显的占位串，表示沿用已保存的请求头，不能当 JSON 校验
  if (form.headers && form.headers !== '******' && !isJsonText(form.headers)) {
    ElMessage.warning('请求头必须是合法 JSON')
    return
  }
  if (!isJsonText(form.paramsDefault)) {
    ElMessage.warning('默认参数必须是合法 JSON')
    return
  }
  saving.value = true
  try {
    if (editing.value && editingId.value) {
      await requestConfigApi.update(editingId.value, form)
    } else {
      await requestConfigApi.create(form)
    }
    ElMessage.success('已保存')
    drawerVisible.value = false
    load()
  } finally {
    saving.value = false
  }
}

function openTrial(row: RequestConfigRes) {
  trialId.value = row.id
  trialResult.value = null
  trialParams.value = row.paramsDefault || '{\n  \n}'
  trialVisible.value = true
}

async function runTrial() {
  if (!trialId.value) return
  let params: Record<string, any> = {}
  try {
    params = JSON.parse(trialParams.value || '{}')
  } catch {
    ElMessage.warning('调试参数不是合法 JSON')
    return
  }
  trying.value = true
  try {
    trialResult.value = await requestConfigApi.trial(trialId.value, params)
  } finally {
    trying.value = false
  }
}

async function publish(row: RequestConfigRes) {
  try {
    await requestConfigApi.publish(row.id)
    ElMessage.success('已发布')
    load()
  } catch {
    // 统一提示
  }
}

async function offline(row: RequestConfigRes) {
  try {
    await requestConfigApi.offline(row.id)
    ElMessage.success('已下线')
    load()
  } catch {
    // 统一提示
  }
}

async function remove(row: RequestConfigRes) {
  try {
    await ElMessageBox.confirm(`确定删除请求配置「${row.name}」？引用它的 HTTP 步骤会失效。`, '删除配置', {
      type: 'warning',
      confirmButtonText: '删除'
    })
  } catch {
    return
  }
  try {
    await requestConfigApi.remove(row.id)
    ElMessage.success('已删除')
    load()
  } catch {
    // 统一提示
  }
}

onMounted(load)
</script>

<style scoped>
.mono {
  font-family: Consolas, Monaco, monospace;
  font-size: 12px;
  color: var(--text-soft);
}
</style>
