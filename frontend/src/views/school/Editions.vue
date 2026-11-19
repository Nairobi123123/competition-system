<template>
  <div>
    <div class="panel" style="display:flex;justify-content:space-between;align-items:center;padding:14px 22px;">
      <h3 style="margin:0">竞赛届次与通知</h3>
      <div style="display:flex;align-items:center;gap:10px">
        <span v-if="selectedCompetitionId" style="font-size:12.5px;color:var(--ink-3)">
          仅显示 {{ compName(selectedCompetitionId) }} 的届次
        </span>
        <button v-if="selectedCompetitionId" class="btn btn-sm btn-ghost" @click="clearCompetitionFilter">查看全部</button>
        <button class="btn btn-primary" @click="openEdition">+ 新建届次</button>
      </div>
    </div>

    <div class="panel" style="padding:0">
      <el-empty v-if="filteredEditions.length === 0"
                :description="selectedCompetitionId ? '该竞赛还没有届次，请点击“新建届次”配置时间、人数和预算' : '暂无竞赛届次'" />
      <table v-else class="tbl">
        <thead><tr><th>竞赛</th><th>届次</th><th>报名时间</th><th>状态</th><th>操作</th></tr></thead>
        <tbody>
          <tr v-for="e in filteredEditions" :key="e.id">
            <td><b>{{ compName(e.competitionId) }}</b></td>
            <td>
              {{ e.year }} 届
              <div style="font-size:12px;color:var(--ink-3)">{{ e.isTeam === 0 ? '个人赛' : `团队赛 · ${e.minTeamSize || 1} 至 ${e.maxTeamSize || 3} 人` }}</div>
              <div style="font-size:12px;color:var(--ink-3)">每份作品分配 {{ e.reviewExpertCount || 1 }} 名评审专家</div>
            </td>
            <td>{{ fmtTime(e.registerStart) }} ~ {{ fmtTime(e.registerEnd) }}</td>
            <td><span class="badge" :class="edCls(e.status).cls">{{ edCls(e.status).text }}</span></td>
            <td class="row-act">
              <button class="btn btn-sm btn-ghost" @click="publishNotice(e)">发布通知</button>
              <button class="btn btn-sm btn-ghost" @click="editEdition(e)">编辑</button>
              <button class="btn btn-sm btn-ghost" @click="openRules(e)">资格与名额</button>
            </td>
          </tr>
        </tbody>
      </table>
    </div>

    <div class="panel">
      <h3>已发布通知</h3>
      <el-empty v-if="notices.length === 0" description="暂无通知" />
      <div v-for="n in notices" :key="n.id" class="member-row">
        <div class="av" style="background:var(--accent)">通</div>
        <div class="info"><b>{{ n.title }}</b><small>{{ n.content }}</small></div>
        <span style="color:var(--ink-3);font-size:12px;flex-shrink:0;">{{ fmtTime(n.createTime) }}</span>
      </div>
      <div style="margin-top:12px;"><button class="btn btn-teal" @click="openNotice">+ 发布新通知</button></div>
    </div>

    <el-dialog v-model="edDialog" title="新建/编辑届次" width="520px">
      <el-form label-width="90px">
        <el-form-item label="所属竞赛" required>
          <el-select v-model="edForm.competitionId" style="width:100%">
            <el-option v-for="c in comps" :key="c.id" :label="c.name" :value="c.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="届次年"><el-input v-model="edForm.year" placeholder="如 2026" /></el-form-item>
        <el-form-item label="届次名称"><el-input v-model="edForm.editionName" placeholder="如 2026校程序设计竞赛" /></el-form-item>
        <el-form-item label="报名开始"><el-date-picker v-model="edForm.registerStart" type="datetime" style="width:100%" value-format="YYYY-MM-DD HH:mm:ss" /></el-form-item>
        <el-form-item label="报名截止"><el-date-picker v-model="edForm.registerEnd" type="datetime" style="width:100%" value-format="YYYY-MM-DD HH:mm:ss" /></el-form-item>
        <el-form-item label="作品截止"><el-date-picker v-model="edForm.workEnd" type="datetime" style="width:100%" value-format="YYYY-MM-DD HH:mm:ss" /></el-form-item>
        <el-form-item label="参赛形式">
          <el-select v-model="edForm.isTeam" style="width:100%">
            <el-option label="团队赛" :value="1" />
            <el-option label="个人赛" :value="0" />
          </el-select>
        </el-form-item>
        <el-form-item label="评审专家数">
          <el-input-number v-model="edForm.reviewExpertCount" :min="1" :max="9" />
          <div style="font-size:12px;color:var(--ink-3);margin-top:4px">同一作品需由配置数量的专家完成评分后，学校才能推荐。</div>
        </el-form-item>
        <el-form-item label="人数范围">
          <div style="display:flex;align-items:center;gap:8px;">
            <el-input-number v-model="edForm.minTeamSize" :min="1" :max="20" :disabled="edForm.isTeam === 0" />
            <span>至</span>
            <el-input-number v-model="edForm.maxTeamSize" :min="1" :max="20" :disabled="edForm.isTeam === 0" />
          </div>
        </el-form-item>
        <el-form-item label="赛事总预算" required>
          <el-input-number
              v-model="edForm.budget"
              :min="0"
              :precision="2"
              :step="1000"
              style="width: 100%;"
          />
          <div style="font-size:12px;color:var(--ink-3);margin-top:4px">此预算将用于控制该比赛所有队伍的报销总额。</div>
        </el-form-item>
        <el-form-item label="状态">
          <el-select v-model="edForm.status" style="width:100%">
            <el-option label="未开始" value="NOT_STARTED" />
            <el-option label="报名中" value="REGISTERING" />
            <el-option label="进行中" value="IN_PROGRESS" />
            <el-option label="已结束" value="ENDED" />
          </el-select>
          <div style="font-size:12px;color:var(--ink-3);margin-top:4px">保存届次后会自动发布所属竞赛，学生即可在竞赛库查看。</div>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="edDialog=false">取消</el-button>
        <el-button type="primary" @click="submitEdition">{{ edForm.status === 'REGISTERING' ? '保存并开放报名' : '保存届次' }}</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="noticeDialog" title="发布通知" width="520px">
      <el-form label-width="80px">
        <el-form-item label="标题"><el-input v-model="noticeForm.title" /></el-form-item>
        <el-form-item label="内容"><el-input v-model="noticeForm.content" type="textarea" :rows="3" /></el-form-item>
        <el-form-item label="关联届次">
          <el-select v-model="noticeForm.editionId" style="width:100%">
            <el-option v-for="e in editions" :key="e.id" :label="e.editionName" :value="e.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="学院范围">
          <el-select v-model="noticeForm.targetCollegeIds" multiple clearable filterable style="width:100%" placeholder="不选择表示全体学院">
            <el-option v-for="college in noticeOptions.colleges || []" :key="college.id" :label="college.name" :value="college.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="专业范围">
          <el-select v-model="noticeForm.targetMajors" multiple clearable filterable allow-create style="width:100%" placeholder="不选择表示全部专业">
            <el-option v-for="major in noticeOptions.majors || []" :key="major" :label="major" :value="major" />
          </el-select>
        </el-form-item>
        <el-form-item label="年级范围">
          <el-select v-model="noticeForm.targetGrades" multiple clearable filterable allow-create style="width:100%" placeholder="不选择表示全部年级">
            <el-option v-for="grade in noticeOptions.grades || []" :key="grade" :label="grade" :value="grade" />
          </el-select>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="noticeDialog=false">取消</el-button>
        <el-button type="primary" @click="submitNotice">发布</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="ruleDialog" title="参赛资格与学院名额" width="720px">
      <el-form label-width="130px">
        <el-form-item label="允许跨学院组队">
          <el-switch v-model="ruleForm.crossCollegeAllowed" />
        </el-form-item>
        <el-form-item label="学生同时参赛上限">
          <el-input-number v-model="ruleForm.maxCompetitionsPerStudent" :min="0" :max="20" />
          <span style="margin-left:8px;color:var(--ink-3);font-size:12px">0 表示不限制</span>
        </el-form-item>
        <el-form-item label="参赛学院">
          <el-select v-model="ruleForm.eligibleCollegeIds" multiple clearable filterable style="width:100%" placeholder="不选择表示不限学院">
            <el-option v-for="college in ruleOptions.colleges || []" :key="college.id" :label="college.name" :value="college.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="参赛专业">
          <el-select v-model="ruleForm.eligibleMajors" multiple clearable filterable allow-create style="width:100%" placeholder="不选择表示不限专业">
            <el-option v-for="major in ruleOptions.majors || []" :key="major" :label="major" :value="major" />
          </el-select>
        </el-form-item>
        <el-form-item label="参赛年级">
          <el-select v-model="ruleForm.eligibleGrades" multiple clearable filterable allow-create style="width:100%" placeholder="不选择表示不限年级">
            <el-option v-for="grade in ruleOptions.grades || []" :key="grade" :label="grade" :value="grade" />
          </el-select>
        </el-form-item>
        <el-form-item label="学院推荐名额">
          <div style="width:100%;border:1px solid var(--line);border-radius:8px;padding:10px;max-height:240px;overflow:auto;">
            <div v-for="college in ruleOptions.colleges || []" :key="college.id" style="display:flex;align-items:center;justify-content:space-between;padding:6px 0;border-bottom:1px dashed #eee;">
              <span>{{ college.name }}</span>
              <el-input-number
                  v-model="ruleForm.quotas[college.id]"
                  :min="0"
                  :max="999"
                  placeholder="不限制"
                  controls-position="right"
              />
            </div>
            <div style="font-size:12px;color:var(--ink-3);margin-top:8px">留空表示该学院不限制名额。</div>
          </div>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="ruleDialog=false">取消</el-button>
        <el-button type="primary" @click="saveRules">保存规则</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, computed, onMounted } from 'vue'
