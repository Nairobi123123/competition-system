<template>
  <div style="display:flex;gap:8px;flex-wrap:wrap">
    <button
        v-for="item in items"
        :key="item.type"
        class="btn btn-sm btn-ghost"
        :disabled="loading === item.type"
        @click="download(item)"
    >
      {{ loading === item.type ? '导出中…' : item.label }}
    </button>
  </div>
</template>

<script setup>
import { ref } from 'vue'
import { downloadAuthenticatedFile } from '../api'

const props = defineProps({
  editionId: { type: Number, default: null },
  collegeId: { type: Number, default: null }
})

const items = [
  { type: 'registrations', label: '报名名单' },
  { type: 'quotas', label: '名额使用表' },
  { type: 'reviews', label: '评分汇总' },
  { type: 'awards', label: '获奖名单' },
  { type: 'credits', label: '学分汇总' },
  { type: 'funds', label: '经费汇总' }
]
const loading = ref('')

async function download(item) {
  loading.value = item.type
  try {
    const query = new URLSearchParams()
    if (props.editionId) query.set('editionId', props.editionId)
    if (props.collegeId) query.set('collegeId', props.collegeId)
    const suffix = query.toString() ? `?${query}` : ''
    await downloadAuthenticatedFile(
        `/export/${item.type}${suffix}`,
        `${item.label}-${new Date().toISOString().slice(0, 10)}.csv`
    )
  } finally {
    loading.value = ''
  }
}
</script>
