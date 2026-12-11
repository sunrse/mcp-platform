<template>
  <div>
    <div class="page-header">
      <h2 class="page-title">审计日志</h2>
      <p class="page-desc">后台操作与 MCP 调用共用一张表。时间筛选会按 yyyy-MM-dd HH:mm:ss 传给后端。</p>
    </div>

    <div class="card">
      <el-form :model="query" label-width="86px" label-position="left" size="small" class="audit-filter">
        <el-row :gutter="12">
          <el-col :span="6">
            <el-form-item label="来源">
              <el-select v-model="query.phase" placeholder="全部" clearable style="width: 100%">
                <el-option label="后台" value="ADMIN" />
                <el-option label="MCP" value="MCP" />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="6">
            <el-form-item label="结果">
              <el-select v-model="query.status" placeholder="全部" clearable style="width: 100%">
                <el-option label="成功" value="SUCCESS" />
                <el-option label="失败" value="FAILED" />
                <el-option label="拒绝" value="DENIED" />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="6">
            <el-form-item label="能力类型">
              <el-select v-model="query.capabilityType" placeholder="全部" clearable style="width: 100%">
                <el-option v-for="type in ['TOOL', 'PROMPT', 'RESOURCE', 'SKILL']" :key="type" :label="type" :value="type" />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="6">
            <el-form-item label="用户 ID">
              <el-input-number v-model="query.userId" :min="1" controls-position="right" placeholder="不限" style="width: 100%" />
            </el-form-item>
          </el-col>
          <el-col :span="6">
            <el-form-item label="能力编码">
              <el-input v-model="query.capabilityCode" placeholder="精确匹配" clearable />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="时间范围">
              <el-date-picker
                v-model="range"
                type="datetimerange"
                start-placeholder="开始时间"
                end-placeholder="结束时间"
                value-format="timestamp"
                style="width: 100%"
              />
            </el-form-item>
          </el-col>
          <el-col :span="6">
            <el-form-item label-width="0">
              <div style="display: flex; gap: 8px">
                <el-button type="primary" @click="reload">查询</el-button>
                <el-button @click="reset">重置</el-button>
              </div>
            </el-form-item>
          </el-col>
        </el-row>
      </el-form>

      <div class="toolbar">
        <span class="muted">共 {{ total }} 条记录</span>
        <div class="toolbar__right">
          <el-button size="small" :loading="exporting" @click="exportCsv">导出 CSV</el-button>
        </div>
      </div>

      <el-table :data="rows" v-loading="loading" size="small">
        <el-table-column label="时间" width="165">
          <template #default="{ row }">{{ fmtTime(row.createTime) }}</template>
        </el-table-column>
        <el-table-column label="来源" width="80">
          <template #default="{ row }"><StatusTag :phase="row.phase" /></template>
        </el-table-column>
        <el-table-column label="用户" width="130">
          <template #default="{ row }">{{ row.userName || row.userId || '-' }}</template>
        </el-table-column>
        <el-table-column label="能力" min-width="200">
          <template #default="{ row }">
            <div>{{ row.capabilityName || '-' }}</div>
            <div class="mono">{{ row.capabilityType ? `${row.capabilityType} · ` : '' }}{{ row.capabilityCode || '-' }}</div>
          </template>
        </el-table-column>
        <el-table-column prop="action" label="动作" width="100" />
        <el-table-column label="结果" width="90">
          <template #default="{ row }"><StatusTag :status="row.status" /></template>
        </el-table-column>
        <el-table-column label="耗时" width="90">
          <template #default="{ row }">{{ row.durationMs == null ? '-' : `${row.durationMs}ms` }}</template>
        </el-table-column>
        <el-table-column label="traceId" width="150" show-overflow-tooltip>
          <template #default="{ row }"><span class="mono">{{ row.traceId }}</span></template>
        </el-table-column>
        <el-table-column label="操作" width="90" fixed="right">
          <template #default="{ row }">
            <el-button text size="small" @click="openDetail(row)">详情</el-button>
          </template>
        </el-table-column>
        <template #empty><el-empty description="没有匹配的审计记录" :image-size="60" /></template>
      </el-table>

      <TablePager :page="page" :size="size" :total="total" @change="onPageChange" />
    </div>

    <el-dialog v-model="detailVisible" title="调用详情" width="720px">
      <div v-if="detail" class="detail-grid">
        <span class="label">时间</span><span>{{ fmtTime(detail.createTime) }}</span>
        <span class="label">traceId</span><span class="mono">{{ detail.traceId }}</span>
        <span class="label">来源</span><span>{{ detail.phase }}</span>
        <span class="label">用户</span><span>{{ detail.userName || detail.userId || '-' }}</span>
        <span class="label">Token</span><span class="mono">{{ detail.tokenPrefix || '-' }}</span>
        <span class="label">能力</span><span>{{ detail.capabilityType || '-' }} / {{ detail.capabilityCode || '-' }}</span>
        <span class="label">动作</span><span>{{ detail.action }}</span>
        <span class="label">结果</span><span>{{ detail.status }}</span>
        <span class="label">耗时</span><span>{{ detail.durationMs == null ? '-' : `${detail.durationMs}ms` }}</span>
        <span class="label">客户端 IP</span><span>{{ detail.clientIp || '-' }}</span>
        <span class="label">错误码</span><span>{{ detail.errorCode || '-' }}</span>
        <span class="label">错误信息</span><span>{{ detail.errorMessage || '-' }}</span>
      </div>
      <div class="section-title" style="margin-top: 16px">请求参数</div>
      <pre class="json-box small">{{ paramsText }}</pre>
      <template #footer><el-button @click="detailVisible = false">关闭</el-button></template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import dayjs from 'dayjs'
