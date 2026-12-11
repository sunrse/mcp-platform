<template>
  <div class="cap-picker">
    <div v-for="group in groups" :key="group.type" class="cap-picker__group">
      <div class="cap-picker__head">
        <span class="section-title" style="margin: 0">
          {{ TYPE_LABEL[group.type] }}
          <span class="muted">{{ selectedCount(group.type) }}/{{ group.items.length }}</span>
        </span>
        <div>
          <el-button size="small" text @click="selectAll(group.type, group.items, true)">全选</el-button>
          <el-button size="small" text @click="selectAll(group.type, group.items, false)">清空</el-button>
        </div>
      </div>
      <el-checkbox-group
        :model-value="selectedKeysOf(group.type)"
        @update:model-value="onGroupUpdate(group.type)"
      >
        <el-checkbox
          v-for="item in group.items"
          :key="keyOf(item.capabilityType, item.capabilityCode)"
          :value="keyOf(item.capabilityType, item.capabilityCode)"
          class="cap-picker__item"
        >
          <span class="cap-picker__name">{{ item.name }}</span>
          <span class="cap-picker__code">{{ item.capabilityCode }}</span>
        </el-checkbox>
      </el-checkbox-group>
      <div v-if="!group.items.length" class="muted">暂无可用能力</div>
    </div>
    <el-empty v-if="!groups.length" description="没有可勾选的能力" :image-size="60" />
  </div>
</template>

<script setup lang="ts">
import { computed } from 'vue'
import type { CapabilityRef, CapabilityRes, CapabilityType } from '@/types'
import { TYPE_LABEL } from '@/utils'

const props = defineProps<{
  modelValue: CapabilityRef[]
  capabilities: CapabilityRes[]
}>()
const emit = defineEmits<{ (e: 'update:modelValue', value: CapabilityRef[]): void }>()

const TYPES: CapabilityType[] = ['TOOL', 'PROMPT', 'RESOURCE', 'SKILL']

const groups = computed(() =>
  TYPES.map((type) => ({
    type,
    items: props.capabilities.filter((item) => item.capabilityType === type)
  })).filter((group) => group.items.length > 0)
)

function keyOf(type: string, code: string) {
  return `${type}:${code}`
}

function selectedKeysOf(type: string) {
  return props.modelValue
    .filter((ref) => ref.capabilityType === type)
    .map((ref) => keyOf(ref.capabilityType, ref.capabilityCode))
}

function selectedCount(type: string) {
  return selectedKeysOf(type).length
}

function onGroupChange(type: string, keys: string[]) {
  const others = props.modelValue.filter((ref) => ref.capabilityType !== type)
  const next: CapabilityRef[] = keys.map((key) => {
    const [capabilityType, ...rest] = key.split(':')
    return { capabilityType: capabilityType as CapabilityType, capabilityCode: rest.join(':') }
  })
  emit('update:modelValue', [...others, ...next])
}

function onGroupUpdate(type: string) {
  return (value: string[]) => onGroupChange(type, value)
}

function selectAll(type: string, items: CapabilityRes[], checked: boolean) {
  const others = props.modelValue.filter((ref) => ref.capabilityType !== type)
  if (!checked) {
    emit('update:modelValue', others)
    return
  }
  emit('update:modelValue', [
    ...others,
    ...items.map((item) => ({ capabilityType: item.capabilityType, capabilityCode: item.capabilityCode }))
  ])
}
</script>

<style scoped>
.cap-picker__group + .cap-picker__group {
  margin-top: 14px;
  padding-top: 12px;
  border-top: 1px dashed var(--border);
}

.cap-picker__head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 6px;
}

.cap-picker__item {
  display: flex;
  align-items: center;
  width: 100%;
  margin-right: 0;
  padding: 4px 0;
}

.cap-picker__name {
  margin-left: 6px;
}

.cap-picker__code {
  margin-left: 8px;
  font-family: Consolas, Monaco, monospace;
  font-size: 12px;
  color: var(--text-soft);
}
</style>
