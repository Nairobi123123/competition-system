<template>
  <div>
    <div class="panel">
      <h3>消息通知</h3>
      <el-empty v-if="list.length === 0" description="暂无消息" />
      <div v-for="m in list" :key="m.id" class="member-row" style="cursor:pointer;" @click="read(m)">
        <div class="av" :style="m.isRead ? 'background:#9FB2C8' : 'background:var(--accent)'">{{ m.isRead ? '已' : '新' }}</div>
        <div class="info">
          <b>{{ m.title }} <span v-if="!m.isRead" class="badge st-pending">未读</span></b>
          <small>{{ m.content }}</small>
        </div>
        <span style="color:var(--ink-3);font-size:12px;flex-shrink:0;">{{ fmtTime(m.createTime) }}</span>
      </div>
      <div v-if="list.length" style="margin-top:12px;text-align:right;">
        <button class="btn btn-sm btn-ghost" @click="readAll">全部标记已读</button>
      </div>
      <el-pagination
          v-if="total > size"
          v-model:current-page="page"
          :page-size="size"
          :total="total"
          layout="prev, pager, next, total"
          style="margin-top:16px;justify-content:flex-end"
          @current-change="load"
      />
    </div>
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import api from '../../api'
import { ElMessage } from 'element-plus'
import { fmtTime } from '../../utils/ui'

const list = ref([])
const page = ref(1)
const size = 15
const total = ref(0)
onMounted(load)

async function load() {
  const { data } = await api.get('/message/my/page', { params: { page: page.value, size } })
  list.value = data.records || []
  total.value = data.total || 0
}

async function read(m) {
  if (!m.isRead) {
    await api.post(`/message/${m.id}/read`)

    // 重新加载当前列表，把文字变成“已”和灰色
    load()

    // 🔥 核心：通知外层组件（左侧菜单/红点）重新获取未读数
    window.dispatchEvent(new CustomEvent('refresh-unread-count'))
  }
}

async function readAll() {
  await api.post('/message/read-all')
  ElMessage.success('已全部标记为已读')

  load() // 重新加载列表

  // 🔥 核心：通知外层组件重新获取未读数
  window.dispatchEvent(new CustomEvent('refresh-unread-count'))
}
</script>
