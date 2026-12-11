<template>
  <div>
    <div class="page-header">
      <h2 class="page-title">能力管理</h2>
      <p class="page-desc">四类能力共用一张表。内置能力由代码注册，只能查看；用户能力可编辑、发布、下线。</p>
    </div>

    <div class="card">
      <div class="tabs-row">
        <el-radio-group v-model="activeType" @change="switchType">
          <el-radio-button v-for="tab in typeTabs" :key="tab.value" :value="tab.value">
            {{ tab.label }}
            <span v-if="countsLoaded" class="tab-count">{{ counts[tab.value] ?? 0 }}</span>
          </el-radio-button>
        </el-radio-group>
        <div class="toolbar" style="margin: 0">
          <el-input v-model="keyword" placeholder="搜索编码或名称" clearable style="width: 200px" @keyup.enter="reload" @clear="reload" />
          <el-select v-model="lifecycle" placeholder="生命周期" clearable style="width: 120px" @change="reload">
            <el-option label="草稿" value="DRAFT" />
            <el-option label="已发布" value="PUBLISHED" />
            <el-option label="已下线" value="OFFLINE" />
          </el-select>
          <el-button @click="reload">查询</el-button>
          <el-button v-if="hasFilter" text @click="resetFilters">重置</el-button>
          <el-dropdown v-if="user.hasPerm('capability:write')" @command="openCreate">
            <el-button type="primary">新建能力</el-button>
            <template #dropdown>
              <el-dropdown-menu>
                <el-dropdown-item command="TOOL">Tool</el-dropdown-item>
                <el-dropdown-item command="PROMPT">Prompt</el-dropdown-item>
                <el-dropdown-item command="RESOURCE">Resource</el-dropdown-item>
                <el-dropdown-item command="SKILL">Skill</el-dropdown-item>
              </el-dropdown-menu>
            </template>
          </el-dropdown>
        </div>
      </div>

      <el-table :data="rows" v-loading="loading" size="small">
        <el-table-column label="能力" min-width="230">
          <template #default="{ row }">
            <div class="cap-name">{{ row.name }}</div>
            <div class="mono">{{ row.capabilityCode }}</div>
          </template>
        </el-table-column>
        <el-table-column label="类型" width="100">
          <template #default="{ row }">
            <el-tag size="small" :type="(TYPE_TAG[row.capabilityType as CapabilityType] as any)">{{ TYPE_LABEL[row.capabilityType as CapabilityType] }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="来源" width="90">
          <template #default="{ row }">
            <el-tag size="small" :type="row.source === 'BUILTIN' ? 'info' : 'primary'" effect="plain">
              {{ row.source === 'BUILTIN' ? '内置' : '用户' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="分类" width="110" show-overflow-tooltip>
          <template #default="{ row }">{{ row.category || '-' }}</template>
        </el-table-column>
        <el-table-column label="状态" width="130">
          <template #default="{ row }"><StatusTag :lifecycle="row.lifecycle" :visibility="row.visibility" /></template>
        </el-table-column>
        <el-table-column label="更新时间" width="160">
          <template #default="{ row }">{{ fmtTime(row.updateTime) }}</template>
        </el-table-column>
        <el-table-column label="操作" width="170" fixed="right">
          <template #default="{ row }">
            <el-button text size="small" @click="showDetail(row)">查看</el-button>
            <el-button v-if="canEditRow(row)" text size="small" @click="openEdit(row)">编辑</el-button>
            <el-dropdown
              v-if="hasRowActions(row)"
              trigger="click"
              style="margin-left: 8px"
              @command="(command: string) => onCommand(command, row)"
            >
              <el-button text size="small">更多<el-icon class="el-icon--right"><ArrowDown /></el-icon></el-button>
              <template #dropdown>
                <el-dropdown-menu>
                  <el-dropdown-item v-if="canPublishRow(row)" command="publish">发布</el-dropdown-item>
                  <el-dropdown-item v-if="row.lifecycle === 'PUBLISHED'" command="offline">下线</el-dropdown-item>
                  <el-dropdown-item
                    v-if="row.source === 'USER' && row.lifecycle !== 'PUBLISHED'"
                    command="delete"
                    divided
                  >删除</el-dropdown-item>
                </el-dropdown-menu>
              </template>
            </el-dropdown>
          </template>
        </el-table-column>
        <template #empty>
          <el-empty :description="hasFilter ? '没有匹配的能力，试试调整筛选条件' : '还没有能力'" :image-size="60" />
        </template>
      </el-table>

      <TablePager :page="page" :size="size" :total="total" @change="onPageChange" />
    </div>

    <el-drawer v-model="drawerVisible" :title="editing ? '编辑能力' : '新建能力'" size="min(860px, 100%)">
      <CapabilityForm v-model="form" :type="formType" :code-disabled="editing" />
      <div style="display: flex; justify-content: flex-end; gap: 8px; margin-top: 18px">
        <el-button @click="drawerVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="save">保存</el-button>
      </div>
    </el-drawer>

    <CapabilityDetail v-model:visible="detailVisible" :item="detailItem" />
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, reactive, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { capabilityApi } from '@/api/capability'
import { useUserStore } from '@/stores/user'
import type { CapabilityRes, CapabilitySaveReq, CapabilityType } from '@/types'
import TablePager from '@/components/TablePager.vue'
import StatusTag from '@/components/StatusTag.vue'
import CapabilityForm from '@/components/capability/CapabilityForm.vue'
import CapabilityDetail from '@/components/CapabilityDetail.vue'
import {
  fmtTime,
  prettyDefinition,
  TYPE_LABEL,
  TYPE_TAG,
  defaultCapabilityDefinition,
  validateCapabilityDefinition
} from '@/utils'

const route = useRoute()
const router = useRouter()
const user = useUserStore()

const TYPES: CapabilityType[] = ['TOOL', 'PROMPT', 'RESOURCE', 'SKILL']

function normalizeType(value: unknown): CapabilityType | '' {
  const key = String(value || '').toUpperCase()
  return (TYPES as string[]).includes(key) ? (key as CapabilityType) : ''
}

const rows = ref<CapabilityRes[]>([])
const total = ref(0)
const page = ref(1)
const size = ref(10)
const keyword = ref('')
const lifecycle = ref('')
const activeType = ref<CapabilityType | ''>(normalizeType(route.query.type))
const loading = ref(false)

/** 各类型数量，进入页面时取一次，用于 tab 上的角标 */
const counts = ref<Record<string, number>>({ '': 0, TOOL: 0, PROMPT: 0, RESOURCE: 0, SKILL: 0 })
const countsLoaded = ref(false)

const typeTabs = computed(() => [
  { value: '' as const, label: '全部' },
  ...TYPES.map((type) => ({ value: type, label: TYPE_LABEL[type] }))
])

const hasFilter = computed(() => Boolean(activeType.value || keyword.value || lifecycle.value))

const drawerVisible = ref(false)
const editing = ref(false)
const editingId = ref<number | null>(null)
const formType = ref<CapabilityType>('TOOL')
const saving = ref(false)
const form = reactive<CapabilitySaveReq>({
  capabilityType: 'TOOL',
  capabilityCode: '',
  name: '',
  description: '',
  category: '',
  definition: '',
  visibility: 'PRIVATE',
  rateLimitPerMinute: null
})

const detailVisible = ref(false)
const detailItem = ref<CapabilityRes | null>(null)

async function load() {
  loading.value = true
  try {
    const res = await capabilityApi.page({
      capabilityType: activeType.value || undefined,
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

async function loadCounts() {
  if (!user.hasPerm('capability:read')) return
  const keys: (CapabilityType | '')[] = ['', ...TYPES]
  await Promise.allSettled(
    keys.map(async (type) => {
      try {
        const res = await capabilityApi.page({ capabilityType: type || undefined, page: 1, size: 1 }, true)
        counts.value[type] = res.total
      } catch {
        counts.value[type] = 0
      }
    })
  )
  countsLoaded.value = true
}

function reload() {
  page.value = 1
  load()
}

function switchType() {
  router.replace({
    path: route.path,
    query: activeType.value ? { type: activeType.value } : {}
  })
}

function resetFilters() {
  keyword.value = ''
  lifecycle.value = ''
  activeType.value = ''
  router.replace({ path: route.path })
  reload()
}

function onPageChange(nextPage: number, nextSize: number) {
  page.value = nextPage
  size.value = nextSize
  load()
}

// 侧边菜单或浏览器前进后退切换类型时，同步列表
watch(
  () => route.query.type,
  (value) => {
    const next = normalizeType(value)
    if (next === activeType.value) return
    activeType.value = next
    reload()
  }
)

function canEditRow(row: CapabilityRes): boolean {
  return user.hasPerm('capability:write') && row.source === 'USER' && row.lifecycle !== 'PUBLISHED'
}

function canPublishRow(row: CapabilityRes): boolean {
  return user.hasPerm('capability:write') && row.source === 'USER' && row.lifecycle !== 'PUBLISHED'
}

function hasRowActions(row: CapabilityRes): boolean {
  return user.hasPerm('capability:write') && row.source === 'USER'
}

function onCommand(command: string, row: CapabilityRes) {
  if (command === 'publish') publish(row)
  else if (command === 'offline') offline(row)
  else if (command === 'delete') remove(row)
}

function openCreate(type: CapabilityType) {
  editing.value = false
  editingId.value = null
  formType.value = type
  Object.assign(form, {
    capabilityType: type,
    capabilityCode: '',
    name: '',
    description: '',
    category: '',
    definition: prettyDefinition(defaultCapabilityDefinition(type)),
    visibility: 'PRIVATE',
    rateLimitPerMinute: null
  })
  drawerVisible.value = true
}

function openEdit(row: CapabilityRes) {
  if (row.source === 'BUILTIN') {
    ElMessage.info('内置能力由服务端注册，只能查看不能编辑')
    return
  }
  editing.value = true
  editingId.value = row.id
  formType.value = row.capabilityType
  Object.assign(form, {
    capabilityType: row.capabilityType,
    capabilityCode: row.capabilityCode,
    name: row.name,
    description: row.description || '',
    category: row.category || '',
    definition: prettyDefinition(row.definition),
    visibility: row.visibility,
    rateLimitPerMinute: row.rateLimitPerMinute
  })
  drawerVisible.value = true
}

async function save() {
  if (!form.capabilityCode.trim()) {
    ElMessage.warning('请填写能力编码')
    return
  }
  if (!form.name.trim()) {
    ElMessage.warning('请填写能力名称')
    return
  }
  const definitionError = validateCapabilityDefinition(formType.value, form.definition)
  if (definitionError) {
    ElMessage.warning(definitionError)
    return
  }
  saving.value = true
  try {
    if (editing.value && editingId.value) {
      await capabilityApi.update(editingId.value, form)
    } else {
      await capabilityApi.create(form)
    }
    ElMessage.success('已保存')
    drawerVisible.value = false
    load()
    loadCounts()
  } finally {
    saving.value = false
  }
}

function showDetail(row: CapabilityRes) {
  detailItem.value = row
  detailVisible.value = true
}

async function publish(row: CapabilityRes) {
  try {
    await capabilityApi.publish(row.id)
    ElMessage.success('已发布')
    load()
    loadCounts()
  } catch {
    // 统一提示
  }
}

async function offline(row: CapabilityRes) {
  try {
    await capabilityApi.offline(row.id)
    ElMessage.success('已下线')
    load()
    loadCounts()
  } catch {
    // 统一提示
  }
}

async function remove(row: CapabilityRes) {
  try {
    await ElMessageBox.confirm(
      `确定删除能力「${row.name}」？该能力会从角色授权和 Token 勾选中一并移除。`,
      '删除能力',
      { type: 'warning', confirmButtonText: '删除' }
    )
  } catch {
    return
  }
  try {
    await capabilityApi.remove(row.id)
    ElMessage.success('已删除')
    load()
    loadCounts()
  } catch {
    // 统一提示
  }
}

onMounted(() => {
  load()
  loadCounts()
})
</script>

<style scoped>
.mono {
  font-family: Consolas, Monaco, monospace;
  font-size: 12px;
  color: var(--text-soft);
}

.cap-name {
  font-weight: 500;
}

.tab-count {
  margin-left: 4px;
  font-size: 11px;
  color: var(--text-soft);
}

:deep(.el-radio-button__inner) {
  padding: 8px 14px;
}

:deep(.el-radio-button.is-active .tab-count) {
  color: inherit;
  opacity: 0.75;
}
</style>