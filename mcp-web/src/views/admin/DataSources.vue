<template>
  <div>
    <div class="page-header">
      <h2 class="page-title">数据源管理</h2>
      <p class="page-desc">供 Tool 的 SQL 步骤引用的外部只读库。发布时会做连通性与只读校验。</p>
    </div>

    <div class="card">
      <div class="toolbar">
        <el-input v-model="keyword" placeholder="搜索编码或名称" clearable style="width: 220px" @keyup.enter="reload" @clear="reload" />
        <el-select v-model="lifecycle" placeholder="生命周期" clearable style="width: 130px" @change="reload">
          <el-option label="草稿" value="DRAFT" />
          <el-option label="已发布" value="PUBLISHED" />
          <el-option label="已下线" value="OFFLINE" />
        </el-select>
        <el-button @click="reload">查询</el-button>
        <div class="toolbar__right">
          <el-button v-if="user.hasPerm('datasource:write')" type="primary" @click="openCreate">新建数据源</el-button>
        </div>
      </div>

      <el-table :data="rows" v-loading="loading" size="small">
        <el-table-column label="数据源" min-width="180">
          <template #default="{ row }">
            <div>{{ row.name }}</div>
            <div class="mono">{{ row.datasourceKey }}</div>
          </template>
        </el-table-column>
        <el-table-column prop="dbType" label="类型" width="90" />
        <el-table-column prop="jdbcUrl" label="JDBC URL" min-width="260" show-overflow-tooltip />
        <el-table-column prop="username" label="账号" width="130" />
        <el-table-column label="状态" width="120">
          <template #default="{ row }"><StatusTag :lifecycle="row.lifecycle" /></template>
        </el-table-column>
        <el-table-column label="更新时间" width="160">
          <template #default="{ row }">{{ fmtTime(row.updateTime) }}</template>
        </el-table-column>
        <el-table-column v-if="user.hasPerm('datasource:write')" label="操作" width="220" fixed="right">
          <template #default="{ row }">
            <el-button v-if="row.lifecycle !== 'PUBLISHED'" text size="small" @click="openEdit(row)">编辑</el-button>
            <el-button text size="small" @click="testSaved(row)">测试</el-button>
            <el-button v-if="row.lifecycle !== 'PUBLISHED'" text size="small" @click="publish(row)">发布</el-button>
            <el-button v-else text size="small" @click="offline(row)">下线</el-button>
            <el-button v-if="row.lifecycle !== 'PUBLISHED'" text size="small" type="danger" @click="remove(row)">删除</el-button>
          </template>
        </el-table-column>
        <template #empty><el-empty description="没有数据源" :image-size="60" /></template>
      </el-table>

      <TablePager :page="page" :size="size" :total="total" @change="onPageChange" />
    </div>

    <el-drawer v-model="drawerVisible" :title="editing ? '编辑数据源' : '新建数据源'" size="720px">
      <el-form ref="formRef" :model="form" :rules="rules" label-width="120px" label-position="left">
        <el-form-item label="数据源编码" prop="datasourceKey">
          <el-input v-model="form.datasourceKey" :disabled="editing" placeholder="如 order_db，SQL 步骤按它引用" />
        </el-form-item>
        <el-form-item label="名称" prop="name">
          <el-input v-model="form.name" />
        </el-form-item>
        <el-form-item label="数据库类型">
          <el-select v-model="form.dbType" style="width: 200px">
            <el-option label="MySQL" value="MYSQL" />
          </el-select>
        </el-form-item>
        <el-form-item label="JDBC URL" prop="jdbcUrl">
          <el-input v-model="form.jdbcUrl" placeholder="jdbc:mysql://host:3306/db?useSSL=false" />
        </el-form-item>
        <el-form-item label="账号" prop="username">
          <el-input v-model="form.username" placeholder="必须是只读账号" />
        </el-form-item>
        <el-form-item label="密码">
          <el-input v-model="form.password" type="password" show-password :placeholder="editing ? '留空表示沿用原密码' : '连接密码'" />
        </el-form-item>
        <el-form-item label="附加参数">
          <JsonEditor v-model="form.extraJdbcProps" :rows="3" allow-empty hint="JSON 文本，可为空" />
        </el-form-item>
        <el-form-item label="说明">
          <el-input v-model="form.description" type="textarea" :rows="2" />
        </el-form-item>
      </el-form>

      <div style="display: flex; justify-content: space-between; align-items: center; margin-top: 18px">
        <el-button :loading="testing" @click="testForm">测试连接</el-button>
        <div style="display: flex; gap: 8px">
          <el-button @click="drawerVisible = false">取消</el-button>
          <el-button type="primary" :loading="saving" @click="save">保存</el-button>
        </div>
      </div>
    </el-drawer>
  </div>
