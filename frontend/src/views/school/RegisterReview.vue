<template>
  <div>
    <div class="panel" style="padding:14px 22px">
      <div class="review-tabs" style="display:flex;gap:22px;align-items:center">
        <div class="tab" :class="{ on: activeTab === 'recommend' }" @click="activeTab = 'recommend'">报名推荐</div>
        <div class="tab" :class="{ on: activeTab === 'assign' }" @click="activeTab = 'assign'">评审任务分配</div>
        <div class="tab" :class="{ on: activeTab === 'history' }" @click="activeTab = 'history'">分配记录</div>
        <div class="tab" :class="{ on: activeTab === 'award' }" @click="activeTab = 'award'">获奖登记</div>
        <button class="btn btn-sm btn-ghost" style="margin-left:auto" @click="loadAll">刷新数据</button>
      </div>
    </div>

    <div v-if="activeTab === 'recommend'" class="panel">
      <h3>学院通过队伍与校级推荐</h3>
      <p class="panel-tip">学院通过后，队伍须提交作品并完成全部专家评审，学校才能推荐；推荐后进入获奖登记。</p>
      <el-empty v-if="approvalTeams.length === 0" description="暂无处于评审或待推荐阶段的队伍" />
      <table v-else class="tbl">
        <thead>
        <tr>
          <th>队伍</th><th>竞赛</th><th>届次</th><th>学院</th>
          <th>队长</th><th>指导教师</th><th>申请时间</th><th>操作</th>
        </tr>
        </thead>
        <tbody>
        <tr v-for="team in approvalTeams" :key="team.id">
          <td><b>{{ team.teamName }}</b></td>
          <td>{{ team.competitionName || '未知竞赛' }}</td>
          <td>{{ team.editionName || '未知届次' }}</td>
          <td>{{ team.collegeName || '—' }}</td>
          <td>{{ team.leaderName }}</td>
          <td>{{ team.teacherName || '—' }}</td>
          <td>{{ fmtTime(team.createTime) }}</td>
          <td class="row-act">
            <template v-if="team.reviewCompleted">
              <button class="btn btn-sm btn-teal" @click="recommend(team, true)">推荐</button>
              <button v-if="!team.hasDownstream" class="btn btn-sm btn-red"
                      @click="recommend(team, false)">退回</button>
              <span v-else style="font-size:12px;color:var(--ink-3)" title="已产生作品、评审、获奖或经费数据">
                已有下游数据
              </span>
            </template>
            <span v-else style="font-size:12px;color:var(--ink-3)">
              {{ reviewProgressText(team) }}
            </span>
          </td>
        </tr>
        </tbody>
      </table>
    </div>

    <div v-if="activeTab === 'assign'" class="panel">
      <h3>评审任务分配</h3>
      <p class="panel-tip">学院审核通过的队伍（且已提交作品），可在此分配评审专家。</p>

      <el-empty v-if="unassignedWorks.length === 0" description="暂无待分配的作品（请确保学生已提交作品且学院已审核通过）" />

      <table v-else class="tbl">
        <thead>
        <tr>
          <th>作品名称</th>
          <th>参赛队伍</th>
          <th>文件</th>
          <th>版本</th>
          <th>评审进度</th>
          <th>提交时间</th>
          <th>操作</th>
        </tr>
        </thead>
        <tbody>
        <tr v-for="work in unassignedWorks" :key="work.teamId">
          <td><b>{{ work.workTitle }}</b></td>
          <td>{{ work.teamName }}</td>
          <td>{{ work.fileName }}</td>
          <td>第 {{ work.version }} 版</td>
          <td>
            <div>{{ work.assignedCount || 0 }} / {{ work.requiredCount || 1 }} 人已分配</div>
            <div style="font-size:12px;color:var(--ink-3)">
              已提交 {{ work.completedCount || 0 }} 人
              <span v-if="(work.assignedExpertNames || []).length">· {{ work.assignedExpertNames.join('、') }}</span>
            </div>
          </td>
          <td>{{ fmtTime(work.submitTime) }}</td>
          <td class="row-act">
            <!--  每一行直接选专家 -->
            <el-select
                v-model="work.selectedExpertId"
                placeholder="选择专家"
                size="small"
                style="width: 150px; margin-right: 8px;"
            >
              <el-option
                  v-for="expert in availableExperts(work)"
                  :key="expert.id"
                  :label="expert.realName"
                  :value="expert.id"
              />
            </el-select>
            <button
                class="btn btn-sm btn-teal"
                :disabled="!work.selectedExpertId"
                @click="assignReview(work)"
            >
              确认分配
            </button>
          </td>
        </tr>
        </tbody>
      </table>
    </div>

    <div v-if="activeTab === 'history'" class="panel">
      <h3>评审分配与处理记录</h3>
      <p class="panel-tip">每次分配都会保留分配人、分配时间、评审专家和后续处理状态，不会因为专家完成评分而消失。</p>
      <el-empty v-if="assignmentHistory.length === 0" description="暂无评审分配记录" />
      <table v-else class="tbl">
        <thead>
        <tr>
          <th>参赛队伍</th><th>竞赛 / 届次</th><th>评审专家</th>
          <th>分配人</th><th>分配时间</th><th>处理状态</th><th>评分 / 提交时间</th>
        </tr>
        </thead>
        <tbody>
        <tr v-for="record in assignmentHistory" :key="record.taskId">
          <td><b>{{ record.teamName }}</b><div style="font-size:12px;color:var(--ink-3)">{{ record.workTitle }}</div></td>
          <td>{{ record.competitionName }}<div style="font-size:12px;color:var(--ink-3)">{{ record.editionName }}</div></td>
          <td>{{ record.expertName }}</td>
          <td>{{ record.assignedByName }}</td>
          <td>{{ fmtTime(record.assignedAt) }}</td>
          <td><span class="badge" :class="assignmentStatus(record.status).cls">{{ assignmentStatus(record.status).text }}</span></td>
          <td>
            <span v-if="record.score != null">{{ record.score }} 分</span>
            <span v-else style="color:var(--ink-3)">尚未评分</span>
            <div v-if="record.submitTime" style="font-size:12px;color:var(--ink-3)">{{ fmtTime(record.submitTime) }}</div>
          </td>
        </tr>
        </tbody>
      </table>
    </div>

    <div v-if="activeTab === 'award'">
      <div class="panel">
        <div style="display: flex; justify-content: space-between; align-items: flex-start; margin-bottom: 12px; flex-wrap: wrap; gap: 12px;">
          <div>
            <h3>专家评分汇总与获奖登记</h3>
            <p class="panel-tip" style="margin: 0;">学校管理员结合排名和官方结果登记获奖。登记后进入学院初核、学校复核，学分由学生另行申请。</p>
          </div>

          <!-- 级联筛选区 -->
          <div style="display: flex; gap: 10px; align-items: center;">
            <el-select
                v-model="selectedCompId"
                placeholder="搜索或选择竞赛库"
                clearable
                filterable
                style="width: 240px"
                @change="handleCompChange"
            >
              <el-option v-for="comp in filterOptions" :key="comp.id" :label="comp.name" :value="comp.id" />
            </el-select>

            <el-select
                v-if="selectedCompId"
                v-model="selectedEditionId"
                placeholder="搜索或选择具体届次"
                clearable
                filterable
                style="width: 240px"
            >
              <el-option v-for="edition in availableEditions" :key="edition.id" :label="edition.name" :value="edition.id" />
            </el-select>
          </div>
        </div>

        <el-empty v-if="filteredScoreGroups.length === 0" description="暂无符合条件的队伍数据" />
        <div v-else>
          <section v-for="group in filteredScoreGroups" :key="group.key" class="score-group">
            <div class="score-group-head">
              <div>
                <b>{{ group.competitionName }}</b>
                <span class="badge" :class="levelBadgeClass(group.level)">{{ group.level || '未分级' }}</span>
                <div class="score-group-meta">{{ group.editionName }} · {{ group.rows.length }} 支队伍 · 按分数降序</div>
              </div>
            </div>
            <table class="tbl">
              <thead><tr><th>参赛队伍</th><th>平均分</th><th>评审进度</th><th>评分范围</th><th>获奖状态</th><th>操作</th></tr></thead>
              <tbody>
              <tr v-for="item in group.rows" :key="item.teamId">
                <td><b>{{ item.teamName }}</b></td>
                <td><strong style="color:var(--accent);font-size:16px">{{ item.score ?? '—' }}</strong></td>
                <td>{{ item.completedCount || 0 }} / {{ item.requiredCount || 1 }} 人已提交</td>
                <td>{{ item.minScore ?? '—' }} ~ {{ item.maxScore ?? '—' }}</td>
                <td><span class="badge" :class="awardStatusInfo(item.awardStatus).cls">{{ awardStatusInfo(item.awardStatus).text }}</span></td>
                <td class="row-act">
                  <button v-if="(!item.awardStatus || item.awardStatus === 'REJECTED') && item.reviewCompleted" class="btn btn-sm btn-teal" @click="openAwardDialog(item)">
                    {{ item.awardStatus === 'REJECTED' ? '重新登记' : '登记获奖' }}
                  </button>
                  <span v-else-if="!item.reviewCompleted" style="font-size:12px;color:var(--ink-3)">等待全部专家完成</span>
                  <span v-else-if="item.awardLevel" style="font-size:12px;color:var(--ink-3)">{{ item.awardLevel }}</span>
                </td>
              </tr>
              </tbody>
            </table>
          </section>
        </div>
      </div>

      <el-dialog v-model="awardDialog" title="登记获奖信息" width="560px">
        <div v-if="selectedScore" class="apply-card" style="margin-bottom:16px">
          <div class="row"><span class="k">竞赛</span><b>{{ selectedScore.competitionName }}</b></div>
          <div class="row"><span class="k">届次</span><b>{{ selectedScore.editionName }}</b></div>
          <div class="row"><span class="k">参赛队伍</span><b>{{ selectedScore.teamName }}</b></div>
          <div class="row"><span class="k">专家人数</span><b>{{ selectedScore.completedCount }} / {{ selectedScore.requiredCount }}</b></div>
          <div class="row"><span class="k">平均评分</span><b style="color:var(--accent)">{{ selectedScore.score }} 分</b></div>
          <div class="row"><span class="k">分数范围</span><b>{{ selectedScore.minScore }} ~ {{ selectedScore.maxScore }}</b></div>
        </div>
        <el-form label-width="90px">
          <el-form-item label="获奖级别" required>
            <el-select v-model="awardForm.levelPrefix" style="width:180px" @change="resetAwardRank">
              <el-option label="国家级" value="国家级" />
              <el-option label="省级" value="省级" />
              <el-option label="校级" value="校级" />
            </el-select>
          </el-form-item>
          <el-form-item label="获奖等级" required>
            <el-select v-model="awardForm.rank" style="width:180px">
              <el-option v-for="rank in awardRanks" :key="rank" :label="rank" :value="rank" />
            </el-select>
          </el-form-item>
          <el-form-item label="获奖证书" required>
            <el-upload :auto-upload="false" :limit="1" :on-change="onCertificateChange" :file-list="certificateFiles">
              <el-button size="small" type="primary" plain>选择证书</el-button>
            </el-upload>
            <span v-if="certificateFileName" style="margin-left:10px;font-size:12px;color:var(--ok)">{{ certificateFileName }} 已上传</span>
          </el-form-item>
        </el-form>
        <template #footer>
          <el-button @click="awardDialog=false">取消</el-button>
          <el-button type="primary" :disabled="!certificatePath || savingAward" @click="submitAward">
            {{ savingAward ? '提交中' : '登记并提交学院核验' }}
          </el-button>
        </template>
      </el-dialog>
    </div>
  </div>
