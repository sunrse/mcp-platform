<template>
  <div class="perm-picker">
    <div v-for="group in groups" :key="group.module" class="perm-picker__group">
      <div class="perm-picker__head">
        <span class="section-title" style="margin: 0">{{ group.module }}</span>
        <div>
          <el-button size="small" text @click="toggleAll(group.items, true)">全选</el-button>
          <el-button size="small" text @click="toggleAll(group.items, false)">清空</el-button>
        </div>
      </div>
      <el-checkbox-group :model-value="modelValue" @update:model-value="onModelUpdate">
        <el-checkbox
          v-for="item in group.items"
          :key="item.permCode"
          :value="item.permCode"
          class="perm-picker__item"
        >
          {{ item.description }}
          <span class="perm-picker__code">{{ item.permCode }}</span>
        </el-checkbox>
      </el-checkbox-group>
    </div>
    <el-empty v-if="!groups.length" description="没有权限点" :image-size="60" />
  </div>
</template>

<script setup lang="ts">
import { computed } from 'vue'
import type { PermissionRes } from '@/types'

const props = defineProps<{ modelValue: string[]; permissions: PermissionRes[] }>()
const emit = defineEmits<{ (e: 'update:modelValue', value: string[]): void }>()

const groups = computed(() => {
  const map = new Map<string, PermissionRes[]>()
  props.permissions.forEach((item) => {
    const key = item.module || '其他'
    if (!map.has(key)) map.set(key, [])
    map.get(key)!.push(item)
  })
  return Array.from(map.entries()).map(([module, items]) => ({ module, items }))
})

function onModelUpdate(value: string[]) {
  emit('update:modelValue', value)
}

function toggleAll(items: PermissionRes[], checked: boolean) {
  const codes = items.map((item) => item.permCode)
  if (checked) {
    emit('update:modelValue', Array.from(new Set([...props.modelValue, ...codes])))
  } else {
    emit('update:modelValue', props.modelValue.filter((code) => !codes.includes(code)))
  }
}
</script>

<style scoped>
.perm-picker__group + .perm-picker__group {
  margin-top: 12px;
  padding-top: 10px;
  border-top: 1px dashed var(--border);
}

.perm-picker__head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 4px;
}

.perm-picker__item {
  width: 100%;
  margin-right: 0;
}

.perm-picker__code {
  margin-left: 8px;
  font-family: Consolas, Monaco, monospace;
  font-size: 11px;
  color: var(--text-soft);
}
</style>