import { auditApi } from '@/api/audit'
import { downloadBlob } from '@/api/http'
import type { AuditLogRes, AuditQuery } from '@/types'
import TablePager from '@/components/TablePager.vue'
import StatusTag from '@/components/StatusTag.vue'
import { fmtTime, prettyJson } from '@/utils'

const rows = ref<AuditLogRes[]>([])
const total = ref(0)
const page = ref(1)
const size = ref(10)
const loading = ref(false)
const exporting = ref(false)
const range = ref<[number, number] | null>(null)

const query = reactive<AuditQuery>({
  phase: '',
  status: '',
  capabilityType: '',
  capabilityCode: '',
  userId: null
})

const detailVisible = ref(false)
const detail = ref<AuditLogRes | null>(null)
const paramsText = computed(() => prettyJson(detail.value?.requestParams || ''))

function buildParams() {
  const params: Record<string, any> = { page: page.value, size: size.value }
  if (query.phase) params.phase = query.phase
  if (query.status) params.status = query.status
  if (query.capabilityType) params.capabilityType = query.capabilityType
  if (query.capabilityCode) params.capabilityCode = query.capabilityCode
  if (query.userId) params.userId = query.userId
  if (range.value) {
    params.startTime = dayjs(range.value[0]).format('YYYY-MM-DD HH:mm:ss')
    params.endTime = dayjs(range.value[1]).format('YYYY-MM-DD HH:mm:ss')
  }
  return params
}

async function load() {
  loading.value = true
  try {
    const res = await auditApi.page(buildParams())
    rows.value = res.list
    total.value = res.total
  } finally {
    loading.value = false
  }
}

function reload() {
  page.value = 1
  load()
}

function reset() {
  query.phase = ''
  query.status = ''
  query.capabilityType = ''
  query.capabilityCode = ''
  query.userId = null
  range.value = null
  reload()
}

function onPageChange(nextPage: number, nextSize: number) {
  page.value = nextPage
  size.value = nextSize
  load()
}

function openDetail(row: AuditLogRes) {
  detail.value = row
  detailVisible.value = true
}

async function exportCsv() {
  exporting.value = true
  try {
    const params = buildParams()
    delete params.page
    delete params.size
    await downloadBlob('/audits/export', params, `audits-${dayjs().format('YYYYMMDD-HHmmss')}.csv`)
  } catch {
    // downloadBlob 已提示具体错误，这里不再重复弹
  } finally {
    exporting.value = false
  }
}

onMounted(load)
</script>

<style scoped>
.mono {
  font-family: Consolas, Monaco, monospace;
  font-size: 12px;
}

.audit-filter :deep(.el-form-item) {
  margin-bottom: 8px;
}
</style>
