import type { NavGroup, NavItem } from '@/types'

export const shareNav: NavItem[] = [
  { title: '社区首页', path: '/', icon: 'HomeFilled' },
  { title: '能力广场', path: '/community/tool', icon: 'Grid' },
  { title: '我的 MCP', path: '/me/mcp', icon: 'Connection' },
  { title: 'Token 管理', path: '/me/tokens', icon: 'Key' }
]

export const studioNav: NavItem[] = [
  { title: '创作首页', path: '/studio', icon: 'HomeFilled' },
  { title: 'Skills 创作', path: '/studio/skill', icon: 'Collection' },
  { title: 'Tools 创作', path: '/studio/tool', icon: 'SetUp' },
  { title: 'Prompts 创作', path: '/studio/prompt', icon: 'ChatDotRound' },
  { title: 'Resources 创作', path: '/studio/resource', icon: 'Document' }
]

export const adminNav: NavGroup[] = [
  {
    title: '概览',
    items: [{ title: '概览', path: '/admin/dashboard', icon: 'DataBoard' }]
  },
  {
    title: '系统治理',
    items: [
      { title: '用户', path: '/admin/users', perm: 'user:read', icon: 'User' },
      { title: '角色与权限', path: '/admin/roles', perm: 'role:read', icon: 'Lock' }
    ]
  },
  {
    title: '访问控制',
    items: [{ title: 'Token', path: '/admin/tokens', perm: 'token:read', icon: 'Key' }]
  },
  {
    title: '能力配置',
    items: [
      {
        title: '能力管理',
        path: '/admin/capabilities',
        perm: 'capability:read',
        icon: 'Grid',
        children: [
          { title: '全部能力', path: '/admin/capabilities', perm: 'capability:read' },
          { title: 'Tools', path: '/admin/capabilities', query: { type: 'TOOL' }, perm: 'capability:read' },
          { title: 'Prompts', path: '/admin/capabilities', query: { type: 'PROMPT' }, perm: 'capability:read' },
          { title: 'Resources', path: '/admin/capabilities', query: { type: 'RESOURCE' }, perm: 'capability:read' },
          { title: 'Skills', path: '/admin/capabilities', query: { type: 'SKILL' }, perm: 'capability:read' }
        ]
      },
      { title: '请求配置', path: '/admin/request-configs', perm: 'request-config:read', icon: 'Link' },
      { title: '数据源', path: '/admin/datasources', perm: 'datasource:read', icon: 'Coin' }
    ]
  },
  {
    title: '运行观测',
    items: [{ title: '审计日志', path: '/admin/audits', perm: 'audit:read', icon: 'Tickets' }]
  }
]
