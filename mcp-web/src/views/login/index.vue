<template>
  <div class="login-wrap">
    <div class="login-card">
      <section class="login-hero">
        <div class="brand" style="padding: 0">
          <span class="brand__logo">M</span>
          MCP · Enterprise Control Plane
        </div>
        <h1>让企业 AI 能力<br />可管理、可授权、可审计</h1>
        <p>
          统一的 MCP 能力目录，把 Tool、Prompt、Resource、Skill 收在一处；
          角色定资格上限，Token 定实际暴露，调用全链路留痕。
        </p>
        <div class="hero-tags">
          <span>统一能力目录</span>
          <span>精细权限控制</span>
          <span>全链路调用审计</span>
        </div>
      </section>

      <section class="login-form">
        <h2>登录控制台</h2>
        <div class="muted">账号由系统管理员统一分配</div>

        <el-alert v-if="error" :title="error" type="error" :closable="false" show-icon />

        <el-form ref="formRef" :model="form" :rules="rules" label-position="top" @submit.prevent>
          <el-form-item label="用户名" prop="username">
            <el-input v-model="form.username" size="large" placeholder="请输入用户名" autocomplete="username" />
          </el-form-item>
          <el-form-item label="密码" prop="password">
            <el-input
              v-model="form.password"
              size="large"
              type="password"
              show-password
              placeholder="请输入密码"
              autocomplete="current-password"
              @keyup.enter="submit"
            />
          </el-form-item>
          <el-button type="primary" size="large" :loading="loading" @click="submit">登录</el-button>
        </el-form>

        <div class="muted">登录即表示你已阅读并遵守企业数据安全规范</div>
      </section>
    </div>
  </div>
</template>

<script setup lang="ts">
import { reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { useUserStore } from '@/stores/user'

const route = useRoute()
const router = useRouter()
const user = useUserStore()

const formRef = ref()
const loading = ref(false)
const error = ref('')
const form = reactive({ username: '', password: '' })
const rules = {
  username: [{ required: true, message: '请输入用户名', trigger: 'blur' }],
  password: [{ required: true, message: '请输入密码', trigger: 'blur' }]
}

async function submit() {
  if (loading.value) return
  const valid = await formRef.value?.validate().catch(() => false)
  if (!valid) return
  loading.value = true
  error.value = ''
  try {
    await user.login(form.username.trim(), form.password)
    const rawRedirect = typeof route.query.redirect === 'string' ? route.query.redirect : ''
    // 只允许站内绝对路径，避免 ?redirect=//evil.com 之类的开放重定向
    const redirect = rawRedirect.startsWith('/') && !rawRedirect.startsWith('//') ? rawRedirect : ''
    const landing = user.hasAdminAccess ? '/admin/dashboard' : '/'
    router.replace(redirect || landing)
  } catch (e: any) {
    error.value = e?.message || '登录失败，请检查用户名和密码'
  } finally {
    loading.value = false
  }
}
</script>
