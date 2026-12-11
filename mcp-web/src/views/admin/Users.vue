<template>
  <div>
    <div class="page-header">
      <h2 class="page-title">用户管理</h2>
      <p class="page-desc">后台账号与角色分配。用户名和密码创建后不可修改，改密走「重置密码」。</p>
    </div>

    <div class="card">
      <div class="toolbar">
        <el-input v-model="keyword" placeholder="搜索用户名或显示名" clearable style="width: 260px" @keyup.enter="reload" @clear="reload" />
        <el-button @click="reload">查询</el-button>
        <div class="toolbar__right">
          <el-button type="primary" v-if="user.hasPerm('user:write')" @click="openCreate">新建用户</el-button>
        </div>
      </div>

      <el-table :data="rows" v-loading="loading" size="small">
        <el-table-column prop="username" label="用户名" min-width="150" />
        <el-table-column prop="displayName" label="显示名称" min-width="150" />
        <el-table-column label="角色" min-width="220">
          <template #default="{ row }">
            <el-tag v-for="code in row.roleCodes" :key="code" size="small" effect="plain" style="margin-right: 6px">
              {{ code }}
            </el-tag>
            <span v-if="!row.roleCodes?.length" class="muted">未分配</span>
          </template>
        </el-table-column>
        <el-table-column label="状态" width="100">
          <template #default="{ row }">
            <el-tag :type="row.isEnabled === 1 ? 'success' : 'info'" size="small">
              {{ row.isEnabled === 1 ? '启用' : '禁用' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="创建时间" width="170">
          <template #default="{ row }">{{ fmtTime(row.createTime) }}</template>
        </el-table-column>
        <el-table-column v-if="user.hasPerm('user:write')" label="操作" width="220" fixed="right">
          <template #default="{ row }">
            <el-button text size="small" @click="openEdit(row)">编辑</el-button>
            <el-button text size="small" @click="openReset(row)">重置密码</el-button>
            <el-button text size="small" type="danger" @click="remove(row)">删除</el-button>
          </template>
        </el-table-column>
        <template #empty><el-empty description="没有用户" :image-size="60" /></template>
      </el-table>

      <TablePager :page="page" :size="size" :total="total" @change="onPageChange" />
    </div>

    <el-drawer v-model="drawerVisible" :title="editing ? '编辑用户' : '新建用户'" size="520px">
      <el-form ref="formRef" :model="form" :rules="rules" label-width="96px" label-position="left">
        <el-form-item label="用户名" prop="username">
          <el-input v-model="form.username" :disabled="editing" placeholder="登录用户名" />
        </el-form-item>
        <el-form-item v-if="!editing" label="初始密码" prop="password">
          <el-input v-model="form.password" type="password" show-password placeholder="至少 6 位" />
        </el-form-item>
        <el-form-item label="显示名称">
          <el-input v-model="form.displayName" placeholder="用于界面展示" />
        </el-form-item>
        <el-form-item label="账号状态">
          <el-switch v-model="form.isEnabled" :active-value="1" :inactive-value="0" active-text="启用" inactive-text="禁用" />
        </el-form-item>
        <el-form-item label="角色">
          <el-select v-model="form.roleCodes" multiple filterable placeholder="选择角色" style="width: 100%">
            <el-option v-for="role in roles" :key="role.roleCode" :label="`${role.roleName}（${role.roleCode}）`" :value="role.roleCode" />
          </el-select>
        </el-form-item>
      </el-form>
      <div class="muted" style="margin: 4px 0 16px">
        注意：后端按整包更新处理，保存时会一起提交显示名、状态与角色。
      </div>
      <div style="display: flex; justify-content: flex-end; gap: 8px">
        <el-button @click="drawerVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="save">保存</el-button>
      </div>
    </el-drawer>

    <el-dialog v-model="resetVisible" title="重置密码" width="440px">
      <el-form label-width="80px">
        <el-form-item label="新密码">
          <el-input v-model="newPassword" type="password" show-password />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="resetVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="confirmReset">确认重置</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { userApi, roleApi } from '@/api/rbac'
import type { RoleRes, UserRes } from '@/types'
import TablePager from '@/components/TablePager.vue'
import { useUserStore } from '@/stores/user'
import { fmtTime } from '@/utils'

const user = useUserStore()

const rows = ref<UserRes[]>([])
const roles = ref<RoleRes[]>([])
const total = ref(0)
const page = ref(1)
const size = ref(10)
const keyword = ref('')
const loading = ref(false)
const saving = ref(false)

const drawerVisible = ref(false)
const editing = ref(false)
const editingId = ref<number | null>(null)
const formRef = ref()
const form = reactive({
  username: '',
  password: '',
  displayName: '',
  isEnabled: 1,
  roleCodes: [] as string[]
})

const rules = {
  username: [{ required: true, message: '请输入用户名', trigger: 'blur' }],
  password: [{ required: true, message: '请输入初始密码', trigger: 'blur' }]
}

const resetVisible = ref(false)
const resetUserId = ref<number | null>(null)
const newPassword = ref('')

async function load() {
  loading.value = true
  try {
    const res = await userApi.page({ keyword: keyword.value || undefined, page: page.value, size: size.value })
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

async function loadRoles() {
  try {
    roles.value = await roleApi.list()
  } catch {
    roles.value = []
  }
}

function openCreate() {
  editing.value = false
  editingId.value = null
  Object.assign(form, { username: '', password: '', displayName: '', isEnabled: 1, roleCodes: [] })
  drawerVisible.value = true
}

async function openEdit(row: UserRes) {
  editing.value = true
  editingId.value = row.id
  try {
    const detail = await userApi.detail(row.id)
    Object.assign(form, {
      username: detail.username,
      password: '',
      displayName: detail.displayName || '',
      isEnabled: detail.isEnabled,
      roleCodes: detail.roleCodes || []
    })
    drawerVisible.value = true
  } catch {
    // 统一提示
  }
}

async function save() {
  const valid = await formRef.value?.validate().catch(() => false)
  if (!valid) return
  saving.value = true
  try {
    if (editing.value && editingId.value) {
      await userApi.update(editingId.value, {
        displayName: form.displayName,
        isEnabled: form.isEnabled,
        roleCodes: form.roleCodes
      })
      ElMessage.success('已保存')
    } else {
      await userApi.create({
        username: form.username.trim(),
        password: form.password,
        displayName: form.displayName,
        isEnabled: form.isEnabled,
        roleCodes: form.roleCodes
      })
      ElMessage.success('已创建')
    }
    drawerVisible.value = false
    load()
  } finally {
    saving.value = false
  }
}

function openReset(row: UserRes) {
  resetUserId.value = row.id
  newPassword.value = ''
  resetVisible.value = true
}

async function confirmReset() {
  if (!resetUserId.value) return
  if (!newPassword.value.trim()) {
    ElMessage.warning('请输入新密码')
    return
  }
  saving.value = true
  try {
    await userApi.resetPassword(resetUserId.value, newPassword.value)
    ElMessage.success('密码已重置')
    resetVisible.value = false
  } finally {
    saving.value = false
  }
}

async function remove(row: UserRes) {
  try {
    await ElMessageBox.confirm(`确定删除用户「${row.username}」？该用户的 Token 会一并清理。`, '删除用户', {
      type: 'warning',
      confirmButtonText: '删除'
    })
  } catch {
    return
  }
  try {
    await userApi.remove(row.id)
    ElMessage.success('已删除')
    load()
  } catch {
    // 统一提示
  }
}

onMounted(() => {
  load()
  loadRoles()
})
</script>
