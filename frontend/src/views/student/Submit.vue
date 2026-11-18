<template>
  <div>
    <div class="panel">
      <h3>作品提交</h3>
      <p style="color:var(--ink-3);font-size:13px;margin-bottom:12px;">选择已通过审核的队伍，上传参赛作品材料。每次提交都会保留历史版本，旧文件不会被覆盖删除。</p>

      <el-empty v-if="approvedTeams.length === 0" description="暂无已通过审核的队伍，先去创建队伍报名吧" />

      <table class="tbl" v-else>
        <thead><tr><th>队伍名称</th><th>作品标题</th><th>提交时间</th><th>版本</th><th>审核/评审状态</th><th>操作</th></tr></thead>
        <tbody>
        <tr v-for="t in approvedTeams" :key="t.team.id">
          <td><b>{{ t.team.teamName }}</b></td>
          <td>{{ t.workTitle || '未提交' }}</td>
          <td>{{ fmtTime(t.workSubmitTime) || '—' }}</td>
          <td>{{ t.workVersion || '—' }}</td>
          <td>
            <span v-if="t.reviewCompleted" class="badge st-pass">
              全部专家完成{{ t.reviewScore != null ? ` · 平均 ${t.reviewScore} 分` : '' }}
            </span>
            <span v-else-if="t.reviewAssigned > 0" class="badge st-pending">
              专家评审 {{ t.completedReviewCount }}/{{ t.requiredReviewCount }}
            </span>
            <span v-else-if="t.hasFile" class="badge st-info">作品待分配评审</span>
            <span v-else class="badge st-info">作品待提交</span>
          </td>
          <td class="row-act">
            <button v-if="t.reviewAssigned === 0" class="btn btn-sm" :class="t.workTitle ? 'btn-ghost' : 'btn-teal'" @click="openWork(t.team.id)">
              {{ t.workTitle ? '重新上传修改' : '上传材料' }}
            </button>
          </td>
        </tr>
        </tbody>
      </table>
    </div>

    <el-dialog v-model="dialog" title="上传作品" width="500px">
      <el-form label-width="90px">
        <el-form-item label="作品标题"><el-input v-model="title" placeholder="输入作品标题" /></el-form-item>
        <el-form-item label="文件">
          <el-upload :auto-upload="false" :limit="1" :on-change="onFile" :file-list="files">
            <el-button size="small" type="primary" plain>选择文件</el-button>
          </el-upload>
          <div style="font-size:12px;color:var(--ink-3);margin-top:4px;">支持 zip / pdf / doc / ppt，最大 100MB</div>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialog=false">取消</el-button>
        <el-button type="primary" @click="submit">提交</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import api from '../../api'
import { ElMessage } from 'element-plus'
import { fmtTime } from '../../utils/ui'

const approvedTeams = ref([])
const dialog = ref(false)
const title = ref('')
const file = ref(null)
const files = ref([])
const currentTeam = ref(null)

// 提取加载数据的函数，方便复用
const loadData = async () => {
  const { data } = await api.get('/team/my')
  approvedTeams.value = data.filter(t => t.team.status === 'APPROVED')
}

onMounted(() => {
  loadData()
})

function openWork(teamId) {
  currentTeam.value = teamId
  title.value = ''; file.value = null; files.value = []
  dialog.value = true
}

function onFile(f) { file.value = f.raw }

async function submit() {
  if (!file.value) return ElMessage.warning('请选择文件')
  const fd = new FormData()
  fd.append('file', file.value)
  fd.append('teamId', currentTeam.value)
  fd.append('workTitle', title.value || '未命名作品')

  await api.post('/work/upload', fd, { headers: { 'Content-Type': 'multipart/form-data' } })
  ElMessage.success('作品提交成功，已生成新的历史版本')
  dialog.value = false

  // 刷新数据
  loadData()
}
</script>