</template>

<script setup>
import { ref, computed, onMounted } from 'vue'
import { useRoute } from 'vue-router'
import api from '../../api'
import { ElMessage, ElMessageBox } from 'element-plus'
import { auditStatus, fmtTime } from '../../utils/ui'

const route = useRoute()
//  默认进入分配页面
const activeTab = ref(['recommend', 'assign', 'history', 'award'].includes(route.query.tab)
  ? route.query.tab : 'recommend')

const experts = ref([])
const unassignedWorks = ref([])
const scoreboard = ref([])
const approvalTeams = ref([])
const assignmentHistory = ref([])

// 级联字典数据
const filterOptions = ref([])
const selectedCompId = ref('')
const selectedEditionId = ref('')

// 计算当前选中的竞赛下，有哪些届次
const availableEditions = computed(() => {
  if (!selectedCompId.value) return []
  const comp = filterOptions.value.find(c => c.id === selectedCompId.value)
  return comp ? comp.editions : []
})

// 切换竞赛时，清空已选届次
function handleCompChange() {
  selectedEditionId.value = ''
}

// 表单相关
const awardForm = ref({ teamId: null, levelPrefix: '校级', rank: '一等奖' })
const awardDialog = ref(false)
const certificateFiles = ref([])
const certificatePath = ref('')
const certificateFileName = ref('')
const savingAward = ref(false)
const selectedScore = computed(() => scoreboard.value.find(item => item.teamId === awardForm.value.teamId) || null)
const awardRanks = computed(() => {
  if (awardForm.value.levelPrefix === '国家级' || awardForm.value.levelPrefix === '省级') {
    return ['一等奖', '二等奖', '三等奖']
  }
  return ['一等奖', '二等奖']
})

