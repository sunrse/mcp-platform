import { del, get, post, put } from './http'
import type {
  CapabilityRef,
  CapabilityRes,
  PageResult,
  PermissionRes,
  RoleRes,
  RoleSaveReq,
  UserRes,
  UserSaveReq
} from '@/types'

export const userApi = {
  page(params: { keyword?: string; page: number; size: number }) {
    return get<PageResult<UserRes>>('/users', params)
  },
  detail(id: number) {
    return get<UserRes>(`/users/${id}`)
  },
  create(data: UserSaveReq) {
    return post<UserRes>('/users', data)
  },
  update(id: number, data: UserSaveReq) {
    return put<UserRes>(`/users/${id}`, data)
  },
  resetPassword(id: number, newPassword: string) {
    return put<void>(`/users/${id}/password`, { newPassword })
  },
  remove(id: number) {
    return del<void>(`/users/${id}`)
  }
}

export const roleApi = {
  list() {
    return get<RoleRes[]>('/roles')
  },
  detail(id: number) {
    return get<RoleRes>(`/roles/${id}`)
  },
  create(data: RoleSaveReq) {
    return post<RoleRes>('/roles', data)
  },
  update(id: number, data: RoleSaveReq) {
    return put<RoleRes>(`/roles/${id}`, data)
  },
  remove(id: number) {
    return del<void>(`/roles/${id}`)
  },
  capabilities(id: number) {
    return get<CapabilityRef[]>(`/roles/${id}/capabilities`)
  },
  saveCapabilities(id: number, refs: CapabilityRef[]) {
    return put<void>(`/roles/${id}/capabilities`, refs)
  },
  capabilityOptions() {
    return get<CapabilityRes[]>('/roles/capabilities/options')
  }
}

export const permissionApi = {
  list() {
    return get<PermissionRes[]>('/permissions')
  }
}
