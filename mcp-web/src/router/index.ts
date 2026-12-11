import { createRouter, createWebHistory, type RouteRecordRaw } from 'vue-router'
import { ElMessage } from 'element-plus'
import { useUserStore } from '@/stores/user'

const routes: RouteRecordRaw[] = [
  {
    path: '/login',
    name: 'login',
    component: () => import('@/views/login/index.vue'),
    meta: { title: '登录' }
  },
  {
    path: '/',
    component: () => import('@/layout/ShellLayout.vue'),
    meta: { shell: 'share' },
    children: [
      {
        path: '',
        name: 'share-home',
        component: () => import('@/views/share/Home.vue'),
        meta: { title: '社区首页', shell: 'share' }
      },
      {
        path: 'community/:type',
        name: 'community',
        component: () => import('@/views/share/Community.vue'),
        meta: { title: '能力广场', shell: 'share' }
      },
      {
        path: 'me/mcp',
        name: 'me-mcp',
        component: () => import('@/views/share/MeMcp.vue'),
        meta: { title: '我的 MCP', shell: 'share' }
      },
      {
        path: 'me/tokens',
        name: 'me-tokens',
        component: () => import('@/views/share/MeTokens.vue'),
        meta: { title: 'Token 管理', shell: 'share' }
      }
    ]
  },
  {
    path: '/studio',
    component: () => import('@/layout/ShellLayout.vue'),
    meta: { shell: 'studio' },
    children: [
      {
        path: '',
        name: 'studio-home',
        component: () => import('@/views/studio/Home.vue'),
        meta: { title: '创作空间', shell: 'studio' }
      },
      {
        path: ':type',
        name: 'studio-list',
        component: () => import('@/views/studio/List.vue'),
        meta: { title: '我的创作', shell: 'studio' }
      },
      {
        path: ':type/new',
        name: 'studio-create',
        component: () => import('@/views/studio/Editor.vue'),
        meta: { title: '新建能力', shell: 'studio' }
      },
      {
        path: ':type/:id',
        name: 'studio-edit',
        component: () => import('@/views/studio/Editor.vue'),
        meta: { title: '编辑能力', shell: 'studio' }
      }
    ]
  },
  {
    path: '/admin',
    component: () => import('@/layout/ShellLayout.vue'),
    meta: { shell: 'admin' },
    redirect: '/admin/dashboard',
    children: [
      {
        path: 'dashboard',
        name: 'admin-dashboard',
        component: () => import('@/views/admin/Dashboard.vue'),
        meta: { title: '概览', shell: 'admin' }
      },
      {
        path: 'users',
        name: 'admin-users',
        component: () => import('@/views/admin/Users.vue'),
        meta: { title: '用户管理', shell: 'admin', perm: 'user:read' }
      },
      {
        path: 'roles',
        name: 'admin-roles',
        component: () => import('@/views/admin/Roles.vue'),
        meta: { title: '角色与权限', shell: 'admin', perm: 'role:read' }
      },
      {
        path: 'capabilities',
        name: 'admin-capabilities',
        component: () => import('@/views/admin/Capabilities.vue'),
        meta: { title: '能力管理', shell: 'admin', perm: 'capability:read' }
      },
      {
        path: 'datasources',
        name: 'admin-datasources',
        component: () => import('@/views/admin/DataSources.vue'),
        meta: { title: '数据源管理', shell: 'admin', perm: 'datasource:read' }
      },
      {
        path: 'request-configs',
        name: 'admin-request-configs',
        component: () => import('@/views/admin/RequestConfigs.vue'),
        meta: { title: '请求配置', shell: 'admin', perm: 'request-config:read' }
      },
      {
        path: 'tokens',
        name: 'admin-tokens',
        component: () => import('@/views/admin/Tokens.vue'),
        meta: { title: 'Token 管理', shell: 'admin', perm: 'token:read' }
      },
      {
        path: 'audits',
        name: 'admin-audits',
        component: () => import('@/views/admin/Audits.vue'),
        meta: { title: '审计日志', shell: 'admin', perm: 'audit:read' }
      }
    ]
  },
  { path: '/:pathMatch(.*)*', redirect: '/' }
]

const router = createRouter({
  history: createWebHistory(),
  routes
})

// 每次应用启动至少拉一次最新 profile，避免 localStorage 里的旧角色/权限一直生效
let profileChecked = false

router.beforeEach(async (to) => {
  const user = useUserStore()

  if (to.path === '/login') {
    return user.token ? '/' : true
  }
  if (!user.token) {
    return { path: '/login', query: { redirect: to.fullPath } }
  }
  if (!profileChecked || !user.profile) {
    try {
      await user.fetchMe()
      profileChecked = true
    } catch {
      profileChecked = false
      user.logout()
      return { path: '/login', query: { redirect: to.fullPath } }
    }
  }
  const perm = to.meta.perm as string | undefined
  if (perm && !user.hasPerm(perm)) {
    ElMessage.warning('当前账号没有该页面权限')
    return '/'
  }
  if (to.meta.shell === 'admin' && !user.hasAdminAccess) {
    ElMessage.warning('当前账号没有管理后台权限')
    return '/'
  }
  return true
})

export default router
