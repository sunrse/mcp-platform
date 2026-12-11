<template>
  <el-tag :type="tagType" size="small" effect="light" round>{{ text }}</el-tag>
</template>

<script setup lang="ts">
import { computed } from 'vue'
import { LIFECYCLE_LABEL, LIFECYCLE_TAG } from '@/utils'

const props = defineProps<{
  lifecycle?: string | null
  visibility?: string | null
  status?: string | null
  phase?: string | null
}>()

const text = computed(() => {
  if (props.status) {
    if (props.status === 'SUCCESS') return '成功'
    if (props.status === 'FAILED') return '失败'
    if (props.status === 'DENIED') return '拒绝'
    return props.status
  }
  if (props.phase) return props.phase === 'ADMIN' ? '后台' : 'MCP'
  if (props.lifecycle) {
    const base = LIFECYCLE_LABEL[props.lifecycle as keyof typeof LIFECYCLE_LABEL] || props.lifecycle
    if (props.lifecycle === 'PUBLISHED') {
      return props.visibility === 'PUBLIC' ? '已发布·公开' : '已发布·私有'
    }
    return base
  }
  return '-'
})

const tagType = computed(() => {
  if (props.status) {
    if (props.status === 'SUCCESS') return 'success'
    if (props.status === 'FAILED') return 'danger'
    return 'warning'
  }
  if (props.phase) return props.phase === 'ADMIN' ? 'primary' : 'info'
  if (props.lifecycle) {
    return (LIFECYCLE_TAG[props.lifecycle as keyof typeof LIFECYCLE_TAG] || 'info') as any
  }
  return 'info'
})
</script>
