<template>
  <div>
    <div class="page-header">
      <h2 class="page-title">我的 MCP 配置</h2>
      <p class="page-desc">一个 Token 对应一套能力可见范围。勾选的是能力子集，最终还受角色能力上限约束。</p>
    </div>

    <el-alert
      type="info"
      :closable="false"
      show-icon
      title="已创建 Token 的勾选不可修改（后端无更新接口）。这里调整勾选后，需要「以此配置新建 Token」才会生效。"
      style="margin-bottom: 16px"
    />

    <div class="mcp-layout">
      <div class="card mcp-side">
        <div class="section-title">我的 Token</div>
        <div v-if="!tokens.length" class="muted">还没有 Token，先去创建一个。</div>
        <div
          v-for="token in tokens"
          :key="token.id"
          class="token-item"
          :class="{ active: selectedId === token.id }"
          @click="selectToken(token)"
        >
          <div>
            <div class="token-name">{{ token.tokenName }}</div>
            <div class="muted mono">{{ token.tokenPrefix }}… · {{ token.capabilities?.length || 0 }} 个能力</div>
          </div>
          <el-tag size="small" :type="token.isActive === 1 ? 'success' : 'info'">
            {{ token.isActive === 1 ? '启用' : '停用' }}
          </el-tag>
        </div>
        <div style="display: flex; gap: 8px; margin-top: 14px">
          <el-button size="small" @click="router.push('/me/tokens')">管理 Token</el-button>
          <el-button size="small" type="primary" @click="openCreate">新建 Token</el-button>
        </div>
      </div>

      <div class="card mcp-main">
        <div class="toolbar">
          <div class="section-title" style="margin: 0">
            能力勾选
            <span class="muted">{{ refs.length }} 项</span>
          </div>
          <div class="toolbar__right">
            <el-button size="small" text @click="copyConfig" :disabled="!createdConfig">复制 Cursor 配置</el-button>
            <el-button size="small" type="primary" @click="openCreate">以此配置新建 Token</el-button>
          </div>
        </div>

        <CapabilityPicker v-model="refs" :capabilities="candidates" />
      </div>
    </div>

    <el-dialog v-model="createVisible" title="新建 Token" width="520px">
      <el-form label-width="90px">
        <el-form-item label="Token 名称">
          <el-input v-model="createForm.tokenName" placeholder="如 本地 Claude Code" />
        </el-form-item>
        <el-form-item label="过期时间">
          <el-date-picker
            v-model="createForm.expireTime"
            type="datetime"
            placeholder="留空表示永不过期"
            value-format="timestamp"
            style="width: 100%"
          />
        </el-form-item>
        <el-form-item label="已勾选">
          <span class="muted">{{ refs.length }} 个能力</span>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="createVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="createToken">创建</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="plainVisible" title="Token 已创建" width="620px" :close-on-click-modal="false">
      <el-alert type="warning" :closable="false" show-icon title="明文只显示这一次，关闭后无法再次查看。" style="margin-bottom: 12px" />
      <div class="section-title">Token</div>
      <pre class="json-box small">{{ plainText }}</pre>
      <template v-if="createdConfig">
        <div class="section-title" style="margin-top: 14px">Cursor / Claude 配置</div>
        <pre class="json-box small">{{ createdConfig }}</pre>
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
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { meApi } from '@/api/access'
import type { CapabilityRef, CapabilityRes, TokenRes } from '@/types'
import CapabilityPicker from '@/components/CapabilityPicker.vue'

const router = useRouter()

const tokens = ref<TokenRes[]>([])
const candidates = ref<CapabilityRes[]>([])
const selectedId = ref<number | null>(null)
const refs = ref<CapabilityRef[]>([])

const createVisible = ref(false)
const saving = ref(false)
const createForm = reactive<{ tokenName: string; expireTime: number | null }>({ tokenName: '', expireTime: null })

const plainVisible = ref(false)
const plainText = ref('')
const createdConfig = ref('')

async function loadTokens() {
  try {
    tokens.value = await meApi.tokens()
    if (!selectedId.value && tokens.value.length) {
      selectToken(tokens.value[0])
    } else if (selectedId.value) {
      const current = tokens.value.find((item) => item.id === selectedId.value)
      if (current) selectToken(current)
    }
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

function selectToken(token: TokenRes) {
  selectedId.value = token.id
  refs.value = [...(token.capabilities || [])]
}

function openCreate() {
  createForm.tokenName = ''
  createForm.expireTime = null
  createVisible.value = true
}

async function createToken() {
  if (!createForm.tokenName.trim()) {
    ElMessage.warning('请填写 Token 名称')
    return
  }
  saving.value = true
  try {
    const res = await meApi.createToken({
      tokenName: createForm.tokenName.trim(),
      expireTime: createForm.expireTime,
      capabilities: refs.value
    })
    plainText.value = res.tokenPlainText
    createdConfig.value = res.cursorConfig || ''
    plainVisible.value = true
    createVisible.value = false
    selectedId.value = res.token.id
    await loadTokens()
  } finally {
    saving.value = false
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

function copyConfig() {
  if (!createdConfig.value) {
    ElMessage.warning('配置只在创建 Token 时生成一次，请先「以此配置新建 Token」')
    return
  }
  copyText(createdConfig.value)
}

onMounted(() => {
  loadTokens()
  loadCandidates()
})
</script>

<style scoped>
.mcp-layout {
  display: grid;
  grid-template-columns: 330px 1fr;
  gap: 16px;
  align-items: start;
}

.mcp-side {
  position: sticky;
  top: 0;
}

.token-item {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
  padding: 10px 12px;
  border: 1px solid var(--border);
  border-radius: 10px;
  margin-bottom: 8px;
  cursor: pointer;
}

.token-item:hover {
  border-color: #bfdbfe;
}

.token-item.active {
  border-color: var(--brand);
  background: #eff6ff;
}

.token-name {
  font-size: 13px;
  font-weight: 600;
  margin-bottom: 2px;
}

.mono {
  font-family: Consolas, Monaco, monospace;
  font-size: 11.5px;
}
</style>
