<template>
  <div>
    <div class="page-header">
      <h2 class="page-title">我的 Token</h2>
      <p class="page-desc">Token 是 MCP 客户端的凭据。明文只在创建时返回一次，列表只显示前缀。</p>
    </div>

    <div class="toolbar">
      <span class="muted">共 {{ tokens.length }} 个 Token</span>
      <div class="toolbar__right">
        <el-button type="primary" @click="openCreate">新建 Token</el-button>
      </div>
    </div>

    <div v-if="tokens.length" class="token-grid">
      <div v-for="token in tokens" :key="token.id" class="card token-card">
        <div class="token-card__head">
          <div>
            <div class="token-card__name">{{ token.tokenName }}</div>
            <div class="muted mono">{{ token.tokenPrefix }}…</div>
          </div>
          <el-tag size="small" :type="token.isActive === 1 ? 'success' : 'info'">
            {{ token.isActive === 1 ? '启用' : '停用' }}
          </el-tag>
        </div>

        <div class="detail-grid" style="font-size: 12.5px">
          <span class="label">过期时间</span><span>{{ timeText(token.expireTime) }}</span>
          <span class="label">能力数量</span><span>{{ token.capabilities?.length || 0 }} 个</span>
          <span class="label">创建时间</span><span>{{ fmtDay(token.createTime) }}</span>
        </div>

        <div class="token-card__caps">
          <el-tag
            v-for="ref in token.capabilities?.slice(0, 6)"
            :key="`${ref.capabilityType}:${ref.capabilityCode}`"
            size="small"
            effect="plain"
            style="margin: 2px 4px 2px 0"
          >
            {{ ref.capabilityCode }}
          </el-tag>
          <span v-if="(token.capabilities?.length || 0) > 6" class="muted">
            +{{ (token.capabilities?.length || 0) - 6 }}
          </span>
          <span v-if="!token.capabilities?.length" class="muted">未勾选任何能力</span>
        </div>

        <div class="token-card__foot">
          <el-button text size="small" @click="toggle(token)">{{ token.isActive === 1 ? '停用' : '启用' }}</el-button>
          <el-button text size="small" type="danger" @click="remove(token)">删除</el-button>
        </div>
      </div>
    </div>
    <el-empty v-else description="还没有 Token" :image-size="80" />

    <el-dialog v-model="createVisible" title="新建 Token" width="600px">
      <el-form label-width="90px">
        <el-form-item label="Token 名称">
          <el-input v-model="form.tokenName" placeholder="如 本地 Cursor" />
        </el-form-item>
        <el-form-item label="过期时间">
          <el-date-picker
            v-model="form.expireTime"
            type="datetime"
            placeholder="留空表示永不过期"
            value-format="timestamp"
            style="width: 100%"
          />
        </el-form-item>
      </el-form>
      <div class="section-title">勾选能力</div>
      <CapabilityPicker v-model="refs" :capabilities="candidates" />
      <template #footer>
        <el-button @click="createVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="createToken">创建</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="plainVisible" title="Token 已创建" width="620px" :close-on-click-modal="false">
      <el-alert type="warning" :closable="false" show-icon title="明文只显示这一次，关闭后无法再次查看。" style="margin-bottom: 12px" />
      <pre class="json-box small">{{ plainText }}</pre>
      <template v-if="cursorConfig">
        <div class="section-title" style="margin-top: 14px">Cursor 配置</div>
        <pre class="json-box small">{{ cursorConfig }}</pre>
      </template>
      <template #footer>
        <el-button @click="copyText(plainText)">复制 Token</el-button>
        <el-button type="primary" @click="plainVisible = false">我已保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { meApi } from '@/api/access'
import type { CapabilityRef, CapabilityRes, TokenRes } from '@/types'
import CapabilityPicker from '@/components/CapabilityPicker.vue'
import { fmtDay, timeText } from '@/utils'

const tokens = ref<TokenRes[]>([])
const candidates = ref<CapabilityRes[]>([])

const createVisible = ref(false)
const saving = ref(false)
const form = reactive<{ tokenName: string; expireTime: number | null }>({ tokenName: '', expireTime: null })
const refs = ref<CapabilityRef[]>([])

const plainVisible = ref(false)
const plainText = ref('')
const cursorConfig = ref('')

async function load() {
  try {
    tokens.value = await meApi.tokens()
  } catch {
    tokens.value = []
  }
}

async function loadCandidates() {
  try {
    candidates.value = await meApi.capabilities()
  } catch {
    candidates.value = []
  }
}

function openCreate() {
  form.tokenName = ''
  form.expireTime = null
  refs.value = []
  createVisible.value = true
}

async function createToken() {
  if (!form.tokenName.trim()) {
    ElMessage.warning('请填写 Token 名称')
    return
  }
  saving.value = true
  try {
    const res = await meApi.createToken({
      tokenName: form.tokenName.trim(),
      expireTime: form.expireTime,
      capabilities: refs.value
    })
    plainText.value = res.tokenPlainText
    cursorConfig.value = res.cursorConfig || ''
    plainVisible.value = true
    createVisible.value = false
    load()
  } finally {
    saving.value = false
  }
}

async function toggle(token: TokenRes) {
  try {
    await meApi.setTokenActive(token.id, token.isActive === 1 ? 0 : 1)
    ElMessage.success(token.isActive === 1 ? '已停用' : '已启用')
    load()
  } catch {
    // 统一提示
  }
}

async function remove(token: TokenRes) {
  try {
    await ElMessageBox.confirm(`确定删除 Token「${token.tokenName}」？`, '删除 Token', {
      type: 'warning',
      confirmButtonText: '删除'
    })
  } catch {
    return
  }
  try {
    await meApi.removeToken(token.id)
    ElMessage.success('已删除')
    load()
  } catch {
    // 统一提示
  }
}

async function copyText(text: string) {
  try {
    await navigator.clipboard.writeText(text)
    ElMessage.success('已复制')
  } catch {
    ElMessage.warning('复制失败，请手动选中复制')
  }
}

onMounted(() => {
  load()
  loadCandidates()
})
</script>

<style scoped>
.token-grid {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(320px, 1fr));
  gap: 14px;
}

.token-card {
  display: flex;
  flex-direction: column;
  gap: 10px;
}

.token-card__head {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
}

.token-card__name {
  font-size: 15px;
  font-weight: 600;
}

.token-card__caps {
  min-height: 34px;
}

.token-card__foot {
  display: flex;
  justify-content: flex-end;
  border-top: 1px dashed var(--border);
  padding-top: 8px;
}

.mono {
  font-family: Consolas, Monaco, monospace;
  font-size: 12px;
}
</style>
