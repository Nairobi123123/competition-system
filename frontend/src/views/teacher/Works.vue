<template>
  <div>
    <div class="panel">
      <h3>作品提交进度（所指导队伍）</h3>
      <el-empty v-if="list.length === 0" description="暂无指导队伍" />
      <table class="tbl" v-else>
        <thead><tr><th>队伍</th><th>作品标题</th><th>提交时间</th><th>版本</th><th>状态</th><th>操作</th></tr></thead>
        <tbody>
          <tr v-for="w in list" :key="w.teamId">
            <td><b>{{ w.teamName }}</b></td>
            <td>{{ w.workTitle || '未提交' }}</td>
            <td>{{ fmtTime(w.submitTime) || '—' }}</td>
            <td>{{ w.version || '—' }}</td>
            <td>
              <span class="badge" :class="w.workTitle ? 'st-pass' : 'st-pending'">{{ w.workTitle ? '已提交' : '待上传' }}</span>
            </td>
            <td class="row-act">
              <button v-if="w.hasFile" class="btn btn-sm btn-ghost" @click="downloadWork(w)">查看材料</button>
              <span v-else style="color:var(--ink-3)">暂无文件</span>
            </td>
          </tr>
        </tbody>
      </table>
    </div>
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import api from '../../api'
import { fmtTime } from '../../utils/ui'

const list = ref([])
onMounted(async () => {
  const { data } = await api.get('/teacher/works')
  list.value = data
})

async function downloadWork(work) {
  const response = await api.get(`/work/download/${work.teamId}`, { responseType: 'blob' })
  const url = URL.createObjectURL(response.data)
  const link = document.createElement('a')
  link.href = url
  link.download = work.workTitle || '参赛作品'
  document.body.appendChild(link)
  link.click()
  link.remove()
  URL.revokeObjectURL(url)
}
</script>