</template>

<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { dataSourceApi } from '@/api/capability'
import type { DataSourceRes, DataSourceSaveReq } from '@/types'
import TablePager from '@/components/TablePager.vue'
import StatusTag from '@/components/StatusTag.vue'
import JsonEditor from '@/components/JsonEditor.vue'
import { useUserStore } from '@/stores/user'
import { fmtTime, isJsonText } from '@/utils'

const user = useUserStore()

const rows = ref<DataSourceRes[]>([])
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
const testing = ref(false)
const formRef = ref()
const form = reactive<DataSourceSaveReq>({
  datasourceKey: '',
  name: '',
  dbType: 'MYSQL',
  jdbcUrl: '',
  username: '',
  password: '',
  extraJdbcProps: '',
  description: ''
})
const rules = {
  datasourceKey: [{ required: true, message: '请输入数据源编码', trigger: 'blur' }],
  name: [{ required: true, message: '请输入名称', trigger: 'blur' }],
  jdbcUrl: [{ required: true, message: '请输入 JDBC URL', trigger: 'blur' }],
  username: [{ required: true, message: '请输入账号', trigger: 'blur' }]
}

async function load() {
  loading.value = true
  try {
    const res = await dataSourceApi.page({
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
    datasourceKey: '',
    name: '',
    dbType: 'MYSQL',
    jdbcUrl: '',
    username: '',
    password: '',
    extraJdbcProps: '',
    description: ''
  })
  drawerVisible.value = true
}

async function openEdit(row: DataSourceRes) {
  editing.value = true
  editingId.value = row.id
  try {
    const detail = await dataSourceApi.detail(row.id)
    Object.assign(form, {
      datasourceKey: detail.datasourceKey,
      name: detail.name,
      dbType: detail.dbType || 'MYSQL',
      jdbcUrl: detail.jdbcUrl,
      username: detail.username,
      password: '',
      extraJdbcProps: detail.extraJdbcProps || '',
      description: detail.description || ''
    })
    drawerVisible.value = true
  } catch {
    // 统一提示
  }
}

async function save() {
  const valid = await formRef.value?.validate().catch(() => false)
  if (!valid) return
  if (!isJsonText(form.extraJdbcProps)) {
    ElMessage.warning('附加参数必须是合法 JSON')
    return
  }
  saving.value = true
  try {
    const payload = { ...form, password: form.password || undefined }
    if (editing.value && editingId.value) {
      await dataSourceApi.update(editingId.value, payload)
    } else {
      await dataSourceApi.create(payload)
    }
    ElMessage.success('已保存')
    drawerVisible.value = false
    load()
  } finally {
    saving.value = false
  }
}

async function testForm() {
  const valid = await formRef.value?.validate().catch(() => false)
  if (!valid) return
  if (!isJsonText(form.extraJdbcProps)) {
    ElMessage.warning('附加参数必须是合法 JSON')
    return
  }
  testing.value = true
  try {
    // 编辑态密码留空时，用后端已保存的密码测试，避免拿空密码必然认证失败
    if (editing.value && editingId.value && !form.password) {
      await dataSourceApi.testSaved(editingId.value)
      ElMessage.success('连接测试通过（使用已保存的配置与密码）')
    } else {
      await dataSourceApi.test({ ...form })
      ElMessage.success('连接测试通过')
    }
  } finally {
    testing.value = false
  }
}

async function testSaved(row: DataSourceRes) {
  try {
    await dataSourceApi.testSaved(row.id)
    ElMessage.success('连接测试通过')
  } catch {
    // 统一提示
  }
}

async function publish(row: DataSourceRes) {
  try {
    await dataSourceApi.publish(row.id)
    ElMessage.success('已发布')
    load()
  } catch {
    // 统一提示
  }
}

async function offline(row: DataSourceRes) {
  try {
    await dataSourceApi.offline(row.id)
    ElMessage.success('已下线')
    load()
  } catch {
    // 统一提示
  }
}

async function remove(row: DataSourceRes) {
  try {
    await ElMessageBox.confirm(`确定删除数据源「${row.name}」？引用它的 SQL 步骤会失效。`, '删除数据源', {
      type: 'warning',
      confirmButtonText: '删除'
    })
  } catch {
    return
  }
  try {
    await dataSourceApi.remove(row.id)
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
