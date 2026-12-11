<template>
  <div class="pager">
    <span class="muted">共 {{ total }} 条</span>
    <el-pagination
      background
      layout="prev, pager, next, sizes"
      :total="total"
      :current-page="page"
      :page-size="size"
      :page-sizes="[10, 20, 50, 100]"
      @current-change="onCurrentChange"
      @size-change="onSizeChange"
    />
  </div>
</template>

<script setup lang="ts">
const props = defineProps<{ total: number; page: number; size: number }>()
const emit = defineEmits<{ (e: 'change', page: number, size: number): void }>()

function onCurrentChange(value: number) {
  emit('change', value, props.size)
}

function onSizeChange(value: number) {
  emit('change', 1, value)
}
</script>

<style scoped>
.pager {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-top: 16px;
}
</style>
