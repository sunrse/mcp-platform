import { del, get, post } from './http'
import type { CommunityCapabilityRes, HealthRes, PageResult, CapabilityType } from '@/types'

export const communityApi = {
  page(params: { capabilityType?: string; keyword?: string; page: number; size: number }, silent = false) {
    return get<PageResult<CommunityCapabilityRes>>('/community/capabilities', params, { silent })
  },
  like(type: CapabilityType, code: string) {
    return post<void>(`/community/capabilities/${type}/${code}/like`)
  },
  unlike(type: CapabilityType, code: string) {
    return del<void>(`/community/capabilities/${type}/${code}/like`)
  }
}

export const healthApi = {
  check() {
    return get<HealthRes>('/health', undefined, { silent: true })
  }
}
