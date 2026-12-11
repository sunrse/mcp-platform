import { defineStore } from 'pinia'
import { ref } from 'vue'
import { healthApi } from '@/api/community'
import type { HealthRes } from '@/types'

export const useAppStore = defineStore('app', () => {
  const health = ref<HealthRes | null>(null)
  const healthLoading = ref(false)

  async function checkHealth() {
    healthLoading.value = true
    try {
      health.value = await healthApi.check()
    } catch {
      health.value = null
    } finally {
      healthLoading.value = false
    }
  }

  return { health, healthLoading, checkHealth }
})
