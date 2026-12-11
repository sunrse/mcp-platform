import dayjs from 'dayjs'
import type { CapabilityType, Lifecycle, Visibility } from '@/types'

export function fmtTime(value?: number | null): string {
  if (!value) return '-'
  return dayjs(value).format('YYYY-MM-DD HH:mm:ss')
}

export function fmtDay(value?: number | null): string {
  if (!value) return '-'
  return dayjs(value).format('YYYY-MM-DD')
}

export function mask(text?: string | null, keep = 40): string {
  if (!text) return '-'
  return text.length > keep ? `${text.slice(0, keep)}…` : text
}

export function prettyJson(raw?: string | null): string {
  if (!raw) return ''
  try {
    return JSON.stringify(JSON.parse(raw), null, 2)
  } catch {
    return raw
  }
}

export function parseJson<T = any>(raw?: string | null): T | null {
  if (!raw) return null
  try {
    return JSON.parse(raw) as T
  } catch {
    return null
  }
}

/** 能力定义 JSON 统一按两空格缩进展示，便于在文本域里编辑 */
export function prettyDefinition(raw?: string | null): string {
  if (!raw || !raw.trim()) return ''
  try {
    return JSON.stringify(JSON.parse(raw), null, 2)
  } catch {
    return raw
  }
}

export const TYPE_LABEL: Record<CapabilityType, string> = {
  TOOL: 'Tool',
  PROMPT: 'Prompt',
  RESOURCE: 'Resource',
  SKILL: 'Skill'
}

export const TYPE_TAG: Record<CapabilityType, string> = {
  TOOL: 'primary',
  PROMPT: 'success',
  RESOURCE: 'warning',
  SKILL: 'info'
}

export const TYPE_ROUTE: Record<string, CapabilityType> = {
  tool: 'TOOL',
  prompt: 'PROMPT',
  resource: 'RESOURCE',
  skill: 'SKILL'
}

export const LIFECYCLE_LABEL: Record<Lifecycle, string> = {
  DRAFT: '草稿',
  PUBLISHED: '已发布',
  OFFLINE: '已下线'
}

export const LIFECYCLE_TAG: Record<Lifecycle, string> = {
  DRAFT: 'info',
  PUBLISHED: 'success',
  OFFLINE: 'warning'
}

export const VISIBILITY_LABEL: Record<Visibility, string> = {
  PRIVATE: '私有',
  PUBLIC: '公开'
}

export function lifecycleText(lifecycle?: string | null, visibility?: string | null): string {
  if (lifecycle === 'PUBLISHED' && visibility === 'PUBLIC') return '已发布·公开'
  if (lifecycle === 'PUBLISHED') return '已发布·私有'
  return LIFECYCLE_LABEL[(lifecycle || 'DRAFT') as Lifecycle] || String(lifecycle || '-')
}

export function timeText(ms?: number | null): string {
  if (!ms) return '永不过期'
  return fmtTime(ms)
}

/** 判断文本是否为合法 JSON；空文本视为通过（字段可选时用） */
export function isJsonText(text?: string | null): boolean {
  if (!text || !text.trim()) return true
  try {
    JSON.parse(text)
    return true
  } catch {
    return false
  }
}

/** 各类型能力的默认定义，新建与后端缺省保持同一份 */
export function defaultCapabilityDefinition(type: CapabilityType): string {
  if (type === 'TOOL') {
    return JSON.stringify({
      inputSchema: { type: 'object', properties: {}, required: [] },
      dsl: { dslVersion: 1, steps: [], output: '' }
    })
  }
  if (type === 'PROMPT') {
    return JSON.stringify({ template: '', argumentsSchema: { type: 'object', properties: {}, required: [] } })
  }
  if (type === 'RESOURCE') {
    return JSON.stringify({ mimeType: 'text/markdown', contentText: '' })
  }
  return JSON.stringify({ objectKey: '' })
}

/**
 * 按后端 CapabilityServiceImpl.validateDefinition 与 CapabilityDslEngine 的规则做前端预校验。
 * 返回第一条错误文案；null 表示通过。后端仍会再校验，这里只负责减少无效请求。
 */
export function validateCapabilityDefinition(type: CapabilityType, definition?: string | null): string | null {
  if (!definition || !definition.trim()) return '能力定义不能为空'
  let def: any
  try {
    def = JSON.parse(definition)
  } catch {
    return '能力定义不是合法 JSON'
  }
  if (!def || typeof def !== 'object' || Array.isArray(def)) return '能力定义必须是 JSON 对象'

  if (type === 'TOOL') {
    if (!def.inputSchema || typeof def.inputSchema !== 'object') return 'Tool 必须包含对象类型的入参 Schema'
    if (def.builtin !== undefined) return '内置工具由服务端注册，用户能力不能配置 builtin'
    if (!def.dsl) return 'Tool 必须包含 DSL'
    if (def.dsl) {
      const dsl = def.dsl
      if (!dsl || typeof dsl !== 'object' || Array.isArray(dsl)) return 'dsl 必须是 JSON 对象'
      if (Number(dsl.dslVersion) !== 1) return 'dslVersion 必须为 1'
      if (!Array.isArray(dsl.steps) || dsl.steps.length === 0) return 'DSL 至少需要一个步骤'
      const ids: string[] = []
      for (let index = 0; index < dsl.steps.length; index += 1) {
        const step = dsl.steps[index] || {}
        const id = String(step.id || '').trim()
        if (!id) return `第 ${index + 1} 个步骤缺少 id`
        if (id === 'input') return '步骤 id 不能使用保留名 input'
        if (ids.includes(id)) return `步骤 id 重复：${id}`
        if (!['http', 'sql', 'template', 'pick'].includes(step.type)) return `步骤 ${id} 的类型不合法`
        if (step.type === 'http' && !String(step.requestId || '').trim()) return `步骤 ${id} 缺少请求配置`
        if (step.type === 'sql') {
          if (!String(step.datasourceKey || '').trim()) return `步骤 ${id} 缺少数据源`
          if (!String(step.sql || '').trim()) return `步骤 ${id} 缺少 SQL`
        }
        if (step.type === 'template' && !String(step.text || '').trim()) return `步骤 ${id} 缺少模板文本`
        if (step.type === 'pick' && (!String(step.from || '').trim() || !String(step.path || '').trim())) {
          return `步骤 ${id} 缺少来源或路径`
        }
        if (step.maxRows != null && (Number(step.maxRows) < 1 || Number(step.maxRows) > 1000)) {
          return `步骤 ${id} 的 maxRows 必须在 1~1000`
        }
        if (step.timeoutMs != null && Number(step.timeoutMs) <= 0) return `步骤 ${id} 的 timeoutMs 必须大于 0`
        ids.push(id)
      }
      if (!String(dsl.output || '').trim()) return '请指定最终输出步骤'
      if (!ids.includes(String(dsl.output).trim())) return 'output 必须指向某个步骤 id'
    }
  }

  if (type === 'PROMPT' && !String(def.template || '').trim()) return 'Prompt 必须填写模板内容'
  if (type === 'RESOURCE') {
    if (!String(def.mimeType || '').trim()) return 'Resource 必须填写 MIME 类型'
    if (!def.contentText && !def.objectKey) return 'Resource 需要内联文本或上传文件'
  }
  if (type === 'SKILL' && !String(def.objectKey || '').trim()) return 'Skill 需要上传文件'
  return null
}