// 核心过滤展示逻辑
const scoreGroups = computed(() => {
  const groups = new Map()
  for (const item of scoreboard.value) {
    const key = `${item.competitionId}-${item.editionId}`
    if (!groups.has(key)) {
      groups.set(key, {
        key, competitionId: item.competitionId, editionId: item.editionId,
        competitionName: item.competitionName, editionName: item.editionName,
        level: item.level, rows: []
      })
    }
    groups.get(key).rows.push(item)
  }
  return [...groups.values()]
      .sort((a, b) => a.competitionName.localeCompare(b.competitionName, 'zh-CN') || a.editionId - b.editionId)
      .map(group => ({
        ...group,
        rows: group.rows.sort((a, b) => Number(b.score) - Number(a.score))
      }))
})

const filteredScoreGroups = computed(() => {
  return scoreGroups.value.filter(g => {
    if (selectedCompId.value && g.competitionId !== selectedCompId.value) return false
    if (selectedEditionId.value && g.editionId !== selectedEditionId.value) return false
    return true
  })
})

// 页面初始化
onMounted(async () => {
  await loadAll()
  try {
    const { data } = await api.get('/credit/competition/filter-options')
    filterOptions.value = data
  } catch (e) {
    console.error("获取竞赛级联字典失败", e)
  }
})

