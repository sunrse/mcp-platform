<template>
  <div>
    <div class="page-header" style="display: flex; align-items: flex-start; justify-content: space-between; gap: 12px">
      <div>
        <h2 class="page-title">{{ TYPE_LABEL[currentType] }} 创作</h2>
        <p class="page-desc">草稿与已下线可以编辑；发布后对外可见，公开才会进入社区。</p>
      </div>
      <el-button type="primary" @click="router.push(`/studio/${typeKey}/new`)">新建 {{ TYPE_LABEL[currentType] }}</el-button>
    </div>

    <div class="card">
      <div class="toolbar">
        <el-input v-model="keyword" placeholder="搜索编码或名称" clearable style="width: 240px" @keyup.enter="reload" @clear="reload" />
        <el-select v-model="lifecycle" placeholder="全部状态" clearable style="width: 130px" @change="reload">
          <el-option label="草稿" value="DRAFT" />
          <el-option label="已发布" value="PUBLISHED" />
          <el-option label="已下线" value="OFFLINE" />
        </el-select>
        <el-button @click="reload">查询</el-button>
        <div class="toolbar__right">
          <el-button @click="load">刷新</el-button>
        </div>
      </div>

      <div v-if="rows.length" class="cap-grid">
        <div v-for="row in rows" :key="row.id" class="cap-card">
          <div class="cap-card__head">
            <StatusTag :lifecycle="row.lifecycle" :visibility="row.visibility" />
            <span class="muted">{{ row.category || '未分类' }}</span>
          </div>
          <div class="cap-card__title">{{ row.name }}</div>
          <div class="cap-card__code">{{ row.capabilityCode }}</div>
          <div class="cap-card__desc">{{ row.description || '暂无描述' }}</div>
          <div class="muted" style="font-size: 12px">更新于 {{ fmtTime(row.updateTime) }}</div>
          <div class="cap-card__foot">
            <div>
              <el-button v-if="row.lifecycle !== 'PUBLISHED'" text size="small" type="primary" @click="router.push(`/studio/${typeKey}/${row.id}`)">编辑</el-button>
              <el-button v-if="row.lifecycle !== 'PUBLISHED'" text size="small" @click="publish(row)">发布</el-button>
              <el-button v-else text size="small" @click="offline(row)">下线</el-button>
              <el-button
                v-if="row.lifecycle !== 'PUBLISHED'"
                text
                size="small"
                @click="toggleVisibility(row)"
              >
                {{ row.visibility === 'PUBLIC' ? '设为不公开' : '设为公开' }}
              </el-button>
            </div>
            <el-button v-if="row.lifecycle !== 'PUBLISHED'" text size="small" type="danger" @click="remove(row)">删除</el-button>
          </div>
        </div>
      </div>
      <el-empty v-else-if="!loading" :description="`还没有创建 ${TYPE_LABEL[currentType]}`" :image-size="80">
        <el-button type="primary" @click="router.push(`/studio/${typeKey}/new`)">新建 {{ TYPE_LABEL[currentType] }}</el-button>
      </el-empty>

      <TablePager :page="page" :size="size" :total="total" @change="onPageChange" />
    </div>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { studioApi } from '@/api/access'
import type { CapabilityRes, CapabilitySaveReq, CapabilityType } from '@/types'
import StatusTag from '@/components/StatusTag.vue'
import TablePager from '@/components/TablePager.vue'
import { fmtTime, TYPE_LABEL, TYPE_ROUTE } from '@/utils'

const route = useRoute()
const router = useRouter()

const typeKey = computed(() => {
  const key = String(route.params.type || 'tool')
  return ['skill', 'tool', 'prompt', 'resource'].includes(key) ? key : 'tool'
})
const currentType = computed<CapabilityType>(() => TYPE_ROUTE[typeKey.value] || 'TOOL')

const rows = ref<CapabilityRes[]>([])
const total = ref(0)
const page = ref(1)
const size = ref(10)
const keyword = ref('')
const lifecycle = ref('')
const loading = ref(false)

function payloadOf(row: CapabilityRes): CapabilitySaveReq {
  return {
    capabilityType: row.capabilityType,
    capabilityCode: row.capabilityCode,
    name: row.name,
    description: row.description,
    category: row.category,
    definition: row.definition,
    visibility: row.visibility,
    rateLimitPerMinute: row.rateLimitPerMinute
  }
}

async function load() {
  loading.value = true
  try {
    const res = await studioApi.page({
      capabilityType: currentType.value,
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

async function publish(row: CapabilityRes) {
  try {
    await studioApi.publish(row.id)
    ElMessage.success('已发布')
    load()
  } catch {
    // 统一提示
  }
}

async function offline(row: CapabilityRes) {
  try {
    await studioApi.offline(row.id)
    ElMessage.success('已下线')
    load()
  } catch {
    // 统一提示
  }
}

async function toggleVisibility(row: CapabilityRes) {
  const next = row.visibility === 'PUBLIC' ? 'PRIVATE' : 'PUBLIC'
  try {
    await studioApi.update(row.id, { ...payloadOf(row), visibility: next })
    ElMessage.success(next === 'PUBLIC' ? '已设为公开' : '已设为不公开')
    load()
  } catch {
    // 统一提示
  }
}

async function remove(row: CapabilityRes) {
  try {
    await ElMessageBox.confirm(`确定删除「${row.name}」？`, '删除能力', {
      type: 'warning',
      confirmButtonText: '删除'
    })
  } catch {
    return
  }
  try {
    await studioApi.remove(row.id)
    ElMessage.success('已删除')
    load()
  } catch {
    // 统一提示
  }
}

watch(
  () => route.params.type,
  () => {
    page.value = 1
    keyword.value = ''
    lifecycle.value = ''
    load()
  }
)

onMounted(load)
</script>
