<template>
  <div>
    <div class="panel" style="display:flex;justify-content:space-between;align-items:center;padding:14px 22px;">
      <h3 style="margin:0">我的队伍</h3>
      <button class="btn btn-primary" @click="openCreate">+ 创建队伍</button>
    </div>

    <div v-if="invitations.length" class="panel">
      <h3>待处理组队邀请（{{ invitations.length }}）</h3>
      <div v-for="invite in invitations" :key="invite.teamId" class="member-row">
        <div class="av" style="background:var(--accent)">邀</div>
        <div class="info">
          <b>{{ invite.teamName }}</b>
          <small>{{ invite.competitionName }} · {{ invite.editionName }}</small>
          <small>队长：{{ invite.leaderName }} · 当前有效成员 {{ invite.memberCount }} 人</small>
        </div>
        <div class="row-act">
          <button class="btn btn-sm btn-teal" @click="respondInvite(invite, true)">接受</button>
          <button class="btn btn-sm btn-red" @click="respondInvite(invite, false)">拒绝</button>
        </div>
      </div>
    </div>

    <div v-if="list.length === 0" class="empty" style="padding:50px 0;">
      <p style="margin-bottom:14px">还没有参加任何队伍</p>
      <button class="btn btn-primary" @click="openCreate">立即创建队伍</button>
    </div>

    <div v-for="item in list" :key="item.team.id" class="cc" style="cursor:default">
      <div class="cc-tag" style="background:#1E4078"></div>
      <div class="cc-main">
        <div class="cc-title">{{ item.team.teamName }}
          <span class="badge" :class="stCls(item.team.status).cls">{{ stCls(item.team.status).text }}</span>
          <span v-if="item.roleInTeam === 'LEADER'" class="badge st-info">队长</span>
          <span v-if="item.reviewCompleted" class="badge st-pass">全部专家评审完成</span>
          <span v-else-if="item.reviewAssigned > 0" class="badge st-pending">
            专家评审 {{ item.completedReviewCount }}/{{ item.requiredReviewCount }}
          </span>
        </div>
        <div class="cc-meta">
          <span>队员 {{ item.memberCount }} 人</span>
          <span v-if="item.pendingInviteCount > 0">待确认 {{ item.pendingInviteCount }} 人</span>
          <span>指导教师：{{ item.teacherName || '未指定' }}</span>
          <span>📁 作品：{{ item.workTitle || '未提交' }}</span>
        </div>
        <div v-if="item.team.status === 'REJECTED'" style="margin-top:8px;padding:8px 12px;background:#FBE2E2;border-radius:6px;font-size:12.5px;color:var(--danger);">
          驳回原因：{{ item.team.rejectReason }}
        </div>
      </div>
      <div class="cc-side" style="display:flex;gap:8px;flex-direction:column;align-items:flex-end;">
        <button class="btn btn-sm btn-ghost" @click="viewDetail(item.team.id)">详情</button>
        <button v-if="item.roleInTeam === 'LEADER' && canEditTeam(item.team.status)" class="btn btn-sm btn-primary" @click="openEdit(item)">
          {{ item.team.status === 'REJECTED' ? '修改重提' : '编辑报名' }}
        </button>
        <button v-if="item.roleInTeam === 'LEADER' && canCancelTeam(item.team.status)" class="btn btn-sm btn-red" @click="cancelTeam(item)">
          退赛
        </button>
        <button v-if="canSubmitWork(item.team.status) && !item.hasReview" class="btn btn-sm btn-teal" @click="openWork(item.team.id)">{{ item.workTitle ? '更新作品' : '提交作品' }}</button>

      </div>
    </div>

    <!-- 创建队伍弹窗 -->
    <el-dialog v-model="createDialog" :title="editTeamId ? '修改并重新提交报名' : '创建队伍 / 报名'" width="640px">
      <el-form label-width="90px">
        <el-form-item label="选择竞赛" required>
          <el-select v-model="createForm.editionId" placeholder="选择要参加的竞赛届次" style="width:100%;" @change="onEditionChange">
            <el-option v-for="e in editions" :key="e.editionId" :label="editionOptionLabel(e)" :value="e.editionId" />
          </el-select>
        </el-form-item>
        <el-form-item :label="isIndividualEdition ? '报名名称' : '队伍名称'" required>
          <el-input v-model="createForm.teamName" placeholder="给队伍起个名字" />
        </el-form-item>
        <el-form-item label="指导教师" required>
          <el-select v-model="createForm.teacherId" filterable placeholder="请选择指导教师" style="width:100%;">
            <el-option v-for="t in teacherResults" :key="t.id" :label="t.realName + '（' + t.username + '）'" :value="t.id" />
          </el-select>
          <div style="font-size:12px;color:var(--ink-3);margin-top:4px">已加载全部可选教师，可输入姓名或工号筛选</div>
        </el-form-item>
        <el-form-item v-if="selectedEdition && selectedEdition.isTeam === 0" label="参赛形式">
          <div style="font-size:13px;color:var(--ink-2);">个人赛，无需邀请队友</div>
        </el-form-item>
        <el-form-item v-else label="邀请队友">
          <div style="width:100%;">
            <el-input v-model="studentKw" placeholder="输入学号或姓名搜索并勾选" @input="searchStudent" />
            <div v-if="studentResults.length" style="margin-top:8px;border:1px solid var(--line);border-radius:8px;padding:10px;max-height:180px;overflow:auto;">
              <el-checkbox v-for="s in studentResults" :key="s.id" :value="s.id" v-model="createForm.memberIds" style="display:block;margin:4px 0;">
                {{ s.realName }}（{{ s.username }}）
              </el-checkbox>
            </div>
            <div v-else style="color:var(--ink-3);font-size:12.5px;margin-top:6px;">搜索后可勾选同学院同学加入队伍</div>
            <div v-if="selectedEdition && selectedEdition.isTeam !== 0" style="font-size:12px;color:var(--ink-3);margin-top:6px;">
              人数要求：{{ selectedEdition.minTeamSize || 1 }} 至 {{ selectedEdition.maxTeamSize || 3 }} 人。提交后成员需接受邀请。
            </div>
          </div>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="createDialog=false">取消</el-button>
        <el-button type="primary" @click="submitCreate">{{ editTeamId ? '保存并重新组队' : '发送邀请并报名' }}</el-button>
      </template>
    </el-dialog>

    <!-- 队伍详情弹窗 -->
    <el-dialog v-model="detailDialog" title="队伍详情" width="680px">
      <div v-if="detail.team">
        <div style="display:flex;align-items:center;gap:10px;margin-bottom:4px;">
          <b style="font-size:16px;color:#16283C;">{{ detail.team.teamName }}</b>
          <span class="badge" :class="stCls(detail.team.status).cls">{{ stCls(detail.team.status).text }}</span>
        </div>
        <p style="color:var(--ink-3);font-size:13px;margin-bottom:14px;">
          指导教师：{{ detail.teacher ? detail.teacher.realName : '未指定' }}
        </p>

        <h4 style="color:#16283C;margin-bottom:8px;">队员列表（{{ detail.members.length }} 人）</h4>
        <div v-for="m in detail.members" :key="m.userId" class="member-row">
          <div class="av" :style="m.roleInTeam === 'LEADER' ? 'background:var(--accent)' : ''">{{ (m.realName || '?').charAt(0) }}</div>
          <div class="info">
            <b>
              第 {{ m.memberRank }} 位 · {{ m.realName }}
              <span v-if="m.roleInTeam === 'LEADER'" class="badge st-info">队长</span>
              <span class="badge" :class="m.status === 'ACCEPTED' ? 'st-pass' : 'st-pending'">{{ m.status === 'ACCEPTED' ? '已确认' : '待确认' }}</span>
            </b>
            <small>{{ m.username }}</small>
          </div>
          <div v-if="isLeader && canEditTeam(detail.team.status)" class="row-act">
            <button v-if="m.status === 'ACCEPTED' && m.memberRank > 1" class="btn btn-sm btn-ghost" @click="moveMember(m, -1)">上移</button>
            <button v-if="m.status === 'ACCEPTED' && m.memberRank < acceptedMembers.length" class="btn btn-sm btn-ghost" @click="moveMember(m, 1)">下移</button>
            <button v-if="m.roleInTeam !== 'LEADER'" class="btn btn-sm btn-red" @click="removeMember(m.userId)">移除</button>
          </div>
        </div>

        <div v-if="isLeader && canEditTeam(detail.team.status) && detail.edition?.isTeam !== 0" style="margin-top:12px;display:flex;gap:8px;align-items:center;">
          <el-input v-model="addKw" placeholder="输入学号搜索并发送邀请" style="width:200px;" @input="searchAdd" />
          <el-select v-model="newMemberId" placeholder="选择队员" style="width:180px;">
            <el-option v-for="s in addResults" :key="s.id" :label="s.realName + '（' + s.username + '）'" :value="s.id" />
          </el-select>
          <button class="btn btn-sm btn-teal" :disabled="!newMemberId" @click="addMember">发送邀请</button>
        </div>

        <div v-if="detail.work" style="margin-top:16px;padding:12px 14px;background:#F4F6F9;border-radius:8px;">
          <div style="font-size:12.5px;color:var(--ink-3);">已提交作品 · v{{ detail.work.version }}</div>
          <div style="font-weight:600;color:#16283C;">{{ detail.work.workTitle }}</div>
          <div style="font-size:12px;color:var(--ink-3);">文件：{{ detail.work.fileName }} ｜ {{ fmtTime(detail.work.submitTime) }}</div>
        </div>
        <div v-if="workVersions.length" style="margin-top:16px;">
          <h4 style="color:#16283C;margin-bottom:8px;">作品版本记录</h4>
          <table class="tbl">
            <thead><tr><th>版本</th><th>标题</th><th>文件</th><th>状态</th><th>提交时间</th><th>操作</th></tr></thead>
            <tbody>
            <tr v-for="version in workVersions" :key="version.id">
              <td>v{{ version.versionNo }}</td>
              <td>{{ version.workTitle }}</td>
              <td>{{ version.fileName }}</td>
              <td><span class="badge" :class="version.status === 'CURRENT' ? 'st-pass' : 'st-info'">{{ version.status === 'CURRENT' ? '当前版本' : '历史版本' }}</span></td>
              <td>{{ fmtTime(version.submittedAt) }}</td>
              <td><button class="btn btn-sm btn-ghost" @click="downloadVersion(version)">下载</button></td>
            </tr>
            </tbody>
          </table>
        </div>
        <div v-if="detail.review" style="margin-top:12px;padding:12px 14px;border:1px solid var(--line);border-radius:8px;">
          <div style="font-weight:600;color:#16283C;margin-bottom:6px;">
            专家评审：{{ detail.reviewCompleted ? '已全部完成' : '进行中' }}
          </div>
          <template v-if="detail.review.status === 'COMPLETED'">
            <div v-if="detail.review.score != null" style="color:var(--accent);font-weight:700;font-size:18px;">
              平均 {{ detail.review.score }} 分
            </div>
            <div style="font-size:12px;color:var(--ink-3);margin-top:6px;">
              {{ detail.team.status === 'RECOMMENDED' ? '学校已推荐，等待获奖登记' : '全部专家评审完成，等待学校推荐' }}
            </div>
          </template>
          <div v-else style="font-size:12px;color:var(--ink-3);">
            已完成 {{ detail.completedReviewCount }}/{{ detail.requiredReviewCount }} 位专家评分
          </div>
        </div>
      </div>
      <template #footer>
        <el-button @click="detailDialog=false">关闭</el-button>
        <el-button v-if="detail.team && canSubmitWork(detail.team.status) && !detail.reviewSubmitted" type="primary" @click="openWork(detail.team.id)">
          {{ detail.work ? '更新作品' : '提交作品' }}
        </el-button>
      </template>
    </el-dialog>

    <!-- 作品上传弹窗 -->
    <el-dialog v-model="workDialog" title="提交作品" width="500px">
      <el-form label-width="90px">
        <el-form-item label="作品标题">
          <el-input v-model="workTitle" placeholder="输入作品标题" />
        </el-form-item>
        <el-form-item label="作品文件">
          <el-upload :auto-upload="false" :limit="1" :on-change="onFileChange" :file-list="fileList">
            <el-button size="small" type="primary" plain>选择文件</el-button>
          </el-upload>
          <div style="font-size:12px;color:var(--ink-3);margin-top:4px;">支持 zip / pdf / doc / ppt，最大 100MB</div>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="workDialog=false">取消</el-button>
        <el-button type="primary" @click="submitWork">提交</el-button>
      </template>
    </el-dialog>

  </div>
