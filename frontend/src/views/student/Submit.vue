<template>
  <div>
    <div class="panel">
      <h3>作品提交</h3>
      <p style="color:var(--ink-3);font-size:13px;margin-bottom:12px;">选择已通过审核的队伍，上传参赛作品材料。文件统一存储、按类型大小校验，覆盖提交自动记录新版本。</p>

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
            <!-- 🔥 新增：如果是被驳回的状态，优先显示红色的打回提示 -->
            <span v-if="t.team.status === 'REJECTED'" class="badge st-reject" style="background:#FEF0F0;color:#F56C6C;border:1px solid #F56C6C;">
                已被驳回：{{ t.team.rejectReason || '请修改后重新提交' }}
              </span>
            <span v-else-if="t.reviewStatus === 'COMPLETED'" class="badge st-pass">评审完成 · {{ t.reviewScore }} 分</span>
            <span v-else-if="t.reviewStatus === 'PENDING'" class="badge st-pending">待专家评分</span>
            <span v-else-if="t.hasReview" class="badge st-info">评审处理中</span>
            <span v-else class="badge st-info">未提交评审</span>
          </td>
          <td class="row-act">
            <!-- 🔥 修改：如果被驳回，或者没进评审，都可以上传/重新上传 -->
            <button v-if="!t.hasReview || t.team.status === 'REJECTED'" class="btn btn-sm" :class="t.workTitle ? 'btn-ghost' : 'btn-teal'" @click="openWork(t.team.id)">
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
  // 🔥 核心修改：把 REJECTED 加进来，让被驳回的队伍也能显示在列表里！
  approvedTeams.value = data.filter(t => ['APPROVED', 'RECOMMENDED', 'REJECTED'].includes(t.team.status))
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
  ElMessage.success('作品提交成功，已重新进入审核/评审流程')
  dialog.value = false

  // 刷新数据
  loadData()
}
</script>