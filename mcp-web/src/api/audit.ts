import { get } from './http'
import type { AuditLogRes, AuditQuery, PageResult } from '@/types'

export const auditApi = {
  page(query: AuditQuery) {
    return get<PageResult<AuditLogRes>>('/audits', query)
  }
}
