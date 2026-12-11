/** 统一响应信封 */
export interface ApiResponse<T> {
  code: number
  message: string
  data: T
}

/** 分页结果 */
export interface PageResult<T> {
  total: number
  list: T[]
}

export type CapabilityType = 'TOOL' | 'PROMPT' | 'RESOURCE' | 'SKILL'
export type Lifecycle = 'DRAFT' | 'PUBLISHED' | 'OFFLINE'
export type Visibility = 'PRIVATE' | 'PUBLIC'
export type CapabilitySource = 'BUILTIN' | 'USER'

export interface LoginRes {
  token: string
  userId: number
  username: string
  displayName: string
}

export interface CurrentUserRes {
  userId: number
  username: string
  displayName: string
  permCodes: string[]
}

export interface UserRes {
  id: number
  username: string
  displayName: string
  isEnabled: number
  roleCodes: string[]
  createTime: number
}

export interface UserSaveReq {
  username?: string
  password?: string
  displayName: string
  isEnabled: number
  roleCodes: string[]
}

export interface RoleRes {
  id: number
  roleCode: string
  roleName: string
  description: string
  isBuiltin: number
  isEnabled: number
  permCodes: string[]
  createTime: number
}

export interface RoleSaveReq {
  roleCode?: string
  roleName: string
  description?: string
  isEnabled: number
  permCodes: string[]
}

export interface PermissionRes {
  permCode: string
  module: string
  description: string
}

export interface CapabilityRef {
  capabilityType: CapabilityType
  capabilityCode: string
}

export interface CapabilityRes {
  id: number
  capabilityType: CapabilityType
  capabilityCode: string
  name: string
  description: string
  category: string
  source: CapabilitySource
  definition: string
  lifecycle: Lifecycle
  visibility: Visibility
  ownerId: number
  rateLimitPerMinute: number | null
  createTime: number
  updateTime: number
}

export interface CapabilitySaveReq {
  capabilityType: CapabilityType
  capabilityCode: string
  name: string
  description?: string
  category?: string
  definition?: string
  visibility?: Visibility
  rateLimitPerMinute?: number | null
}

/** DSL 步骤 */
export type DslStepType = 'http' | 'sql' | 'template' | 'pick'

export interface DslStep {
  id: string
  type: DslStepType
  /** http 步骤：引用的已发布请求配置 */
  requestId?: string
  /** http/sql 步骤：传给请求或 SQL 的参数，值支持 ${} 引用 */
  params?: Record<string, any>
  /** sql 步骤：已发布数据源 key */
  datasourceKey?: string
  /** sql 步骤：只读 SQL，参数用 #{} 占位 */
  sql?: string
  /** sql 步骤：最大返回行数 */
  maxRows?: number
  /** http/sql 步骤：单步超时（毫秒） */
  timeoutMs?: number
  /** template 步骤：模板文本 */
  text?: string
  /** pick 步骤：来源步骤 id */
  from?: string
  /** pick 步骤：取值路径 a.b[0].c */
  path?: string
}

export interface DslDefinition {
  dslVersion: 1
  steps: DslStep[]
  output: string
}

/** 能力定义（按类型取其中部分字段） */
export interface CapabilityDefinition {
  inputSchema?: any
  dsl?: DslDefinition
  builtin?: string
  template?: string
  argumentsSchema?: {
    type?: string
    properties?: Record<string, { type?: string; description?: string }>
    required?: string[]
  }
  mimeType?: string
  contentText?: string
  objectKey?: string
}

export interface DataSourceRes {
  id: number
  datasourceKey: string
  name: string
  dbType: string
  jdbcUrl: string
  username: string
  extraJdbcProps: string
  description: string
  lifecycle: Lifecycle
  lastOperatorId: number
  createTime: number
  updateTime: number
}

export interface DataSourceSaveReq {
  datasourceKey: string
  name: string
  dbType?: string
  jdbcUrl: string
  username: string
  password?: string
  extraJdbcProps?: string
  description?: string
}

export interface RequestConfigRes {
  id: number
  requestId: string
  name: string
  method: string
  url: string
  headers: string
  bodyTemplate: string
  paramsDefault: string
  connectTimeoutMs: number | null
  readTimeoutMs: number | null
  description: string
  category: string
  lifecycle: Lifecycle
  creatorId: number
  createTime: number
  updateTime: number
}

export interface RequestConfigSaveReq {
  requestId: string
  name: string
  method: string
  url: string
  headers?: string
  bodyTemplate?: string
  paramsDefault?: string
  connectTimeoutMs?: number | null
  readTimeoutMs?: number | null
  description?: string
  category?: string
}

export interface RequestConfigTrialRes {
  status: number
  durationMs: number
  body: string
}

export interface TokenRes {
  id: number
  userId: number
  tokenName: string
  tokenPrefix: string
  expireTime: number | null
  isActive: number
  createTime: number
  capabilities: CapabilityRef[]
}

export interface TokenCreateRes {
  tokenPlainText: string
  token: TokenRes
  cursorConfig?: string | null
}

export interface TokenCreateReq {
  userId: number
  tokenName: string
  expireTime?: number | null
  capabilities: CapabilityRef[]
}

export interface MeTokenCreateReq {
  tokenName: string
  expireTime?: number | null
  capabilities: CapabilityRef[]
}

export interface CommunityCapabilityRes {
  capabilityType: CapabilityType
  capabilityCode: string
  name: string
  description: string
  category: string
  definition: string
  likeCount: number
  likedByMe: boolean
}

export interface AuditLogRes {
  id: number
  traceId: string
  phase: 'ADMIN' | 'MCP'
  userId: number | null
  userName: string
  tokenId: number | null
  tokenPrefix: string
  capabilityType: string
  capabilityCode: string
  capabilityName: string
  action: string
  requestParams: string
  status: 'SUCCESS' | 'FAILED' | 'DENIED'
  durationMs: number | null
  errorCode: string
  errorMessage: string
  clientIp: string
  createTime: number
}

export interface AuditQuery {
  phase?: string
  userId?: number | null
  capabilityType?: string
  capabilityCode?: string
  status?: string
  startTime?: string
  endTime?: string
  page?: number
  size?: number
}

export interface HealthRes {
  application: string
  mysql: string
  redis: string
  s3: string
  status: string
}

export interface UploadRes {
  objectKey: string
  fileName: string
  size: number
}

export interface NavItem {
  title: string
  path: string
  perm?: string
  icon?: string
  /** 附带的查询参数，用于同一页面内的不同视图 */
  query?: Record<string, string>
  /** 二级菜单 */
  children?: NavItem[]
}

export interface NavGroup {
  title: string
  items: NavItem[]
}
