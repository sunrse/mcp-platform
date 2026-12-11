<template>
  <el-dialog
    v-model="visible"
    :title="`${TYPE_LABEL[type]} 配置说明`"
    width="min(780px, 100%)"
    append-to-body
    class="guide-dialog"
  >
    <div class="guide">
      <p class="guide-intro">{{ guide.intro }}</p>

      <h4 class="guide-h">字段</h4>
      <el-table :data="guide.fields" size="small" border>
        <el-table-column prop="field" label="字段" width="182">
          <template #default="{ row }">
            <span class="mono">{{ row.field }}</span>
          </template>
        </el-table-column>
        <el-table-column prop="required" label="必填" width="86" />
        <el-table-column prop="desc" label="说明" />
      </el-table>

      <h4 class="guide-h">示例</h4>
      <div class="guide-code-wrap">
        <pre class="guide-code">{{ guide.example }}</pre>
        <el-button class="guide-copy" size="small" @click="copyExample">复制</el-button>
      </div>

      <h4 class="guide-h">注意</h4>
      <ul class="guide-notes">
        <li v-for="(note, index) in guide.notes" :key="index">{{ note }}</li>
      </ul>
    </div>

    <template #footer>
      <el-button @click="visible = false">关闭</el-button>
      <el-button type="primary" @click="applyExample">用示例填充编辑器</el-button>
    </template>
  </el-dialog>
</template>

<script setup lang="ts">
import { computed } from 'vue'
import { ElMessage } from 'element-plus'
import type { CapabilityType } from '@/types'
import { TYPE_LABEL } from '@/utils'

interface GuideField {
  field: string
  required: string
  desc: string
}

interface Guide {
  intro: string
  fields: GuideField[]
  example: string
  notes: string[]
}

const props = defineProps<{ type: CapabilityType }>()
const visible = defineModel<boolean>({ required: true })
const emit = defineEmits<{ (e: 'apply', value: string): void }>()

