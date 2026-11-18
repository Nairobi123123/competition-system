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
            <td>{{ w.version ? `v${w.version}` : '—' }}<span v-if="w.versionCount > 1" style="color:var(--ink-3)"> / 共 {{ w.versionCount }} 版</span></td>
            <td>
              <span class="badge" :class="teamStatus(w.teamStatus).cls">{{ teamStatus(w.teamStatus).text }}</span>
              <div v-if="w.rejectReason" style="color:var(--danger);font-size:12px;margin-top:5px">
                {{ w.rejectReason }}
              </div>
              <div v-else style="color:var(--ink-3);font-size:12px;margin-top:5px">
                {{ w.hasFile ? '作品已提交' : '作品待上传' }}
              </div>
            </td>
            <td class="row-act">
              <button v-if="w.hasFile" class="btn btn-sm btn-ghost" @click="downloadWork(w)">查看材料</button>
              <button v-if="w.versionCount" class="btn btn-sm btn-ghost" @click="openVersions(w)">版本记录</button>
              <span v-else style="color:var(--ink-3)">暂无文件</span>
            </td>
          </tr>
        </tbody>
      </table>
    </div>

    <el-dialog v-model="versionDialog" :title="`${currentTeamName} - 作品版本`" width="760px">
      <el-empty v-if="versionList.length === 0" description="暂无版本记录" />
      <table v-else class="tbl">
        <thead><tr><th>版本</th><th>作品标题</th><th>文件</th><th>状态</th><th>提交时间</th><th>操作</th></tr></thead>
        <tbody>
        <tr v-for="version in versionList" :key="version.id">
          <td>v{{ version.versionNo }}</td>
          <td>{{ version.workTitle }}</td>
          <td>{{ version.fileName }}</td>
          <td><span class="badge" :class="version.status === 'CURRENT' ? 'st-pass' : 'st-info'">{{ version.status === 'CURRENT' ? '当前版本' : '历史版本' }}</span></td>
          <td>{{ fmtTime(version.submittedAt) }}</td>
          <td><button class="btn btn-sm btn-ghost" @click="downloadVersion(version)">下载</button></td>
        </tr>
        </tbody>
      </table>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import api, { downloadAuthenticatedFile } from '../../api'
import { fmtTime, teamStatus } from '../../utils/ui'

const list = ref([])
const versionDialog = ref(false)
const versionList = ref([])
const currentTeamName = ref('')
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

async function openVersions(work) {
  const { data } = await api.get(`/work/${work.teamId}/versions`)
  currentTeamName.value = work.teamName
  versionList.value = data || []
  versionDialog.value = true
}

async function downloadVersion(version) {
  await downloadAuthenticatedFile(
      `/work/version/${version.id}/download`,
      version.fileName || `作品-v${version.versionNo}`
  )
}
</script>