</template>

<script setup>
import { ref, computed, onMounted } from 'vue'
import { useRoute } from 'vue-router'
import api, { downloadAuthenticatedFile } from '../../api'
import { ElMessage, ElMessageBox } from 'element-plus'
import { teamStatus, fmtTime } from '../../utils/ui'

const user = JSON.parse(localStorage.getItem('user') || '{}')
const route = useRoute()
const list = ref([])
const invitations = ref([])
const editions = ref([])

const createDialog = ref(false)
const editTeamId = ref(null)
const createForm = ref({ editionId: null, teamName: '', teacherId: null, memberIds: [] })
const teacherResults = ref([])
const studentKw = ref('')
const studentResults = ref([])

const detailDialog = ref(false)
const detail = ref({ team: {}, members: [], teacher: null, work: null })
const workVersions = ref([])
const addKw = ref('')
const addResults = ref([])
const newMemberId = ref(null)

const workDialog = ref(false)
const workTitle = ref('')
const selectedFile = ref(null)
const fileList = ref([])
const currentTeamId = ref(null)

const isLeader = computed(() => detail.value.members.some(m => m.userId === Number(user.id) && m.roleInTeam === 'LEADER'))
const acceptedMembers = computed(() => detail.value.members
    .filter(m => m.status === 'ACCEPTED')
    .sort((a, b) => Number(a.memberRank) - Number(b.memberRank)))
