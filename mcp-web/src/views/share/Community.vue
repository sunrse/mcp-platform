<template>
  <div>
    <div class="page-header">
      <h2 class="page-title">能力广场</h2>
      <p class="page-desc">公开能力按点赞数排序。查看定义后，可在「我的 MCP」里勾选到自己的 Token。</p>
    </div>

    <div class="tabs-row">
      <el-radio-group :model-value="typeKey" @change="switchType">
        <el-radio-button value="skill">Skills</el-radio-button>
        <el-radio-button value="tool">Tools</el-radio-button>
        <el-radio-button value="prompt">Prompts</el-radio-button>
        <el-radio-button value="resource">Resources</el-radio-button>
      </el-radio-group>
      <div style="display: flex; gap: 8px">
        <el-input v-model="keyword" placeholder="搜索名称、编码或描述" clearable style="width: 260px" @keyup.enter="reload" @clear="reload" />
        <el-button @click="reload">搜索</el-button>
      </div>
    </div>

    <div v-loading="loading">
      <el-alert
        v-if="loadError"
        type="warning"
        :closable="false"
        show-icon
        :title="loadError"
        style="margin-bottom: 12px"
      />
      <div v-if="rows.length" class="cap-grid">
        <div v-for="item in rows" :key="`${item.capabilityType}:${item.capabilityCode}`" class="cap-card">
          <div class="cap-card__head">
            <el-tag size="small" :type="(TYPE_TAG[item.capabilityType] as any)">{{ TYPE_LABEL[item.capabilityType] }}</el-tag>
            <span class="cap-card__title">{{ item.name }}</span>
          </div>
          <div class="cap-card__code">{{ item.capabilityCode }}</div>
          <div class="cap-card__desc">{{ item.description || '暂无描述' }}</div>
          <div class="cap-card__foot">
            <span class="muted">{{ item.category || '未分类' }} · 👍 {{ item.likeCount }}</span>
            <div>
              <el-button text size="small" :type="item.likedByMe ? 'danger' : 'default'" @click="toggleLike(item)">
                {{ item.likedByMe ? '已赞' : '点赞' }}
              </el-button>
              <el-button text size="small" type="primary" @click="openDetail(item)">查看</el-button>
            </div>
          </div>
        </div>
      </div>
      <el-empty v-else-if="!loading" :description="`没有公开的 ${TYPE_LABEL[currentType]}`" :image-size="80" />
    </div>

    <TablePager :page="page" :size="size" :total="total" @change="onPageChange" />

    <CapabilityDetail
      v-model:visible="detailVisible"
      :item="detailItem"
      :show-like="true"
      :liked="detailItem?.likedByMe"
      :liked-count="detailItem?.likeCount"
      @like="onDetailLike"
    />
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { communityApi } from '@/api/community'
import type { CapabilityType, CommunityCapabilityRes } from '@/types'
import CapabilityDetail from '@/components/CapabilityDetail.vue'
import TablePager from '@/components/TablePager.vue'
import { TYPE_LABEL, TYPE_ROUTE, TYPE_TAG } from '@/utils'

const route = useRoute()
const router = useRouter()

const typeKey = computed(() => {
  const key = String(route.params.type || 'tool')
  return ['skill', 'tool', 'prompt', 'resource'].includes(key) ? key : 'tool'
})
const currentType = computed<CapabilityType>(() => TYPE_ROUTE[typeKey.value] || 'TOOL')

const keyword = ref(String(route.query.keyword || ''))
const rows = ref<CommunityCapabilityRes[]>([])
const total = ref(0)
const page = ref(1)
const size = ref(12)
const loading = ref(false)

const detailVisible = ref(false)
const detailItem = ref<CommunityCapabilityRes | null>(null)
const loadError = ref('')

async function load() {
  loading.value = true
  loadError.value = ''
  try {
    const res = await communityApi.page(
      {
        capabilityType: currentType.value,
        keyword: keyword.value || undefined,
        page: page.value,
        size: size.value
      },
      true
    )
    rows.value = res.list
    total.value = res.total
  } catch {
    // 403 只提示一次，避免列表/统计并发时刷屏
    rows.value = []
    total.value = 0
    loadError.value = '加载失败：当前账号可能没有 community:read 权限，或服务暂时不可用。'
  } finally {
    loading.value = false
  }
}

function reload() {
  page.value = 1
  load()
}

function switchType(key: string) {
  router.push({ path: `/community/${key}`, query: keyword.value ? { keyword: keyword.value } : {} })
}

function onPageChange(nextPage: number, nextSize: number) {
  page.value = nextPage
  size.value = nextSize
  load()
}

function openDetail(item: CommunityCapabilityRes) {
  detailItem.value = { ...item }
  detailVisible.value = true
}

async function toggleLike(item: CommunityCapabilityRes) {
  try {
    if (item.likedByMe) {
      await communityApi.unlike(item.capabilityType, item.capabilityCode)
      item.likedByMe = false
      item.likeCount = Math.max(0, item.likeCount - 1)
    } else {
      await communityApi.like(item.capabilityType, item.capabilityCode)
      item.likedByMe = true
      item.likeCount += 1
    }
    if (
      detailItem.value &&
      detailItem.value.capabilityCode === item.capabilityCode &&
      detailItem.value.capabilityType === item.capabilityType
    ) {
      detailItem.value = { ...item }
    }
  } catch {
    // 统一提示
  }
}

function onDetailLike() {
  if (detailItem.value) {
    const target = rows.value.find(
      (row) => row.capabilityCode === detailItem.value!.capabilityCode && row.capabilityType === detailItem.value!.capabilityType
    )
    if (target) {
      toggleLike(target)
    }
  }
}

watch(
  () => route.params.type,
  () => {
    keyword.value = String(route.query.keyword || '')
    reload()
  }
)

watch(
  () => route.query.keyword,
  (value) => {
    keyword.value = String(value || '')
    reload()
  }
)

onMounted(load)
</script>
