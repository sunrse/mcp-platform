<template>
  <div class="file-uploader">
    <el-upload
      :show-file-list="false"
      :auto-upload="false"
      :accept="accept"
      :on-change="onFileChange"
    >
      <el-button size="small" :loading="uploading">选择文件</el-button>
    </el-upload>
    <span v-if="fileName" class="file-uploader__name">{{ fileName }}</span>
    <span v-else class="muted">未上传</span>
    <span class="muted">≤ {{ maxSizeMb }}MB{{ accept ? `，仅 ${accept}` : '' }}</span>
  </div>
</template>

<script setup lang="ts">
import { ref } from 'vue'
import { ElMessage } from 'element-plus'
import { meApi } from '@/api/access'
import type { UploadRes } from '@/types'

const props = defineProps<{
  fileName?: string
  accept?: string
  maxSizeMb?: number
}>()
const emit = defineEmits<{ (e: 'uploaded', value: UploadRes): void }>()

const uploading = ref(false)
const maxSize = props.maxSizeMb || 5

async function onFileChange(file: any) {
  const raw: File = file.raw
  if (!raw) return
  if (raw.size > maxSize * 1024 * 1024) {
    ElMessage.warning(`文件不能超过 ${maxSize}MB`)
    return
  }
  uploading.value = true
  try {
    const res = await meApi.upload(raw)
    emit('uploaded', res)
    ElMessage.success('上传成功')
  } catch {
    // 错误提示由拦截器统一处理
  } finally {
    uploading.value = false
  }
}
</script>

<style scoped>
.file-uploader {
  display: flex;
  align-items: center;
  gap: 10px;
  flex-wrap: wrap;
}

.file-uploader__name {
  font-size: 12px;
  color: var(--text-soft);
  font-family: Consolas, Monaco, monospace;
}
</style>