const selectedEdition = computed(() => editions.value.find(item => item.editionId === createForm.value.editionId) || null)
const isIndividualEdition = computed(() => selectedEdition.value?.isTeam === 0)

onMounted(load)
async function load() {
  const [teamResult, inviteResult] = await Promise.all([
    api.get('/team/my'),
    api.get('/team/invitations')
  ])
  list.value = teamResult.data || []
  invitations.value = inviteResult.data || []
}
function stCls(s) { return teamStatus(s) }

async function openCreate() {
  createDialog.value = true
  editTeamId.value = null
  createForm.value = { editionId: null, teamName: '', teacherId: null, memberIds: [] }
  studentKw.value = ''
  teacherResults.value = []; studentResults.value = []
  const { data } = await api.get('/competition/open')
  editions.value = data.map(c => ({
    ...c,
    editionName: `${c.name} · ${c.editionName || c.year + '届'}`
  }))
  if (route.query.editionId) createForm.value.editionId = Number(route.query.editionId)
  await loadTeachers()
  onEditionChange()
}

async function openEdit(item) {
  const detailResult = await api.get(`/team/${item.team.id}`)
  const current = detailResult.data
  const edition = current.edition
  if (!edition || !['REGISTERING'].includes(edition.status)) {
    return ElMessage.warning('该届次已不在报名期，无法修改重提')
  }

  editTeamId.value = current.team.id
  editions.value = [{
    editionId: edition.id,
    editionName: `${current.competition?.name || '竞赛'} · ${edition.editionName || edition.year + '届'}`,
    isTeam: edition.isTeam,
    minTeamSize: edition.minTeamSize,
    maxTeamSize: edition.maxTeamSize
  }]
  createForm.value = {
    editionId: current.team.editionId,
    teamName: current.team.teamName,
    teacherId: current.team.teacherId,
    memberIds: current.members
        .filter(member => member.roleInTeam !== 'LEADER' && ['PENDING', 'ACCEPTED'].includes(member.status))
        .map(member => member.userId)
  }
  studentKw.value = ''
  studentResults.value = []
  await loadTeachers()
  createDialog.value = true
}

