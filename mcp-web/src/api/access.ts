import { del, get, post, put, upload } from './http'
import type {
  CapabilityRes,
  CapabilitySaveReq,
  MeTokenCreateReq,
  PageResult,
  TokenCreateReq,
  TokenCreateRes,
  TokenRes,
  UploadRes
} from '@/types'

export const tokenApi = {
  list(userId?: number) {
    return get<TokenRes[]>('/tokens', userId ? { userId } : undefined)
  },
  candidates(userId: number) {
    return get<CapabilityRes[]>('/tokens/candidates', { userId })
  },
  create(data: TokenCreateReq) {
    return post<TokenCreateRes>('/tokens', data)
  },
  setActive(id: number, isActive: number) {
    return put<void>(`/tokens/${id}/active`, null, { params: { isActive } })
  },
  remove(id: number) {
    return del<void>(`/tokens/${id}`)
  }
}

export const meApi = {
  capabilities() {
    return get<CapabilityRes[]>('/me/capabilities')
  },
  tokens() {
    return get<TokenRes[]>('/me/tokens')
  },
  createToken(data: MeTokenCreateReq) {
    return post<TokenCreateRes>('/me/tokens', data)
  },
  setTokenActive(id: number, isActive: number) {
    return put<void>(`/me/tokens/${id}/active`, null, { params: { isActive } })
  },
  removeToken(id: number) {
    return del<void>(`/me/tokens/${id}`)
  },
  upload(file: File) {
    return upload<UploadRes>('/me/studio/files', file)
  },
  readText(objectKey: string) {
    return get<string>('/me/studio/files/text', { objectKey })
  }
}

export const studioApi = {
  page(params: {
    capabilityType?: string
    keyword?: string
    lifecycle?: string
    page: number
    size: number
  }) {
    return get<PageResult<CapabilityRes>>('/me/studio/capabilities', params)
  },
  detail(id: number) {
    return get<CapabilityRes>(`/me/studio/capabilities/${id}`)
  },
  create(data: CapabilitySaveReq) {
    return post<CapabilityRes>('/me/studio/capabilities', data)
  },
  update(id: number, data: CapabilitySaveReq) {
    return put<CapabilityRes>(`/me/studio/capabilities/${id}`, data)
  },
  publish(id: number) {
    return post<void>(`/me/studio/capabilities/${id}/publish`)
  },
  offline(id: number) {
    return post<void>(`/me/studio/capabilities/${id}/offline`)
  },
  remove(id: number) {
    return del<void>(`/me/studio/capabilities/${id}`)
  }
}