async function loadAll() {
  const [expertResult, workResult, historyResult, scoreResult, approvedResult] = await Promise.all([
    api.get('/review/experts'),
    api.get('/review/unassigned'),
    api.get('/review/assignments'),
    api.get('/award/scoreboard'),
    api.get('/team/approved')
  ])

  experts.value = expertResult.data
  unassignedWorks.value = workResult.data
  assignmentHistory.value = historyResult.data || []
  approvalTeams.value = approvedResult.data || []

  unassignedWorks.value.forEach(w => {
    const available = availableExperts(w)
    if (!w.selectedExpertId || (w.assignedExpertIds || []).includes(w.selectedExpertId)) {
      w.selectedExpertId = available[0]?.id || null
    }
  })

  scoreboard.value = scoreResult.data
}

async function recommend(team, pass) {
  let reason = ''
  if (!pass) {
    const result = await ElMessageBox.prompt(
      `请输入退回【${team.teamName}】的原因`,
      '退回队伍',
      { inputPlaceholder: '退回原因', inputValidator: value => Boolean(value?.trim()) || '请填写原因' }
    )
    reason = result.value.trim()
  } else {
    await ElMessageBox.confirm(`确认推荐【${team.teamName}】吗？`, '校级推荐', { type: 'warning' })
  }
  await api.post(`/team/${team.id}/recommend`, { ok: String(pass), reason })
  ElMessage.success(pass ? '已推荐该队伍' : '已退回该队伍')
  await loadAll()
}