import api from '../../api'
import { ElMessage } from 'element-plus'
import { fmtTime } from '../../utils/ui'
import { useRoute, useRouter } from 'vue-router'

const route = useRoute()
const router = useRouter()
const comps = ref([])
const editions = ref([])
const selectedCompetitionId = ref(parseCompetitionId(route.query.competitionId))
const notices = ref([])
const edDialog = ref(false)
const edForm = ref({})
const noticeDialog = ref(false)
const noticeForm = ref({ title: '', content: '', editionId: null, targetCollegeIds: [], targetMajors: [], targetGrades: [] })
const noticeOptions = ref({ colleges: [], majors: [], grades: [] })
const ruleDialog = ref(false)
const ruleEdition = ref(null)
const ruleOptions = ref({ colleges: [], majors: [], grades: [] })
const ruleForm = ref({
  crossCollegeAllowed: false,
  maxCompetitionsPerStudent: 0,
  eligibleCollegeIds: [],
  eligibleMajors: [],
  eligibleGrades: [],
  quotas: {}
})

onMounted(async () => {
  const [c, e, n, o] = await Promise.all([
    api.get('/competition/all'),
    api.get('/competition/editions-all'),
    api.get('/notice/all'),
    api.get('/competition/eligibility-options')
  ])
  comps.value = c.data
  editions.value = e.data || []
  notices.value = n.data || []
  noticeOptions.value = o.data || { colleges: [], majors: [], grades: [] }
  if (route.query.create === '1') openEdition()
})
function compName(id) { return comps.value.find(c => c.id === id)?.name || '竞赛信息待补全' }
const filteredEditions = computed(() => selectedCompetitionId.value == null
  ? editions.value
  : editions.value.filter(item => item.competitionId === selectedCompetitionId.value))
