<template>
  <div>
    <div class="page-header">
      <h2 class="page-title">Token 管理</h2>
      <p class="page-desc">Token 决定 MCP 客户端实际能看见、能调用的能力子集。勾选能力创建后不可修改，需要变更请重建。</p>
    </div>

    <div class="card">
      <div class="toolbar">
        <el-select
          v-if="canReadUsers"
          v-model="filterUserId"
          placeholder="按用户筛选"
          clearable
          filterable
          remote
          :remote-method="searchUsers"
          :loading="usersLoading"
          style="width: 220px"
          @change="load"
        >
          <el-option v-for="item in users" :key="item.id" :label="`${item.displayName || item.username}（${item.username}）`" :value="item.id" />
        </el-select>
        <span v-else class="muted">缺少 user:read 权限，无法按用户筛选</span>
        <el-button @click="load">查询</el-button>
        <div class="toolbar__right">
          <el-button v-if="user.hasPerm('token:write')" type="primary" @click="openCreate">发放 Token</el-button>
        </div>
      </div>

      <el-table :data="rows" v-loading="loading" size="small">
        <el-table-column prop="tokenName" label="Token 名称" min-width="160" />
        <el-table-column label="所属用户" width="170">
          <template #default="{ row }">{{ userName(row.userId) }}</template>
        </el-table-column>
        <el-table-column label="前缀" width="130">
          <template #default="{ row }"><span class="mono">{{ row.tokenPrefix }}…</span></template>
        </el-table-column>
        <el-table-column label="能力" width="90">
          <template #default="{ row }">{{ row.capabilities?.length || 0 }} 个</template>
        </el-table-column>
        <el-table-column label="状态" width="90">
          <template #default="{ row }">
            <el-tag size="small" :type="row.isActive === 1 ? 'success' : 'info'">{{ row.isActive === 1 ? '启用' : '停用' }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="过期时间" width="170">
          <template #default="{ row }">{{ timeText(row.expireTime) }}</template>
        </el-table-column>
        <el-table-column v-if="user.hasPerm('token:write')" label="操作" width="180" fixed="right">
          <template #default="{ row }">
            <el-button text size="small" @click="toggle(row)">{{ row.isActive === 1 ? '停用' : '启用' }}</el-button>
            <el-button text size="small" type="danger" @click="remove(row)">删除</el-button>
          </template>
        </el-table-column>
        <template #empty><el-empty description="没有 Token" :image-size="60" /></template>
      </el-table>
    </div>

    <el-drawer v-model="drawerVisible" title="发放 Token" size="620px">
      <el-form label-width="96px" label-position="left">
        <el-form-item label="所属用户">
          <el-select
            v-if="canReadUsers"
            v-model="form.userId"
            filterable
            remote
            :remote-method="searchUsers"
            :loading="usersLoading"
            placeholder="搜索并选择用户"
            style="width: 100%"
            @change="loadCandidates"
          >
            <el-option v-for="item in users" :key="item.id" :label="`${item.displayName || item.username}（${item.username}）`" :value="item.id" />
          </el-select>
          <div v-else style="width: 100%">
            <el-input-number v-model="form.userId" :min="1" controls-position="right" placeholder="输入用户 ID" style="width: 200px" @change="loadCandidates" />
            <div class="muted" style="font-size: 12px">缺少 user:read 权限，只能直接输入用户 ID</div>
          </div>
        </el-form-item>
        <el-form-item label="Token 名称">
          <el-input v-model="form.tokenName" placeholder="如 Cursor 本地调试" />
        </el-form-item>
        <el-form-item label="过期时间">
          <el-date-picker
            v-model="form.expireTime"
            type="datetime"
            placeholder="留空表示永不过期"
            value-format="timestamp"
            style="width: 100%"
          />
        </el-form-item>
      </el-form>

      <div class="section-title">勾选能力（Token 可见子集）</div>
      <div v-if="!form.userId" class="muted">先选择用户，再展示该用户角色上限内的能力。</div>
      <CapabilityPicker v-else v-model="refs" :capabilities="candidates" />

      <div style="display: flex; justify-content: flex-end; gap: 8px; margin-top: 18px">
        <el-button @click="drawerVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="save">创建</el-button>
      </div>
    </el-drawer>

    <el-dialog v-model="plainVisible" title="Token 已创建" width="620px" :close-on-click-modal="false">
      <el-alert type="warning" :closable="false" show-icon title="明文只显示这一次，关闭后无法再次查看。" style="margin-bottom: 12px" />
      <div class="section-title">Token</div>
      <pre class="json-box small">{{ plainText }}</pre>
      <template v-if="cursorConfig">
        <div class="section-title" style="margin-top: 14px">Cursor 配置</div>
        <pre class="json-box small">{{ cursorConfig }}</pre>
      </template>
      <template #footer>
        <el-button @click="copyText(plainText)">复制 Token</el-button>
        <el-button type="primary" @click="plainVisible = false">我已保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { tokenApi } from '@/api/access'
import { userApi } from '@/api/rbac'
import type { CapabilityRef, CapabilityRes, TokenRes, UserRes } from '@/types'
import CapabilityPicker from '@/components/CapabilityPicker.vue'
import { useUserStore } from '@/stores/user'
import { timeText } from '@/utils'

const user = useUserStore()

const rows = ref<TokenRes[]>([])
const users = ref<UserRes[]>([])
const usersLoading = ref(false)
const loading = ref(false)
const filterUserId = ref<number | undefined>(undefined)
const canReadUsers = computed(() => user.hasPerm('user:read'))

const drawerVisible = ref(false)
const saving = ref(false)
const form = reactive<{ userId: number | undefined; tokenName: string; expireTime: number | null }>({
  userId: undefined,
  tokenName: '',
  expireTime: null
})
const refs = ref<CapabilityRef[]>([])
const candidates = ref<CapabilityRes[]>([])

const plainVisible = ref(false)
const plainText = ref('')
const cursorConfig = ref('')

const userMap = computed(() => {
  const map = new Map<number, string>()
  users.value.forEach((item) => map.set(item.id, item.displayName || item.username))
  return map
})

function userName(id: number) {
  return userMap.value.get(id) || `用户 ${id}`
}

async function load() {
  loading.value = true
  try {
    rows.value = await tokenApi.list(filterUserId.value)
  } finally {
    loading.value = false
  }
}

function mergeUsers(list: UserRes[]) {
  const map = new Map(users.value.map((item) => [item.id, item]))
  list.forEach((item) => map.set(item.id, item))
  users.value = Array.from(map.values())
}

/** 无 user:read 时直接跳过，不产生 403 */
async function loadUsers(keyword = '') {
  if (!canReadUsers.value) {
    users.value = []
    return
  }
  usersLoading.value = true
  try {
    const res = await userApi.page({ keyword: keyword || undefined, page: 1, size: 50 })
    mergeUsers(res.list)
  } catch {
    if (!keyword) users.value = []
  } finally {
    usersLoading.value = false
  }
}

function searchUsers(keyword: string) {
  loadUsers(keyword.trim())
}

async function loadCandidates() {
  candidates.value = []
  refs.value = []
  if (!form.userId) return
  try {
    candidates.value = await tokenApi.candidates(form.userId)
  } catch {
    candidates.value = []
  }
}

function openCreate() {
  Object.assign(form, { userId: undefined, tokenName: '', expireTime: null })
  refs.value = []
  candidates.value = []
  drawerVisible.value = true
}

async function save() {
  if (!form.userId) {
    ElMessage.warning('请选择所属用户')
    return
  }
  if (!form.tokenName.trim()) {
    ElMessage.warning('请填写 Token 名称')
    return
  }
  saving.value = true
  try {
    const res = await tokenApi.create({
      userId: form.userId,
      tokenName: form.tokenName.trim(),
      expireTime: form.expireTime,
      capabilities: refs.value
    })
    plainText.value = res.tokenPlainText
    cursorConfig.value = res.cursorConfig || ''
    plainVisible.value = true
    drawerVisible.value = false
    load()
  } finally {
    saving.value = false
  }
}

async function toggle(row: TokenRes) {
  try {
    await tokenApi.setActive(row.id, row.isActive === 1 ? 0 : 1)
    ElMessage.success(row.isActive === 1 ? '已停用' : '已启用')
    load()
  } catch {
    // 统一提示
  }
}

async function remove(row: TokenRes) {
  try {
    await ElMessageBox.confirm(`确定删除 Token「${row.tokenName}」？使用它的客户端会立即失效。`, '删除 Token', {
      type: 'warning',
      confirmButtonText: '删除'
    })
  } catch {
    return
  }
  try {
    await tokenApi.remove(row.id)
    ElMessage.success('已删除')
    load()
  } catch {
    // 统一提示
  }
}

async function copyText(text: string) {
  try {
    await navigator.clipboard.writeText(text)
    ElMessage.success('已复制')
  } catch {
    ElMessage.warning('复制失败，请手动选中复制')
  }
}

onMounted(() => {
  loadUsers()
  load()
})
</script>

<style scoped>
.mono {
  font-family: Consolas, Monaco, monospace;
  font-size: 12px;
}
</style>
