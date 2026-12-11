import { defineStore } from 'pinia'
import { computed, ref } from 'vue'
import { authApi } from '@/api/auth'
import { TOKEN_KEY, USER_KEY } from '@/api/http'
import type { CurrentUserRes, LoginRes } from '@/types'

export const useUserStore = defineStore('user', () => {
  const token = ref<string>(localStorage.getItem(TOKEN_KEY) || '')
  const profile = ref<CurrentUserRes | null>(null)

  const rawProfile = localStorage.getItem(USER_KEY)
  if (rawProfile) {
    try {
      profile.value = JSON.parse(rawProfile) as CurrentUserRes
    } catch {
      profile.value = null
    }
  }

  const permCodes = computed(() => profile.value?.permCodes || [])
  const displayName = computed(() => profile.value?.displayName || profile.value?.username || '未登录')
  /** 必须是后台治理相关权限之一，只有 community:* 的账号不应进入管理壳 */
  const ADMIN_PERMS = [
    'user:read',
    'role:read',
    'token:read',
    'capability:read',
    'request-config:read',
    'datasource:read',
    'audit:read'
  ]
  const hasAdminAccess = computed(() => ADMIN_PERMS.some((code) => permCodes.value.includes(code)))

  function hasPerm(code?: string): boolean {
    if (!code) return true
    return permCodes.value.includes(code)
  }

  function persist() {
    if (token.value) {
      localStorage.setItem(TOKEN_KEY, token.value)
    } else {
      localStorage.removeItem(TOKEN_KEY)
    }
    if (profile.value) {
      localStorage.setItem(USER_KEY, JSON.stringify(profile.value))
    } else {
      localStorage.removeItem(USER_KEY)
    }
  }

  async function login(username: string, password: string): Promise<LoginRes> {
    const res = await authApi.login(username, password)
    token.value = res.token
    persist()
    await fetchMe()
    return res
  }

  async function fetchMe(): Promise<CurrentUserRes> {
    const res = await authApi.me()
    profile.value = res
    persist()
    return res
  }

  function logout() {
    token.value = ''
    profile.value = null
    persist()
  }

  return { token, profile, permCodes, displayName, hasAdminAccess, hasPerm, login, fetchMe, logout }
})