function edCls(s) {
  return { REGISTERING: { text: '报名中', cls: 'st-pending' }, NOT_STARTED: { text: '未开始', cls: 'st-info' }, IN_PROGRESS: { text: '进行中', cls: 'st-pending' }, ENDED: { text: '已结束', cls: 'st-pass' } }[s] || { text: '状态更新中', cls: 'st-info' }
}
function openEdition() {
  const year = String(new Date().getFullYear())
  const competitionName = selectedCompetitionId.value
    ? compName(selectedCompetitionId.value) : ''
  edForm.value = {
    competitionId: selectedCompetitionId.value,
    year,
    editionName: competitionName && competitionName !== '竞赛信息待补全'
      ? `${year}年${competitionName}` : '',
    status: 'REGISTERING',
    isTeam: 1,
    reviewExpertCount: 1,
    minTeamSize: 1,
    maxTeamSize: 3,
    budget: 10000
  };
  edDialog.value = true
}
function clearCompetitionFilter() {
  selectedCompetitionId.value = null
  router.replace({ path: '/school/editions' })
}
function parseCompetitionId(value) {
  const parsed = Number(value)
  return Number.isInteger(parsed) && parsed > 0 ? parsed : null
}
function editEdition(e) { edForm.value = { ...e, reviewExpertCount: e.reviewExpertCount || 1 }; edDialog.value = true }
async function submitEdition() {
  await api.post('/competition/edition', edForm.value)
  ElMessage.success(edForm.value.status === 'REGISTERING' ? '届次已开放报名，所属竞赛已发布' : '届次已保存')
  edDialog.value = false
  const [editionResult, competitionResult] = await Promise.all([
    api.get('/competition/editions-all'),
    api.get('/competition/all')
  ])
  editions.value = editionResult.data
  comps.value = competitionResult.data
  router.replace({
    path: '/school/editions',
    query: selectedCompetitionId.value ? { competitionId: selectedCompetitionId.value } : {}
  })
}
function publishNotice(e) { noticeForm.value = { title: e.editionName + ' 报名通知', content: '', editionId: e.id, targetCollegeIds: [], targetMajors: [], targetGrades: [] }; noticeDialog.value = true }
function openNotice() { noticeForm.value = { title: '', content: '', editionId: null, targetCollegeIds: [], targetMajors: [], targetGrades: [] }; noticeDialog.value = true }
async function submitNotice() {
  await api.post('/notice', noticeForm.value)
  ElMessage.success('通知已发布')
  noticeDialog.value = false
  const { data } = await api.get('/notice/all')
  notices.value = data
}

