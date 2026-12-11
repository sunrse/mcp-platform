<template>
  <div>
    <div class="page-header">
      <h2 class="page-title">概览</h2>
      <p class="page-desc">平台当前规模与最近调用。指标按你的权限点显隐，没有权限的数据不请求。</p>
    </div>

    <div class="stat-grid">
      <div v-for="card in visibleCards" :key="card.key" class="stat-card" style="cursor: pointer" @click="router.push(card.path)">
        <div class="stat-card__label">{{ card.label }}</div>
        <div class="stat-card__value">{{ loading ? '—' : card.value ?? '—' }}</div>
        <div class="stat-card__hint">{{ card.hint }}</div>
      </div>
    </div>

    <div v-if="visibleCards.length === 0" class="card">
      <el-empty description="当前账号没有可查看的统计数据" />
    </div>

    <div v-if="user.hasPerm('audit:read')" class="card">
      <div class="toolbar">
        <div class="section-title" style="margin: 0">最近调用</div>
        <div class="toolbar__right">
          <el-button size="small" :loading="loading" @click="loadAll">刷新数据</el-button>
          <el-button size="small" text @click="router.push('/admin/audits')">查看全部</el-button>
        </div>
      </div>
      <el-table :data="recent" size="small" v-loading="loading">
        <el-table-column label="时间" width="160">
          <template #default="{ row }">{{ fmtTime(row.createTime) }}</template>
        </el-table-column>
        <el-table-column label="来源" width="80">
          <template #default="{ row }"><StatusTag :phase="row.phase" /></template>
        </el-table-column>
        <el-table-column label="能力" min-width="180">
          <template #default="{ row }">
            <div>{{ row.capabilityName || '-' }}</div>
            <div class="muted mono">{{ row.capabilityCode || '-' }}</div>
          </template>
        </el-table-column>
        <el-table-column prop="action" label="动作" width="100" />
        <el-table-column label="用户" width="130">
          <template #default="{ row }">{{ row.userName || row.userId || '-' }}</template>
        </el-table-column>
        <el-table-column label="结果" width="90">
          <template #default="{ row }"><StatusTag :status="row.status" /></template>
        </el-table-column>
        <el-table-column label="耗时" width="90">
          <template #default="{ row }">{{ row.durationMs == null ? '-' : `${row.durationMs}ms` }}</template>
        </el-table-column>
        <template #empty><el-empty description="暂无调用记录" :image-size="60" /></template>
      </el-table>
    </div>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import dayjs from 'dayjs'
import { useUserStore } from '@/stores/user'
import { userApi } from '@/api/rbac'
import { roleApi } from '@/api/rbac'
import { tokenApi } from '@/api/access'
import { capabilityApi, dataSourceApi, requestConfigApi } from '@/api/capability'
import { auditApi } from '@/api/audit'
import type { AuditLogRes } from '@/types'
import StatusTag from '@/components/StatusTag.vue'
import { fmtTime } from '@/utils'

const router = useRouter()
const user = useUserStore()
const loading = ref(false)

const stats = ref<Record<string, number | null>>({
  users: null,
  roles: null,
  tokens: null,
  capabilities: null,
  requests: null,
  datasources: null,
  todayCalls: null
})
const recent = ref<AuditLogRes[]>([])

const cards = computed(() => [
  { key: 'users', label: '用户总数', value: stats.value.users, perm: 'user:read', path: '/admin/users', hint: '后台账号' },
  { key: 'roles', label: '角色数', value: stats.value.roles, perm: 'role:read', path: '/admin/roles', hint: '含内置 ADMIN' },
  { key: 'tokens', label: 'MCP Token', value: stats.value.tokens, perm: 'token:read', path: '/admin/tokens', hint: '全平台发放' },
  { key: 'capabilities', label: '已发布能力', value: stats.value.capabilities, perm: 'capability:read', path: '/admin/capabilities', hint: '四类能力合计' },
  { key: 'requests', label: '请求配置', value: stats.value.requests, perm: 'request-config:read', path: '/admin/request-configs', hint: 'HTTP 接入配置' },
  { key: 'datasources', label: '数据源', value: stats.value.datasources, perm: 'datasource:read', path: '/admin/datasources', hint: '只读数据源' },
  { key: 'todayCalls', label: '今日调用', value: stats.value.todayCalls, perm: 'audit:read', path: '/admin/audits', hint: 'MCP + 后台' }
])

const visibleCards = computed(() => cards.value.filter((card) => user.hasPerm(card.perm)))

async function safe(key: string, task: () => Promise<number>) {
  try {
    stats.value[key] = await task()
  } catch {
    stats.value[key] = null
  }
}

async function loadAll() {
  loading.value = true
  const tasks: Promise<void>[] = []
  if (user.hasPerm('user:read')) {
    tasks.push(safe('users', async () => (await userApi.page({ page: 1, size: 1 })).total))
  }
  if (user.hasPerm('role:read')) {
    tasks.push(safe('roles', async () => (await roleApi.list()).length))
  }
  if (user.hasPerm('token:read')) {
    tasks.push(safe('tokens', async () => (await tokenApi.list()).length))
  }
  if (user.hasPerm('capability:read')) {
    tasks.push(safe('capabilities', async () => (await capabilityApi.page({ lifecycle: 'PUBLISHED', page: 1, size: 1 })).total))
  }
  if (user.hasPerm('request-config:read')) {
    tasks.push(safe('requests', async () => (await requestConfigApi.page({ page: 1, size: 1 })).total))
  }
  if (user.hasPerm('datasource:read')) {
    tasks.push(safe('datasources', async () => (await dataSourceApi.page({ page: 1, size: 1 })).total))
  }
  if (user.hasPerm('audit:read')) {
    const start = dayjs().startOf('day').format('YYYY-MM-DD HH:mm:ss')
    const end = dayjs().endOf('day').format('YYYY-MM-DD HH:mm:ss')
    tasks.push(safe('todayCalls', async () => (await auditApi.page({ startTime: start, endTime: end, page: 1, size: 1 })).total))
  }
  await Promise.allSettled(tasks)

  if (user.hasPerm('audit:read')) {
    try {
      recent.value = (await auditApi.page({ page: 1, size: 10 })).list
    } catch {
      recent.value = []
    }
  }
  loading.value = false
}

onMounted(loadAll)
</script>

<style scoped>
.mono {
  font-family: Consolas, Monaco, monospace;
  font-size: 12px;
  color: var(--text-soft);
}
</style>