function reviewProgressText(team) {
  if (!team.hasWork) return '等待提交作品'
  const assigned = Number(team.reviewAssigned || 0)
  const required = Number(team.requiredReviewCount || 1)
  const completed = Number(team.completedReviewCount || 0)
  if (assigned < required) return `待分配评审 ${assigned}/${required}`
  return `专家评审中 ${completed}/${required}`
}

function assignmentStatus(status) {
  return {
    PENDING: { text: '待专家评分', cls: 'st-pending' },
    COMPLETED: { text: '已完成评分', cls: 'st-pass' },
    VOIDED: { text: '已作废', cls: 'st-info' }
  }[status] || { text: '状态更新中', cls: 'st-info' }
}

function availableExperts(work) {
  const assigned = new Set(work.assignedExpertIds || [])
  return experts.value.filter(expert => !assigned.has(expert.id))
}

async function assignReview(work) {
  await api.post('/review/assign', { teamId: work.teamId, expertId: work.selectedExpertId })
  ElMessage.success('评审任务已成功分配给该专家')
  loadAll()
}

async function onCertificateChange(file) {
  certificateFiles.value = [file]
  const formData = new FormData()
  formData.append('file', file.raw)
  const { data } = await api.post('/award/certificate', formData, {
    headers: { 'Content-Type': 'multipart/form-data' }
  })
  certificatePath.value = data.path
  certificateFileName.value = data.fileName
}

function openAwardDialog(item) {
  awardForm.value = {
    teamId: item.teamId,
    levelPrefix: ['国家级', '省级', '校级'].includes(item.level) ? item.level : '校级',
    rank: '一等奖'
  }
  certificatePath.value = ''
  certificateFileName.value = ''
  certificateFiles.value = []
  awardDialog.value = true
}

async function submitAward() {
  savingAward.value = true
  try {
    // 把级别和等级拼起来，比如拼成“国家级一等奖”
    const fullAwardLevel = `${awardForm.value.levelPrefix}${awardForm.value.rank}`

    await api.post('/award', {
      teamId: awardForm.value.teamId,
      awardLevel: fullAwardLevel, // 传拼接后的全称
      awardRank: awardForm.value.rank,
      certificatePath: certificatePath.value
    })
    ElMessage.success('获奖已登记，等待学院核验')
    awardDialog.value = false
    awardForm.value.teamId = null
    certificatePath.value = ''
    certificateFileName.value = ''
    certificateFiles.value = []
    await loadAll()
  } finally {
    savingAward.value = false
  }
}

function resetAwardRank() {
  awardForm.value.rank = awardRanks.value[0]
}

function awardStatusInfo(status) {
  if (!status) return { text: '未登记获奖', cls: 'st-info' }
  return auditStatus(status)
}

function levelBadgeClass(level) {
  return { 国家级: 'b-national', 省级: 'b-province', 校级: 'b-school' }[level] || 'b-school'
}
</script>
