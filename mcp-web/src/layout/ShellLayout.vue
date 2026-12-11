<template>
  <div class="shell">
    <aside v-if="shell === 'admin'" class="shell__aside">
      <div class="brand">
        <span class="brand__logo">M</span>
        MCP 控制台
      </div>
      <el-menu :default-active="activeMenu" :default-openeds="defaultOpeneds" router>
        <template v-for="group in visibleAdminGroups" :key="group.title">
          <div class="menu-group">{{ group.title }}</div>
          <template v-for="item in group.items" :key="item.path">
            <el-sub-menu v-if="item.children && item.children.length" :index="subMenuIndex(item)">
              <template #title>
                <el-icon v-if="item.icon"><component :is="item.icon" /></el-icon>
                <span>{{ item.title }}</span>
              </template>
              <el-menu-item v-for="child in item.children" :key="menuIndex(child)" :index="menuIndex(child)">
                {{ child.title }}
              </el-menu-item>
            </el-sub-menu>
            <el-menu-item v-else :index="item.path">
              <el-icon v-if="item.icon"><component :is="item.icon" /></el-icon>
              <span>{{ item.title }}</span>
            </el-menu-item>
          </template>
        </template>
      </el-menu>
      <div class="aside-footer">
        <span class="dot" :class="healthClass" />
        MCP Server {{ healthText }}
      </div>
    </aside>

    <div class="shell__main">
      <header class="topbar">
        <div class="topbar__left">
          <div v-if="shell !== 'admin'" class="brand">
            <span class="brand__logo">M</span>
            {{ shell === 'studio' ? 'MCP 创作空间' : 'MCP 能力平台' }}
          </div>
          <nav v-if="shell !== 'admin'" class="nav">
            <router-link
              v-for="item in shellNav"
              :key="item.path"
              :to="item.path"
              class="nav__item"
              :class="{ active: isNavActive(item.path) }"
            >
              {{ item.title }}
            </router-link>
          </nav>
        </div>

        <div class="topbar__right">
          <el-button v-if="shell !== 'share'" text @click="go('/')">社区</el-button>
          <el-button v-if="shell !== 'studio'" text @click="go('/studio')">创作空间</el-button>
          <el-button v-if="user.hasAdminAccess && shell !== 'admin'" text @click="go('/admin/dashboard')">
            管理后台
          </el-button>
          <span class="health" :class="healthClass">
            <i class="dot" />
            {{ healthText }}
          </span>
          <el-dropdown trigger="click">
            <span class="user-chip">
              <span class="avatar">{{ initial }}</span>
              <span>{{ user.displayName }}</span>
            </span>
            <template #dropdown>
              <el-dropdown-menu>
                <el-dropdown-item disabled>{{ roleText }}</el-dropdown-item>
                <el-dropdown-item divided @click="logout">退出登录</el-dropdown-item>
              </el-dropdown-menu>
            </template>
          </el-dropdown>
        </div>
      </header>

      <main class="page">
        <router-view />
      </main>
    </div>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, onUnmounted } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { useUserStore } from '@/stores/user'
import { useAppStore } from '@/stores/app'
import { shareNav, studioNav, adminNav } from './nav'
import type { NavItem } from '@/types'

const route = useRoute()
const router = useRouter()
const user = useUserStore()
const app = useAppStore()

const shell = computed(() => (route.meta.shell as string) || 'share')
const shellNav = computed(() => (shell.value === 'studio' ? studioNav : shareNav))

const visibleAdminGroups = computed(() =>
  adminNav
    .map((group) => ({
      ...group,
      items: group.items
        .filter((item) => user.hasPerm(item.perm))
        .map((item) => ({ ...item, children: item.children?.filter((child) => user.hasPerm(child.perm)) }))
    }))
    .filter((group) => group.items.length > 0)
)

/** 二级菜单 index：加前缀避免与子项（如「全部能力」）的路径撞车 */
function subMenuIndex(item: NavItem): string {
  return `sub:${item.path}`
}

/** 默认展开带二级菜单的分组 */
const defaultOpeneds = adminNav
  .flatMap((group) => group.items)
  .filter((item) => item.children && item.children.length)
  .map((item) => subMenuIndex(item))

/** 菜单 index：路径 + 查询参数，便于同一页面的不同视图高亮 */
function menuIndex(item: NavItem): string {
  if (!item.query) return item.path
  const search = new URLSearchParams(item.query).toString()
  return search ? `${item.path}?${search}` : item.path
}

const activeMenu = computed(() => {
  const all = adminNav.flatMap((group) => group.items.flatMap((item) => [item, ...(item.children || [])]))
  const hit = all.find((item) => {
    if (item.path !== route.path) return false
    const query = item.query || {}
    const keys = Object.keys(query)
    if (!keys.length) return !route.query.type
    return keys.every((key) => String(route.query[key] || '') === query[key])
  })
  return hit ? menuIndex(hit) : route.path
})

const initial = computed(() => (user.displayName || '?').slice(0, 1).toUpperCase())
const roleText = computed(() => (user.hasAdminAccess ? '管理后台用户' : '普通用户'))

const healthText = computed(() => {
  if (!app.health) return '状态未知'
  return app.health.status === 'UP' ? 'Online' : 'Degraded'
})
const healthClass = computed(() => {
  if (!app.health) return ''
  return app.health.status === 'UP' ? 'online' : 'offline'
})

function isNavActive(path: string): boolean {
  if (path === '/') return route.path === '/'
  if (path === '/studio') return route.path === '/studio'
  if (path === '/community/tool') return route.path.startsWith('/community')
  return route.path === path || route.path.startsWith(`${path}/`)
}

function go(path: string) {
  router.push(path)
}

function logout() {
  user.logout()
  router.replace('/login')
}

let timer: number | undefined
onMounted(() => {
  app.checkHealth()
  timer = window.setInterval(() => app.checkHealth(), 60000)
})
onUnmounted(() => {
  if (timer) window.clearInterval(timer)
})
</script>
