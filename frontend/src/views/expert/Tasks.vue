<template>
  <div>
    <div class="hello">
      <div>
        <h1>评审任务</h1>
        <p>共 {{ list.length }} 份评审任务，已完成 {{ completed }} 份。</p>
      </div>
    </div>

    <div class="panel">
      <h3>我的评审任务</h3>
      <el-empty v-if="list.length === 0" description="暂无评审任务" />
      <table v-else class="tbl">
        <thead><tr><th>作品与队伍</th><th>材料</th><th>状态</th><th>得分</th><th>提交时间</th><th>操作</th></tr></thead>
        <tbody>
          <tr v-for="task in list" :key="task.id">
            <td>
              <b>{{ task.workTitle }}</b>
              <div style="color:var(--ink-3);font-size:12px">{{ task.teamName }}</div>
            </td>
            <td>
              <button v-if="task.fileName && task.hasFile" class="btn btn-sm btn-ghost" @click="downloadWork(task)">查看材料</button>
              <span v-else style="color:var(--ink-3)">暂无文件</span>
            </td>
            <td><span class="badge" :class="task.status === 'COMPLETED' ? 'st-pass' : 'st-pending'">{{ task.status === 'COMPLETED' ? '已完成' : '待评审' }}</span></td>
            <td><b>{{ task.score ?? '—' }}</b></td>
            <td>{{ fmtTime(task.submitTime) || '—' }}</td>
            <td class="row-act">
              <button class="btn btn-sm" :class="task.status === 'COMPLETED' ? 'btn-ghost' : 'btn-teal'" :disabled="task.status === 'COMPLETED'" @click="openScore(task)">
                {{ task.status === 'COMPLETED' ? '评分已锁定' : '开始打分' }}
              </button>
            </td>
          </tr>
        </tbody>
      </table>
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

    <el-dialog v-model="dialog" title="评审打分" width="580px">
      <div v-if="current">
        <div class="member-row">
          <div class="av" style="background:var(--accent)">作</div>
          <div class="info">
            <b>{{ current.workTitle }}</b>
            <small>{{ current.teamName }} · 第 {{ current.workVersion || 1 }} 版</small>
          </div>
          <button v-if="current.fileName && current.hasFile" class="btn btn-sm btn-ghost" @click="downloadWork(current)">查看材料</button>
        </div>
        <div class="score-row">
          <div class="name">综合评分（0-100）</div>
          <input v-model.number="score" type="range" min="0" max="100">
          <div class="val">{{ score }}</div>
        </div>
        <div style="margin-top:14px">
          <label style="font-size:13px;color:var(--ink-2);display:block;margin-bottom:6px">评审意见</label>
          <el-input v-model="comment" type="textarea" :rows="4" maxlength="500" show-word-limit placeholder="请填写评审意见" />
          <div style="font-size:12px;color:var(--ink-3);margin-top:8px">提交后评分锁定，不能再次修改。</div>
        </div>
      </div>
      <template #footer>
        <el-button @click="dialog=false">取消</el-button>
        <el-button type="primary" :loading="submitting" @click="submit">提交评分</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, computed, onMounted } from 'vue'
import api from '../../api'
import { ElMessage } from 'element-plus'
import { fmtTime } from '../../utils/ui'

const list = ref([])
const page = ref(1)
const size = 20
const total = ref(0)
const dialog = ref(false)
const current = ref(null)
const score = ref(80)
const comment = ref('')
const submitting = ref(false)

const completed = computed(() => list.value.filter(item => item.status === 'COMPLETED').length)

onMounted(load)

async function load() {
  const { data } = await api.get('/review/my/page', { params: { page: page.value, size } })
  list.value = data.records || []
  total.value = data.total || 0
}

function openScore(task) {
  current.value = task
  score.value = task.score ?? 80
  comment.value = task.comment || ''
  dialog.value = true
}

async function submit() {
  if (!comment.value.trim()) return ElMessage.warning('请填写评审意见')
  if (score.value < 0 || score.value > 100) return ElMessage.warning('评分必须在 0 至 100 之间')
  submitting.value = true
  try {
    await api.post(`/review/${current.value.id}/submit`, { score: score.value, comment: comment.value })
    ElMessage.success('评分已提交并锁定')
    dialog.value = false
    await load()
  } finally {
    submitting.value = false
  }
}

async function downloadWork(task) {
  const response = await api.get(`/work/download/${task.teamId}`, { responseType: 'blob' })
  const url = URL.createObjectURL(response.data)
  const link = document.createElement('a')
  link.href = url
  link.download = task.fileName || '参赛作品'
  document.body.appendChild(link)
  link.click()
  link.remove()
  URL.revokeObjectURL(url)
}
</script>
