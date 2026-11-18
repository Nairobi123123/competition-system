<template>
  <div>
    <div class="panel">
      <div style="display: flex; justify-content: space-between; align-items: flex-start; margin-bottom: 12px; flex-wrap: wrap; gap: 12px;">
        <div>
          <h3>学院报名审核</h3>
          <p style="color:var(--ink-3);font-size:12.5px;margin: 0;">指导教师已确认的队伍进入本环节，审核通过后进入作品提交和专家评审。</p>
        </div>

        <!-- 🔥 级联筛选 -->
        <div style="display: flex; gap: 10px; align-items: center;">
          <button class="btn btn-ghost" @click="load">刷新待办</button>
          <!-- 1. 竞赛库下拉 -->
          <el-select
              v-model="selectedCompId"
              placeholder="选择竞赛库"
              clearable
              filterable
              style="width: 220px"
              @change="handleCompChange"
          >
            <el-option
                v-for="comp in filterOptions"
                :key="comp.id"
                :label="comp.name"
                :value="comp.id"
            />
          </el-select>

          <!-- 2. 届次下拉 -->
          <el-select
              v-if="selectedCompId"
              v-model="selectedEditionId"
              placeholder="选择具体届次（全部）"
              clearable
              filterable
              style="width: 220px"
          >
            <el-option
                v-for="edition in availableEditions"
                :key="edition.id"
                :label="edition.name"
                :value="edition.id"
            />
          </el-select>
        </div>
      </div>

      <div v-if="quotas.length" style="display:flex;gap:10px;flex-wrap:wrap;margin:8px 0 14px;">
        <div v-for="quota in quotas" :key="quota.editionId" style="padding:8px 12px;border:1px solid var(--line);border-radius:8px;background:#F8FAFC;">
          <b>{{ quota.competitionName }}</b>
          <span style="margin-left:8px;font-size:12.5px;color:var(--ink-2)">
            {{ quota.editionName }} · 已用 {{ quota.used }} / {{ quota.quota }}，剩余 {{ quota.remaining }}
          </span>
        </div>
      </div>

      <el-empty v-if="filteredList.length === 0" description="暂无符合条件的待审核报名" />
      <table class="tbl" v-else>
        <thead>
        <tr>
          <th>队伍名称</th>
          <th>队长</th>
          <th>学号</th>
          <th>所属竞赛</th>
          <th>报名届次</th> <!-- 🔥 增加了届次列 -->
          <th>指导教师</th>
          <th>申请时间</th>
          <th>操作</th>
        </tr>
        </thead>
        <tbody>
        <tr v-for="t in filteredList" :key="t.id">
          <td><b>{{ t.teamName }}</b></td>
          <td>{{ t.leaderName }}</td>
          <td>{{ t.leaderUsername }}</td>
          <td>{{ t.competitionName || '未知竞赛' }}</td>
          <td>{{ t.editionName || '未知届次' }}</td> <!-- 🔥 展示届次 -->
          <td>{{ t.teacherName || '未指定' }}</td>
          <td>{{ fmtTime(t.createTime) }}</td>
          <td class="row-act">
            <button class="btn btn-sm btn-ghost" @click="showDetail(t)">查看详情</button>
            <button class="btn btn-sm btn-teal" @click="audit(t, true)">通过</button>
            <button class="btn btn-sm btn-red" @click="audit(t, false)">驳回</button>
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

    <!-- 🔥 详情弹窗 -->
    <el-dialog v-model="detailDialog" title="队伍报名详情" width="500px">
      <div v-if="currentTeam" class="apply-card">
        <div class="row"><span class="k">队伍名称</span><b>{{ currentTeam.teamName }}</b></div>
        <div class="row"><span class="k">所属竞赛</span><b>{{ currentTeam.competitionName }}</b></div>
        <div class="row"><span class="k">报名届次</span><b>{{ currentTeam.editionName }}</b></div>
        <div class="row"><span class="k">指导教师</span><b>{{ currentTeam.teacherName || '无' }}</b></div>

        <div class="row" style="margin-top: 16px; border-top: 1px solid #eee; padding-top: 16px;">
          <span class="k">队伍成员</span>
          <div style="flex:1;">
            <template v-if="currentTeam.members && currentTeam.members.length > 0">
              <div v-for="(m, index) in currentTeam.members" :key="index" style="font-size:13px; margin-bottom: 6px;">
                <span style="font-weight:600;">第 {{ m.memberRank }} 位 · {{ m.realName }}</span>
                <span style="color:var(--ink-3);">({{ m.username }})</span>
                <span v-if="index === 0" class="badge b-province" style="margin-left:8px; font-size:11px;">队长</span>
              </div>
            </template>
            <span v-else style="color:var(--ink-3); font-size:13px;">暂无成员明细</span>
          </div>
        </div>
      </div>
      <template #footer>
        <el-button @click="detailDialog = false">关闭</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, computed, onMounted } from 'vue'
import api from '../../api'
import { ElMessage, ElMessageBox } from 'element-plus'
import { fmtTime } from '../../utils/ui'

const list = ref([])
const quotas = ref([])
const page = ref(1)
const size = 20
const total = ref(0)
const filterOptions = ref([])
const selectedCompId = ref('')
const selectedEditionId = ref('') // 🔥 选中的届次ID

const detailDialog = ref(false)
const currentTeam = ref(null)

// 🔥 根据选中的竞赛，计算出有哪些届次
const availableEditions = computed(() => {
  if (!selectedCompId.value) return []
  const comp = filterOptions.value.find(c => c.id === selectedCompId.value)
  return comp ? comp.editions : []
})

// 切换竞赛时，清空届次
function handleCompChange() {
  selectedEditionId.value = ''
}

onMounted(async () => {
  await load()
  try {
    const { data } = await api.get('/credit/competition/filter-options')
    filterOptions.value = data
  } catch (e) {
    console.error("获取字典失败", e)
  }
})

async function load() {
  const [teamResult, quotaResult] = await Promise.all([
    api.get('/team/pending-college/page', { params: { page: page.value, size } }),
    api.get('/team/college-quota')
  ])
  list.value = teamResult.data.records || []
  total.value = teamResult.data.total || 0
  quotas.value = quotaResult.data || []
}

// 🔥 最终过滤逻辑：匹配竞赛ID 和 届次ID
const filteredList = computed(() => {
  return list.value.filter(t => {
    if (selectedCompId.value && t.competitionId !== selectedCompId.value) return false
    if (selectedEditionId.value && t.editionId !== selectedEditionId.value) return false
    return true
  })
})

function showDetail(team) {
  currentTeam.value = { ...team }
  detailDialog.value = true
}

async function audit(t, pass) {
  let reason = ''
  if (!pass) {
    const result = await ElMessageBox.prompt(
      `请输入驳回【${t.teamName}】报名的原因`,
      '学院驳回',
      { inputPlaceholder: '请填写需要学生修改的内容', inputValidator: value => Boolean(value?.trim()) || '请填写原因' }
    )
    reason = result.value.trim()
  } else {
    await ElMessageBox.confirm(`确认通过【${t.teamName}】的报名资格吗？`, '学院审核', { type: 'warning' })
  }
  await api.post(`/team/${t.id}/audit-college`, { pass: String(pass), reason })
  ElMessage.success(pass ? '已通过，进入作品提交和专家评审' : '已驳回')
  load()
}
</script>
