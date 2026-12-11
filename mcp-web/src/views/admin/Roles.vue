<template>
  <div>
    <div class="page-header">
      <h2 class="page-title">角色与权限</h2>
      <p class="page-desc">角色决定后台权限点，以及可作为 Token 上限的能力范围。</p>
    </div>

    <div class="card">
      <div class="toolbar">
        <span class="muted">共 {{ rows.length }} 个角色</span>
        <div class="toolbar__right">
          <el-button v-if="user.hasPerm('role:write')" type="primary" @click="openCreate">新建角色</el-button>
        </div>
      </div>

      <el-table :data="rows" v-loading="loading" size="small">
        <el-table-column prop="roleCode" label="角色编码" width="150">
          <template #default="{ row }">
            <span class="mono">{{ row.roleCode }}</span>
            <el-tag v-if="row.isBuiltin === 1" size="small" type="warning" effect="plain" style="margin-left: 6px">内置</el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="roleName" label="角色名称" min-width="140" />
        <el-table-column prop="description" label="说明" min-width="200" show-overflow-tooltip />
        <el-table-column label="权限点" width="100">
          <template #default="{ row }">{{ row.permCodes?.length || 0 }} 个</template>
        </el-table-column>
        <el-table-column label="状态" width="90">
          <template #default="{ row }">
            <el-tag :type="row.isEnabled === 1 ? 'success' : 'info'" size="small">
              {{ row.isEnabled === 1 ? '启用' : '禁用' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column v-if="user.hasPerm('role:write')" label="操作" width="230" fixed="right">
          <template #default="{ row }">
            <template v-if="row.isBuiltin !== 1">
              <el-button text size="small" @click="openEdit(row)">编辑</el-button>
              <el-button text size="small" @click="openGrant(row)">能力授权</el-button>
              <el-button text size="small" type="danger" @click="remove(row)">删除</el-button>
            </template>
            <span v-else class="muted">内置角色不可修改</span>
          </template>
        </el-table-column>
        <template #empty><el-empty description="没有角色" :image-size="60" /></template>
      </el-table>
    </div>

    <el-drawer v-model="drawerVisible" :title="editing ? '编辑角色' : '新建角色'" size="600px">
      <el-form ref="formRef" :model="form" :rules="rules" label-width="96px" label-position="left">
        <el-form-item label="角色编码" prop="roleCode">
          <el-input v-model="form.roleCode" :disabled="editing" placeholder="如 ops_admin，创建后不可改" />
        </el-form-item>
        <el-form-item label="角色名称" prop="roleName">
          <el-input v-model="form.roleName" placeholder="中文名称" />
        </el-form-item>
        <el-form-item label="角色说明">
          <el-input v-model="form.description" type="textarea" :rows="2" />
        </el-form-item>
        <el-form-item label="状态">
          <el-switch v-model="form.isEnabled" :active-value="1" :inactive-value="0" active-text="启用" inactive-text="禁用" />
        </el-form-item>
      </el-form>

      <div class="section-title">权限点</div>
      <PermissionPicker v-model="form.permCodes" :permissions="permissions" />

      <div style="display: flex; justify-content: flex-end; gap: 8px; margin-top: 18px">
        <el-button @click="drawerVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="save">保存</el-button>
      </div>
    </el-drawer>

    <el-drawer v-model="grantVisible" title="能力授权" size="600px">
      <p class="muted" style="margin-top: 0">
        这里勾选的是该角色可作为 Token 选择的能力上限，保存后整体替换。只有已发布的能力可以被授权。
      </p>
      <el-alert
        v-if="grantError"
        type="error"
        :closable="false"
        show-icon
        :title="grantError"
        style="margin-bottom: 14px"
      />
      <CapabilityPicker v-model="grantRefs" :capabilities="options" />
      <div style="display: flex; justify-content: flex-end; gap: 8px; margin-top: 18px">
        <el-button @click="grantVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" :disabled="!grantLoaded" @click="saveGrant">保存授权</el-button>
      </div>
    </el-drawer>
  </div>
</template>

<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { roleApi, permissionApi } from '@/api/rbac'
import type { CapabilityRef, CapabilityRes, PermissionRes, RoleRes } from '@/types'
import PermissionPicker from '@/components/PermissionPicker.vue'
import CapabilityPicker from '@/components/CapabilityPicker.vue'
import { useUserStore } from '@/stores/user'

const user = useUserStore()

const rows = ref<RoleRes[]>([])
const permissions = ref<PermissionRes[]>([])
const loading = ref(false)
const saving = ref(false)

const drawerVisible = ref(false)
const editing = ref(false)
const editingId = ref<number | null>(null)
const formRef = ref()
const form = reactive({ roleCode: '', roleName: '', description: '', isEnabled: 1, permCodes: [] as string[] })
const rules = {
  roleCode: [{ required: true, message: '请输入角色编码', trigger: 'blur' }],
  roleName: [{ required: true, message: '请输入角色名称', trigger: 'blur' }]
}

const grantVisible = ref(false)
const grantRole = ref<RoleRes | null>(null)
const grantRefs = ref<CapabilityRef[]>([])
const options = ref<CapabilityRes[]>([])
const grantLoaded = ref(false)
const grantError = ref('')

async function load() {
  loading.value = true
  try {
    rows.value = await roleApi.list()
  } finally {
    loading.value = false
  }
}

async function loadPermissions() {
  try {
    permissions.value = await permissionApi.list()
  } catch {
    permissions.value = []
  }
}

function openCreate() {
  editing.value = false
  editingId.value = null
  Object.assign(form, { roleCode: '', roleName: '', description: '', isEnabled: 1, permCodes: [] })
  drawerVisible.value = true
}

async function openEdit(row: RoleRes) {
  editing.value = true
  editingId.value = row.id
  try {
    const detail = await roleApi.detail(row.id)
    Object.assign(form, {
      roleCode: detail.roleCode,
      roleName: detail.roleName,
      description: detail.description || '',
      isEnabled: detail.isEnabled,
      permCodes: detail.permCodes || []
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
    const payload = {
      roleCode: form.roleCode.trim(),
      roleName: form.roleName.trim(),
      description: form.description,
      isEnabled: form.isEnabled,
      permCodes: form.permCodes
    }
    if (editing.value && editingId.value) {
      await roleApi.update(editingId.value, payload)
    } else {
      await roleApi.create(payload)
    }
    ElMessage.success('已保存')
    drawerVisible.value = false
    load()
  } finally {
    saving.value = false
  }
}

async function openGrant(row: RoleRes) {
  grantRole.value = row
  grantRefs.value = []
  options.value = []
  grantLoaded.value = false
  grantError.value = ''
  grantVisible.value = true
  try {
    const [current, capabilityOptions] = await Promise.all([roleApi.capabilities(row.id), roleApi.capabilityOptions()])
    grantRefs.value = current || []
    options.value = capabilityOptions || []
    grantLoaded.value = true
  } catch {
    // 拉取失败时禁止保存，避免把现有授权整体清空
    grantError.value = '授权数据加载失败，请关闭后重试；当前不会提交任何变更。'
  }
}

async function saveGrant() {
  if (!grantRole.value || !grantLoaded.value) return
  saving.value = true
  try {
    await roleApi.saveCapabilities(grantRole.value.id, grantRefs.value)
    ElMessage.success('授权已保存')
    grantVisible.value = false
    load()
  } finally {
    saving.value = false
  }
}

async function remove(row: RoleRes) {
  try {
    await ElMessageBox.confirm(`确定删除角色「${row.roleName}」？该角色下的用户会失去这些权限。`, '删除角色', {
      type: 'warning',
      confirmButtonText: '删除'
    })
  } catch {
    return
  }
  try {
    await roleApi.remove(row.id)
    ElMessage.success('已删除')
    load()
  } catch {
    // 统一提示
  }
}

onMounted(() => {
  load()
  loadPermissions()
})
</script>

<style scoped>
.mono {
  font-family: Consolas, Monaco, monospace;
  font-size: 12.5px;
}
</style>