const GUIDES: Record<CapabilityType, Guide> = {
  TOOL: {
    intro: 'Tool 是给 MCP 客户端调用的工具：inputSchema 决定客户端看到的入参，dsl 决定真正怎么执行。',
    fields: [
      { field: 'inputSchema', required: '是', desc: 'JSON Schema 对象，properties 里的字段就是调用参数，required 里写必填' },
      { field: 'dsl.dslVersion', required: '是', desc: '版本号，固定为 1' },
      { field: 'dsl.steps', required: '是', desc: '非空数组，按顺序执行；每步可带 timeoutMs 做单步超时' },
      { field: 'dsl.steps[].id', required: '是', desc: '步骤唯一名，不能叫 input；后续步骤用它引用这一步的输出' },
      { field: 'dsl.steps[].type', required: '是', desc: 'http / sql / template / pick 四种之一' },
      { field: 'dsl.steps[].requestId', required: 'http 必填', desc: '请求配置里的 requestId，必须是已发布状态' },
      { field: 'dsl.steps[].params', required: '选填', desc: '键值对，值里可以写 ${input.x} 或 ${前序步骤id.x}' },
      { field: 'dsl.steps[].datasourceKey', required: 'sql 必填', desc: '数据源 key，只能查已发布的数据源' },
      { field: 'dsl.steps[].sql', required: 'sql 必填', desc: '只允许单条 SELECT；参数写 #{input.xxx}，后端换成 ? 预编译，不做字符串拼接' },
      { field: 'dsl.steps[].maxRows', required: '选填', desc: 'sql 返回行数，1~1000，不写默认 100' },
      { field: 'dsl.steps[].text', required: 'template 必填', desc: '文本模板，${} 占位会被替换，这一步输出 {"text": ...}' },
      { field: 'dsl.steps[].from / path', required: 'pick 必填', desc: 'from 指前序步骤 id，path 形如 rows[0].status，用来取子集' },
      { field: 'dsl.output', required: '是', desc: '最终输出指向哪个步骤 id，工具就返回那一步的结果' }
    ],
    example: JSON.stringify(
      {
        inputSchema: {
          type: 'object',
          properties: {
            orderId: { type: 'string', description: '订单号' }
          },
          required: ['orderId']
        },
        dsl: {
          dslVersion: 1,
          steps: [
            {
              id: 'q',
              type: 'sql',
              datasourceKey: 'mcp_platform_ro',
              sql: 'SELECT order_id, status FROM orders WHERE order_id = #{input.orderId}',
              maxRows: 1,
              timeoutMs: 3000
            },
            { id: 'pickRow', type: 'pick', from: 'q', path: 'rows[0]' }
          ],
          output: 'pickRow'
        }
      },
      null,
      2
    ),
    notes: [
      '变量只能引用 input 和前序步骤，引用还没执行的步骤会在保存时报错。',
      '整条链路默认 10 秒超时，单步 timeoutMs 再大也只按剩余时间算。',
      '步骤结果结构：http → {status, data, body}；sql → {columns, row_count, rows, truncated, ...}；template → {text}；pick → 取值结果。',
      '内置工具（builtin）由服务端代码注册，用户能力必须写 dsl，不能配 builtin。'
    ]
  },
  PROMPT: {
    intro: 'Prompt 是带参数的提示词模板，调用方传参后按名字做字符串替换，返回渲染好的文本。',
    fields: [
      { field: 'template', required: '是', desc: '提示词正文，里面用 ${参数名} 占位' },
      { field: 'argumentsSchema', required: '选填', desc: 'JSON Schema，告诉客户端有哪些参数；只用于参数说明，不影响替换' }
    ],
    example: JSON.stringify(
      {
        template: '你是售后客服。用户问题：${question}\n关联订单：${orderId}\n请给出处理步骤。',
        argumentsSchema: {
          type: 'object',
          properties: {
            question: { type: 'string' },
            orderId: { type: 'string' }
          },
          required: ['question']
        }
      },
      null,
      2
    ),
    notes: [
      '替换只按参数名精确匹配，区分大小写，参数名建议和 argumentsSchema 里的 properties 保持一致。',
      '调用方没传的参数，占位符原样保留，不会报错；要强制必填就写在 argumentsSchema.required 里。',
      '返回的是渲染后的纯文本，不执行任何模板语法。'
    ]
  },
  RESOURCE: {
    intro: 'Resource 是一段可被客户端读取的内容，可以是内联文本，也可以是你上传的文件。',
    fields: [
      { field: 'mimeType', required: '是', desc: '资源类型，如 text/markdown、application/json；没填按 application/octet-stream 下发' },
      { field: 'contentText', required: '二选一', desc: '内联文本，直接作为资源正文返回' },
      { field: 'objectKey', required: '二选一', desc: '上传文件后自动回填；客户端拿到的是短时效预签名下载链接，不是 objectKey' }
    ],
    example: JSON.stringify(
      {
        mimeType: 'text/markdown',
        contentText: '# 售后政策\n\n签收 7 天内可无理由退货，需保持外包装完整。'
      },
      null,
      2
    ),
    notes: [
      'contentText 和 objectKey 同时存在时，优先下发 contentText。',
      '上传单个文件不超过 5MB；上传只会写回 objectKey，你手写的其他字段保持不变。',
      '文件型资源给客户端的是临时链接，过期需要重新读取，不要把它写进固定文档。'
    ]
  },
  SKILL: {
    intro: 'Skill 是把一份技能文件（通常是 Markdown 或 zip）挂到平台上，客户端按 skill:// 资源读取。',
    fields: [
      { field: 'objectKey', required: '是', desc: '上传后的文件键，由上传自动回填，不需要手写' },
      { field: 'fileName', required: '选填', desc: '原始文件名，只用于人和客户端识别，不参与运行' }
    ],
    example: JSON.stringify(
      {
        objectKey: '12/8f3c2a9e0b7d4c6f9a1e5b8d2c4f6a8e.md',
        fileName: 'order-skill.md'
      },
      null,
      2
    ),
    notes: [
      'MCP 里以 skill:// 资源形式下发，文件内容给的是预签名下载链接。',
      '上传路径带创建人前缀，别人拿不到你的文件；单文件不超过 5MB。',
      '没有 objectKey 时保存会被拦，先上传再保存。'
    ]
  }
}

const guide = computed(() => GUIDES[props.type])

async function copyExample() {
  try {
    await navigator.clipboard.writeText(guide.value.example)
    ElMessage.success('示例已复制')
  } catch {
    ElMessage.warning('浏览器不允许读剪贴板，请手动选中复制')
  }
}

function applyExample() {
  emit('apply', guide.value.example)
  visible.value = false
}
</script>

<style scoped>
.guide-intro {
  margin: 0 0 14px;
  font-size: 13px;
  color: var(--text-soft);
  line-height: 1.7;
}

.guide-h {
  margin: 18px 0 8px;
  font-size: 13px;
  font-weight: 600;
}

.guide-code-wrap {
  position: relative;
}

.guide-code {
  margin: 0;
  padding: 12px 14px;
  background: #f6f7f9;
  border: 1px solid var(--border);
  border-radius: 6px;
  font-family: Consolas, Monaco, monospace;
  font-size: 12px;
  line-height: 1.7;
  max-height: 280px;
  overflow: auto;
  white-space: pre;
}

.guide-copy {
  position: absolute;
  top: 8px;
  right: 8px;
}

.guide-notes {
  margin: 0;
  padding-left: 18px;
  font-size: 12.5px;
  color: var(--text-soft);
  line-height: 1.9;
}

.mono {
  font-family: Consolas, Monaco, monospace;
  font-size: 12px;
}
</style>