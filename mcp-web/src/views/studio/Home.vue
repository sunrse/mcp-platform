<template>
  <div>
    <section class="card studio-hero">
      <div>
        <h2 class="page-title" style="font-size: 24px">创作空间</h2>
        <p class="page-desc" style="max-width: 620px; line-height: 1.8">
          在这里创建自己的能力：Tool 走 JSON DSL 或内置实现，Prompt 是带参数的模板，
          Resource 与 Skill 是文件形态的知识。保存后发布，设为公开才会进入社区。
        </p>
        <div style="display: flex; gap: 10px; margin-top: 16px">
          <el-button type="primary" @click="router.push('/studio/tool')">开始创作</el-button>
          <el-button @click="router.push('/community/tool')">浏览社区</el-button>
        </div>
      </div>
      <div class="studio-flow">
        <div class="flow-step"><span class="step-index">1</span>选择能力类型</div>
        <div class="flow-step"><span class="step-index">2</span>完善能力内容</div>
        <div class="flow-step"><span class="step-index">3</span>保存并发布</div>
        <div class="flow-step"><span class="step-index">4</span>设为公开进社区</div>
      </div>
    </section>

    <div class="studio-grid">
      <div v-for="entry in entries" :key="entry.type" class="card studio-entry" @click="router.push(`/studio/${entry.key}`)">
        <div class="studio-entry__head">
          <el-tag size="small" :type="(TYPE_TAG[entry.type] as any)">{{ TYPE_LABEL[entry.type] }}</el-tag>
          <span class="muted">{{ entry.published }} 个已发布</span>
        </div>
        <h3 class="studio-entry__title">{{ entry.title }}</h3>
        <p class="studio-entry__desc">{{ entry.desc }}</p>
        <div class="studio-entry__foot">
          <span class="muted">我创建的 {{ entry.total }} 个</span>
          <el-button text type="primary" size="small">进入创作</el-button>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { studioApi } from '@/api/access'
import type { CapabilityType } from '@/types'
import { TYPE_LABEL, TYPE_TAG } from '@/utils'

const router = useRouter()

const entries = ref([
  {
    type: 'SKILL' as CapabilityType,
    key: 'skill',
    title: 'Skills 创作',
    desc: '上传 SKILL.md，沉淀可复用的操作手册与领域知识。',
    total: 0,
    published: 0
  },
  {
    type: 'TOOL' as CapabilityType,
    key: 'tool',
    title: 'Tools 创作',
    desc: '用 JSON DSL 串起 HTTP、SQL 与模板，把内部能力暴露成 MCP 工具。',
    total: 0,
    published: 0
  },
  {
    type: 'PROMPT' as CapabilityType,
    key: 'prompt',
    title: 'Prompts 创作',
    desc: '带参数的提示词模板，调用方填空即可拿到渲染后的内容。',
    total: 0,
    published: 0
  },
  {
    type: 'RESOURCE' as CapabilityType,
    key: 'resource',
    title: 'Resources 创作',
    desc: '把文档或短文本挂成资源，供客户端按 URI 读取。',
    total: 0,
    published: 0
  }
])

async function load() {
  await Promise.allSettled(
    entries.value.map(async (entry) => {
      try {
        const all = await studioApi.page({ capabilityType: entry.type, page: 1, size: 1 })
        entry.total = all.total
      } catch {
        entry.total = 0
      }
      try {
        const published = await studioApi.page({ capabilityType: entry.type, lifecycle: 'PUBLISHED', page: 1, size: 1 })
        entry.published = published.total
      } catch {
        entry.published = 0
      }
    })
  )
}

onMounted(load)
</script>

<style scoped>
.studio-hero {
  display: flex;
  justify-content: space-between;
  gap: 30px;
  align-items: flex-start;
  flex-wrap: wrap;
  margin-bottom: 18px;
}

.studio-flow {
  min-width: 260px;
  display: flex;
  flex-direction: column;
  gap: 10px;
  background: #f8fafc;
  border: 1px dashed var(--border);
  border-radius: 12px;
  padding: 16px 18px;
}

.flow-step {
  display: flex;
  align-items: center;
  gap: 8px;
  font-size: 13px;
  color: var(--text-soft);
}

.studio-grid {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(300px, 1fr));
  gap: 14px;
}

.studio-entry {
  cursor: pointer;
  transition: border-color 0.15s, transform 0.15s;
}

.studio-entry:hover {
  border-color: #bfdbfe;
  transform: translateY(-1px);
}

.studio-entry__head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 8px;
}

.studio-entry__title {
  margin: 0 0 6px;
  font-size: 17px;
}

.studio-entry__desc {
  margin: 0;
  font-size: 13px;
  color: #4b5563;
  line-height: 1.7;
  min-height: 44px;
}

.studio-entry__foot {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-top: 12px;
  padding-top: 10px;
  border-top: 1px dashed var(--border);
}
</style>