function onEditionChange() {
  createForm.value.memberIds = []
  studentResults.value = []
  if (isIndividualEdition.value && !createForm.value.teamName) {
    createForm.value.teamName = `${user.realName || '学生'}个人报名`
  }
  if (!selectedEdition.value || selectedEdition.value.isTeam !== 0) searchStudent(true)
}

function editionOptionLabel(edition) {
  return `${edition.editionName} · ${edition.isTeam === 0 ? '个人赛' : '团队赛'}`
}

async function loadTeachers() {
  const { data } = await api.get('/team/search-teacher')
  teacherResults.value = data
}
async function searchStudent(loadAll = false) {
  if (!studentKw.value.trim() && !loadAll) { studentResults.value = []; return }
  const { data } = await api.get('/team/search-student', { params: {
    keyword: studentKw.value.trim(),
    editionId: createForm.value.editionId || undefined
  } })
  studentResults.value = data
}

async function submitCreate() {
  if (!createForm.value.editionId) return ElMessage.warning('请选择竞赛届次')
  if (!createForm.value.teamName.trim()) {
    return ElMessage.warning(isIndividualEdition.value ? '请填写报名名称' : '请填写队伍名称')
  }
  if (!createForm.value.teacherId) return ElMessage.warning('请选择指导教师')
  if (editTeamId.value) {
    await api.put(`/team/${editTeamId.value}`, createForm.value)
    ElMessage.success('报名信息已更新，将按成员确认情况重新流转')
  } else {
    await api.post('/team', createForm.value)
    ElMessage.success('队伍已创建，成员确认且人数达到要求后将通知指导教师')
  }
  createDialog.value = false
  load()
}

