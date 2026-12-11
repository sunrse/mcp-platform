import { del, get, post, put } from './http'
import type {
  CapabilityRes,
  CapabilitySaveReq,
  DataSourceRes,
  DataSourceSaveReq,
  PageResult,
  RequestConfigRes,
  RequestConfigSaveReq,
  RequestConfigTrialRes
} from '@/types'

export const capabilityApi = {
  page(
    params: {
      capabilityType?: string
      keyword?: string
      lifecycle?: string
      page: number
      size: number
    },
    silent = false
  ) {
    return get<PageResult<CapabilityRes>>('/capabilities', params, { silent })
  },
  detail(id: number) {
    return get<CapabilityRes>(`/capabilities/${id}`)
  },
  create(data: CapabilitySaveReq) {
    return post<CapabilityRes>('/capabilities', data)
  },
  update(id: number, data: CapabilitySaveReq) {
    return put<CapabilityRes>(`/capabilities/${id}`, data)
  },
  publish(id: number) {
    return post<void>(`/capabilities/${id}/publish`)
  },
  offline(id: number) {
    return post<void>(`/capabilities/${id}/offline`)
  },
  remove(id: number) {
    return del<void>(`/capabilities/${id}`)
  }
}

export const dataSourceApi = {
  page(params: { keyword?: string; lifecycle?: string; page: number; size: number }) {
    return get<PageResult<DataSourceRes>>('/datasources', params)
  },
  detail(id: number) {
    return get<DataSourceRes>(`/datasources/${id}`)
  },
  create(data: DataSourceSaveReq) {
    return post<DataSourceRes>('/datasources', data)
  },
  update(id: number, data: DataSourceSaveReq) {
    return put<DataSourceRes>(`/datasources/${id}`, data)
  },
  publish(id: number) {
    return post<void>(`/datasources/${id}/publish`)
  },
  offline(id: number) {
    return post<void>(`/datasources/${id}/offline`)
  },
  remove(id: number) {
    return del<void>(`/datasources/${id}`)
  },
  test(data: DataSourceSaveReq) {
    return post<void>('/datasources/test', data)
  },
  testSaved(id: number) {
    return post<void>(`/datasources/${id}/test`)
  }
}

export const requestConfigApi = {
  page(params: { keyword?: string; lifecycle?: string; page: number; size: number }) {
    return get<PageResult<RequestConfigRes>>('/request-configs', params)
  },
  detail(id: number) {
    return get<RequestConfigRes>(`/request-configs/${id}`)
  },
  create(data: RequestConfigSaveReq) {
    return post<RequestConfigRes>('/request-configs', data)
  },
  update(id: number, data: RequestConfigSaveReq) {
    return put<RequestConfigRes>(`/request-configs/${id}`, data)
  },
  publish(id: number) {
    return post<void>(`/request-configs/${id}/publish`)
  },
  offline(id: number) {
    return post<void>(`/request-configs/${id}/offline`)
  },
  remove(id: number) {
    return del<void>(`/request-configs/${id}`)
  },
  trial(id: number, params: Record<string, any>) {
    return post<RequestConfigTrialRes>(`/request-configs/${id}/trial`, params)
  }
}