async function openRules(edition) {
  const [optionsResult, rulesResult] = await Promise.all([
    api.get('/competition/eligibility-options'),
    api.get(`/competition/edition/${edition.id}/rules`)
  ])
  ruleEdition.value = edition
  ruleOptions.value = optionsResult.data
  const rules = rulesResult.data
  const quotas = {}
  for (const college of optionsResult.data.colleges || []) quotas[college.id] = null
  for (const quota of rules.quotas || []) quotas[quota.collegeId] = quota.quota
  ruleForm.value = {
    crossCollegeAllowed: !!rules.crossCollegeAllowed,
    maxCompetitionsPerStudent: rules.maxCompetitionsPerStudent || 0,
    eligibleCollegeIds: rules.eligibleCollegeIds || [],
    eligibleMajors: rules.eligibleMajors || [],
    eligibleGrades: rules.eligibleGrades || [],
    quotas
  }
  ruleDialog.value = true
}

async function saveRules() {
  const quotas = {}
  for (const [collegeId, quota] of Object.entries(ruleForm.value.quotas || {})) {
    if (quota !== null && quota !== undefined && quota !== '') quotas[collegeId] = quota
  }
  await api.post(`/competition/edition/${ruleEdition.value.id}/rules`, {
    ...ruleForm.value,
    quotas
  })
  ElMessage.success('参赛资格与学院名额已保存')
  ruleDialog.value = false
  const { data } = await api.get('/competition/editions-all')
  editions.value = data || []
}
</script>