async function respondInvite(invite, accept) {
  let reason = ''
  if (!accept) {
    try {
      const result = await ElMessageBox.prompt('可填写拒绝原因', '拒绝组队邀请', {
        inputPlaceholder: '可选'
      })
      reason = result.value || ''
    } catch (e) {
      return
    }
  }
  await api.post(`/team/${invite.teamId}/invitation`, { accept, reason })
  ElMessage.success(accept ? '已接受组队邀请' : '已拒绝组队邀请')
  load()
}

async function viewDetail(id) {
  const [detailResult, versionResult] = await Promise.all([
    api.get(`/team/${id}`),
    api.get(`/work/${id}/versions`)
  ])
  detail.value = detailResult.data
  workVersions.value = versionResult.data || []
  detailDialog.value = true
}

async function downloadVersion(version) {
  await downloadAuthenticatedFile(
      `/work/version/${version.id}/download`,
      version.fileName || `作品-v${version.versionNo}`
  )
}

async function searchAdd() {
  if (!addKw.value.trim()) { addResults.value = []; return }
  const { data } = await api.get('/team/search-student', { params: {
    keyword: addKw.value.trim(),
    editionId: detail.value.team.editionId
  } })
  addResults.value = data
}
async function addMember() {
  if (!newMemberId.value) return
  await api.post(`/team/${detail.value.team.id}/add-member`, { userId: newMemberId.value })
  ElMessage.success('组队邀请已发送')
  newMemberId.value = null; addKw.value = ''
  viewDetail(detail.value.team.id)
}
async function removeMember(userId) {
  await api.delete(`/team/${detail.value.team.id}/remove-member/${userId}`)
  ElMessage.success('已移除队员')
  viewDetail(detail.value.team.id)
  load()
}

async function moveMember(member, direction) {
  const ordered = acceptedMembers.value.map(item => item.userId)
  const index = ordered.indexOf(member.userId)
  const target = index + direction
  if (index < 0 || target < 0 || target >= ordered.length) return
  ;[ordered[index], ordered[target]] = [ordered[target], ordered[index]]
  await api.put(`/team/${detail.value.team.id}/member-order`, { userIds: ordered })
  ElMessage.success('成员排名已更新')
  await viewDetail(detail.value.team.id)
  load()
}

function canEditTeam(status) {
  return ['PENDING_MEMBER', 'PENDING_TEACHER', 'REJECTED'].includes(status)
}

function canCancelTeam(status) {
  return ['PENDING_MEMBER', 'PENDING_TEACHER', 'PENDING_COLLEGE', 'REJECTED'].includes(status)
}

async function cancelTeam(item) {
  try {
    await ElMessageBox.confirm(`确定退出【${item.team.teamName}】吗？退赛后需要重新组队。`, '退出比赛', {
      type: 'warning'
    })
  } catch (e) {
    return
  }
  await api.post(`/team/${item.team.id}/cancel`)
  ElMessage.success('已退赛')
  load()
}

function openWork(teamId) {
  currentTeamId.value = teamId
  workTitle.value = ''
  selectedFile.value = null
  fileList.value = []
  workDialog.value = true
}
function canSubmitWork(status) {
  return status === 'APPROVED'
}
function onFileChange(file) {
  selectedFile.value = file.raw
}
async function submitWork() {
  if (!selectedFile.value) return ElMessage.warning('请选择文件')
  const fd = new FormData()
  fd.append('file', selectedFile.value)
  fd.append('teamId', currentTeamId.value)
  fd.append('workTitle', workTitle.value || '未命名作品')
  await api.post('/work/upload', fd, { headers: { 'Content-Type': 'multipart/form-data' } })
  ElMessage.success('作品提交成功，等待学校分配评审专家')
  workDialog.value = false
  detailDialog.value = false
  load()
}
</script>
