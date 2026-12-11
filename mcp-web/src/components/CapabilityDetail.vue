<template>
  <el-dialog
    :model-value="visible"
    :title="item?.name || '能力详情'"
    width="760px"
    @update:model-value="onDialogVisible"
  >
    <div v-if="item">
      <div class="detail-head">
        <el-tag size="small" :type="(TYPE_TAG[item.capabilityType] as any)">{{ TYPE_LABEL[item.capabilityType] }}</el-tag>
        <span class="mono">{{ item.capabilityCode }}</span>
        <el-tag v-if="item.category" size="small" effect="plain">{{ item.category }}</el-tag>
        <span v-if="likedCount !== undefined" class="muted">👍 {{ likedCount }}</span>
      </div>
      <p class="desc">{{ item.description || '暂无描述' }}</p>
      <DefinitionViewer :type="item.capabilityType" :definition="item.definition" />
    </div>
    <template #footer>
      <el-button
        v-if="showLike"
        :type="liked ? 'danger' : 'default'"
        plain
        @click="emit('like')"
      >
        {{ liked ? '取消点赞' : '点赞' }}
      </el-button>
      <el-button @click="emit('update:visible', false)">关闭</el-button>
    </template>
  </el-dialog>
</template>

<script setup lang="ts">
import type { CapabilityType } from '@/types'
import { TYPE_LABEL, TYPE_TAG } from '@/utils'
import DefinitionViewer from './DefinitionViewer.vue'

const props = defineProps<{
  visible: boolean
  item: {
    capabilityType: CapabilityType
    capabilityCode: string
    name: string
    description: string
    category?: string
    definition: string
  } | null
  showLike?: boolean
  liked?: boolean
  likedCount?: number
}>()

const emit = defineEmits<{
  (e: 'update:visible', value: boolean): void
  (e: 'like'): void
}>()

function onDialogVisible(value: boolean) {
  emit('update:visible', value)
}
</script>

<style scoped>
.detail-head {
  display: flex;
  align-items: center;
  gap: 10px;
  margin-bottom: 10px;
  flex-wrap: wrap;
}

.desc {
  margin: 0 0 14px;
  color: #4b5563;
  font-size: 13px;
  line-height: 1.7;
}

.mono {
  font-family: Consolas, Monaco, monospace;
  font-size: 12.5px;
  color: var(--text-soft);
}
</style>
