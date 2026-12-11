<template>
  <div>
    <section class="card" style="padding: 26px 28px; margin-bottom: 18px">
      <div style="display: flex; align-items: flex-start; justify-content: space-between; gap: 20px; flex-wrap: wrap">
        <div style="max-width: 620px">
          <h2 class="page-title" style="font-size: 24px">MCP 能力社区</h2>
          <p class="page-desc" style="line-height: 1.8">
            公开负责发现，调用仍走权限。这里能看到全平台公开的 Tool、Prompt、Resource 与 Skill，
            点赞、查看定义，再决定要不要在自己的 Token 里勾选。
          </p>
          <div style="display: flex; gap: 10px; margin-top: 16px; flex-wrap: wrap">
            <el-input
              v-model="keyword"
              placeholder="搜索工具名、编码或描述"
              clearable
              style="width: 340px"
              @keyup.enter="search"
            />
            <el-button @click="search">搜索</el-button>
            <el-button type="primary" @click="router.push('/studio')">创作能力</el-button>
          </div>
        </div>
        <div class="pill">公开能力 {{ totalPublic }} 项</div>
      </div>
    </section>

    <div class="stat-grid">
      <el-alert
        v-if="loadError"
        type="warning"
        :closable="false"
        show-icon
        :title="loadError"
        style="grid-column: 1 / -1; margin-bottom: 4px"
      />
      <div v-for="stat in stats" :key="stat.type" class="stat-card" style="cursor: pointer" @click="goType(stat.type)">
        <div class="stat-card__label">{{ TYPE_LABEL[stat.type] }} · 公开</div>
        <div class="stat-card__value">{{ stat.count }}</div>
        <div class="stat-card__hint">点击进入 {{ TYPE_LABEL[stat.type] }} 列表</div>
      </div>
    </div>

    <div class="rank-grid">
      <div v-for="board in boards" :key="board.type" class="card">
        <div class="toolbar" style="margin-bottom: 8px">
          <div class="section-title" style="margin: 0">{{ TYPE_LABEL[board.type] }} 点赞榜</div>
          <div class="toolbar__right">
            <el-button text size="small" @click="goType(board.type)">全部</el-button>
          </div>
        </div>
        <div v-if="board.items.length === 0" class="muted">暂无公开能力</div>
        <div
          v-for="(item, index) in board.items"
          :key="`${item.capabilityType}:${item.capabilityCode}`"
          class="rank-item"
          @click="openDetail(item)"
        >
          <span class="rank-no" :class="{ top: index < 3 }">{{ index + 1 }}</span>
          <div class="rank-main">
            <div class="rank-name">{{ item.name }}</div>
            <div class="muted mono">{{ item.capabilityCode }}</div>
          </div>
          <span class="rank-like">👍 {{ item.likeCount }}</span>
        </div>
      </div>
    </div>

    <CapabilityDetail
      v-model:visible="detailVisible"
      :item="detailItem"
      :show-like="true"
      :liked="detailItem?.likedByMe"
      :liked-count="detailItem?.likeCount"
      @like="toggleLike"
    />
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { communityApi } from '@/api/community'
import type { CapabilityType, CommunityCapabilityRes } from '@/types'
import CapabilityDetail from '@/components/CapabilityDetail.vue'
import { TYPE_LABEL } from '@/utils'

const router = useRouter()
const keyword = ref('')
const TYPES: CapabilityType[] = ['SKILL', 'TOOL', 'PROMPT', 'RESOURCE']

const stats = ref<{ type: CapabilityType; count: number }[]>(
  TYPES.map((type) => ({ type, count: 0 }))
)
const boards = ref<{ type: CapabilityType; items: CommunityCapabilityRes[] }[]>(
  TYPES.map((type) => ({ type, items: [] }))
)
const totalPublic = computed(() => stats.value.reduce((sum, item) => sum + item.count, 0))

const detailVisible = ref(false)
const detailItem = ref<CommunityCapabilityRes | null>(null)
const loadError = ref('')

async function load() {
  loadError.value = ''
  const tasks: Promise<void>[] = []
  TYPES.forEach((type, index) => {
    tasks.push(
      communityApi
        .page({ capabilityType: type, page: 1, size: 1 }, true)
        .then((res) => {
          stats.value[index].count = res.total
        })
        .catch(() => undefined)
    )
    tasks.push(
      communityApi
        .page({ capabilityType: type, page: 1, size: 5 }, true)
        .then((res) => {
          boards.value[index].items = res.list
        })
        .catch(() => undefined)
    )
  })
  const results = await Promise.allSettled(tasks)
  if (results.every((item) => item.status === 'rejected')) {
    loadError.value = '公开能力加载失败：当前账号可能没有 community:read 权限，或服务暂时不可用。'
  }
}

function search() {
  router.push({ path: '/community/tool', query: keyword.value ? { keyword: keyword.value } : {} })
}

function goType(type: CapabilityType) {
  const route: Record<CapabilityType, string> = { TOOL: 'tool', PROMPT: 'prompt', RESOURCE: 'resource', SKILL: 'skill' }
  router.push(`/community/${route[type]}`)
}

function openDetail(item: CommunityCapabilityRes) {
  detailItem.value = { ...item }
  detailVisible.value = true
}

async function toggleLike() {
  const item = detailItem.value
  if (!item) return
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
    load()
  } catch {
    // 统一提示
  }
}

onMounted(load)
</script>

<style scoped>
.rank-grid {
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(280px, 1fr));
  gap: 14px;
}

.rank-item {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 8px 4px;
  border-bottom: 1px dashed var(--border);
  cursor: pointer;
}

.rank-item:last-child {
  border-bottom: none;
}

.rank-item:hover {
  background: #f8fafc;
}

.rank-no {
  width: 22px;
  height: 22px;
  border-radius: 6px;
  background: #f1f5f9;
  color: var(--text-soft);
  font-size: 12px;
  display: inline-flex;
  align-items: center;
  justify-content: center;
}

.rank-no.top {
  background: #fff7ed;
  color: #c2410c;
}

.rank-main {
  flex: 1;
  min-width: 0;
}

.rank-name {
  font-size: 13px;
  font-weight: 500;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.rank-like {
  font-size: 12px;
  color: var(--text-soft);
}

.mono {
  font-family: Consolas, Monaco, monospace;
  font-size: 11.5px;
}
</style>
