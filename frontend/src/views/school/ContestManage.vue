<template>
  <div>
    <div class="panel" style="display:flex;justify-content:space-between;align-items:center;padding:14px 22px;">
      <h3 style="margin:0">竞赛项目库</h3>
      <button class="btn btn-primary" @click="openCreate">+ 新增竞赛</button>
    </div>
    <div class="panel" style="padding:0">
      <table class="tbl">
        <thead><tr><th>竞赛名称</th><th>级别</th><th>类别</th><th>主办单位</th><th>状态</th><th>操作</th></tr></thead>
        <tbody>
          <tr v-for="c in list" :key="c.id">
            <td><b>{{ c.name }}</b></td>
            <td><span class="badge" :class="levelCls(c.level)">{{ c.level }}</span></td>
            <td>{{ c.category }}</td>
            <td>{{ c.organizer }}</td>
            <td><span class="badge" :class="c.status === 'PUBLISHED' ? 'st-pass' : 'st-info'">{{ c.status === 'PUBLISHED' ? '已发布' : '草稿' }}</span></td>
            <td class="row-act">
              <button v-if="c.status !== 'PUBLISHED'" class="btn btn-sm btn-teal" @click="publish(c)">发布</button>
              <button v-if="editionCount(c.id) === 0" class="btn btn-sm btn-primary"
                      @click="openEdition(c)">配置首个届次</button>
              <button v-else class="btn btn-sm btn-primary" @click="manageEditions(c)">
                管理届次（{{ editionCount(c.id) }}）
              </button>
              <button class="btn btn-sm btn-ghost" @click="edit(c)">编辑档案</button>
              <button class="btn btn-sm btn-ghost" style="color: #F56C6C;" @click="handleDelete(c)">删除</button>
            </td>
          </tr>
        </tbody>
      </table>
    </div>

    <el-dialog v-model="dialog" :title="form.id ? '编辑竞赛档案' : '新增竞赛 · 第 1 步（竞赛档案）'" width="560px">
      <el-alert v-if="form.id" title="时间、赛制、人数、评审专家数和预算属于具体届次，请在“管理届次”中修改。"
                type="info" :closable="false" style="margin-bottom:14px" />
      <el-form label-width="80px">
        <el-form-item label="名称" required><el-input v-model="form.name" /></el-form-item>
        <el-form-item label="级别">
          <el-select v-model="form.level" style="width:100%">
            <el-option label="国家级" value="国家级" /><el-option label="省级" value="省级" /><el-option label="校级" value="校级" />
          </el-select>
        </el-form-item>
        <el-form-item label="类别" required>
          <el-select v-model="form.category" style="width:100%" placeholder="请选择竞赛类别">
            <el-option v-for="category in categories" :key="category.value"
                       :label="category.label" :value="category.value" />
            <el-option v-if="form.category && !categories.some(item => item.value === form.category)"
                       :label="`${form.category}（已停用，请重新选择）`"
                       :value="form.category" disabled />
          </el-select>
          <div style="font-size:12px;color:var(--ink-3);margin-top:4px">
            类别由系统管理员在“数据字典说明”中统一维护。
          </div>
        </el-form-item>
        <el-form-item label="主办单位"><el-input v-model="form.organizer" /></el-form-item>
        <el-form-item label="简介"><el-input v-model="form.description" type="textarea" :rows="3" /></el-form-item>
        <el-form-item label="竞赛规则"><el-input v-model="form.rules" type="textarea" :rows="3"
                                          placeholder="可填写赛项说明；报名时间、人数、预算请在下一步的届次中设置" /></el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialog=false">取消</el-button>
        <el-button type="primary" :disabled="categories.length === 0" @click="submit">
          {{ form.id ? '保存档案' : '保存并继续配置届次' }}
        </el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="editionDialog" title="新增竞赛 · 第 2 步（首个届次）" width="620px"
               :close-on-click-modal="false">
      <el-alert title="时间、赛制、人数和预算属于具体届次。取消本步骤后，竞赛会保留为草稿。"
                type="info" :closable="false" style="margin-bottom:14px" />
      <el-form label-width="100px">
        <el-form-item label="所属竞赛">
          <el-input :model-value="competitionName(edForm.competitionId)" disabled />
        </el-form-item>
        <el-form-item label="届次年份" required><el-input v-model="edForm.year" placeholder="如 2026" /></el-form-item>
        <el-form-item label="届次名称" required><el-input v-model="edForm.editionName" /></el-form-item>
        <el-form-item label="报名开始">
          <el-date-picker v-model="edForm.registerStart" type="datetime" style="width:100%"
                          value-format="YYYY-MM-DD HH:mm:ss" />
        </el-form-item>
        <el-form-item label="报名截止">
          <el-date-picker v-model="edForm.registerEnd" type="datetime" style="width:100%"
                          value-format="YYYY-MM-DD HH:mm:ss" />
        </el-form-item>
        <el-form-item label="作品截止">
          <el-date-picker v-model="edForm.workEnd" type="datetime" style="width:100%"
                          value-format="YYYY-MM-DD HH:mm:ss" />
        </el-form-item>
        <el-form-item label="参赛形式">
          <el-select v-model="edForm.isTeam" style="width:100%" @change="onTeamTypeChange">
            <el-option label="团队赛" :value="1" />
            <el-option label="个人赛" :value="0" />
          </el-select>
        </el-form-item>
        <el-form-item label="人数范围">
          <el-input-number v-model="edForm.minTeamSize" :min="1" :max="20"
                           :disabled="edForm.isTeam === 0" />
          <span style="margin:0 8px">至</span>
          <el-input-number v-model="edForm.maxTeamSize" :min="1" :max="20"
                           :disabled="edForm.isTeam === 0" />
        </el-form-item>
        <el-form-item label="评审专家数">
          <el-input-number v-model="edForm.reviewExpertCount" :min="1" :max="9" />
        </el-form-item>
        <el-form-item label="赛事总预算">
          <el-input-number v-model="edForm.budget" :min="0" :precision="2" :step="1000" style="width:100%" />
        </el-form-item>
        <el-form-item label="届次状态">
          <el-select v-model="edForm.status" style="width:100%">
            <el-option label="未开始" value="NOT_STARTED" />
            <el-option label="报名中" value="REGISTERING" />
            <el-option label="进行中" value="IN_PROGRESS" />
            <el-option label="已结束" value="ENDED" />
          </el-select>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="editionDialog=false">稍后配置</el-button>
        <el-button type="primary" @click="submitEdition">保存首个届次</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import api from '../../api'
import { ElMessage, ElMessageBox } from 'element-plus'
import { useRouter } from 'vue-router'

const router = useRouter()
const list = ref([])
const editions = ref([])
const categories = ref([])
const dialog = ref(false)
const editionDialog = ref(false)
const form = ref({
  id: null, name: '', level: '校级', category: '',
  organizer: '', description: '', rules: ''
})
const edForm = ref({})

onMounted(load)
async function load() {
  const [competitionResult, editionResult, catalogResult] = await Promise.all([
    api.get('/competition/all'),
    api.get('/competition/editions-all'),
    api.get('/config/business-catalog')
  ])
  list.value = competitionResult.data
  editions.value = editionResult.data || []
  const categoryGroup = (catalogResult.data.dictionaryGroups || [])
      .find(group => group.code === 'competition_category')
  categories.value = categoryGroup?.options || []
}
function openCreate() {
  form.value = {
    id: null, name: '', level: '校级', category: categories.value[0]?.value || '',
    organizer: '', description: '', rules: ''
  }
  dialog.value = true
}
function edit(c) { form.value = { ...c }; dialog.value = true }
function manageEditions(competition) {
  router.push({ path: '/school/editions', query: { competitionId: competition.id } })
}
async function submit() {
  if (!form.value.category) return ElMessage.warning('请选择竞赛类别')
  if (form.value.id) {
    await api.put('/competition', form.value)
    ElMessage.success('竞赛信息已保存')
  } else {
    const { data } = await api.post('/competition', form.value)
    form.value.id = data.id
    dialog.value = false
    openEdition(data)
    ElMessage.success('竞赛档案已保存，请继续配置首个届次')
    return
  }
  dialog.value = false
  load()
}
function openEdition(competition) {
  edForm.value = {
    competitionId: competition.id,
    year: String(new Date().getFullYear()),
    editionName: `${new Date().getFullYear()}年${competition.name}`,
    registerStart: null,
    registerEnd: null,
    workEnd: null,
    isTeam: 1,
    minTeamSize: 1,
    maxTeamSize: 3,
    reviewExpertCount: 1,
    budget: 10000,
    status: 'REGISTERING'
  }
  editionDialog.value = true
}
function onTeamTypeChange() {
  if (edForm.value.isTeam === 0) {
    edForm.value.minTeamSize = 1
    edForm.value.maxTeamSize = 1
  }
}
async function submitEdition() {
  if (!edForm.value.year || !edForm.value.editionName) {
    return ElMessage.warning('请填写届次年份和名称')
  }
  await api.post('/competition/edition', edForm.value)
  ElMessage.success(edForm.value.status === 'REGISTERING'
    ? '首个届次已保存并开放报名'
    : '首个届次已保存')
  editionDialog.value = false
  load()
}
function editionCount(competitionId) {
  return editions.value.filter(item => item.competitionId === competitionId).length
}
function competitionName(id) {
  return list.value.find(item => item.id === id)?.name || '未选择竞赛'
}
async function publish(c) {
  await api.post(`/competition/${c.id}/publish?status=PUBLISHED`)
  ElMessage.success('已发布')
  load()
}
function handleDelete(c) {
  // 1. 弹出二次确认框
  ElMessageBox.confirm(
      `确定要永久删除竞赛【${c.name}】吗？此操作不可恢复。`,
      '删除确认',
      {
        confirmButtonText: '确定删除',
        cancelButtonText: '取消',
        type: 'warning',
      }
  ).then(async () => {
    // 2. 用户点击确定后，调用后端接口
    try {
      // 调用你后端的删除接口（通常是用 DELETE 请求，传 ID）
      await api.delete(`/competition/${c.id}`)
      ElMessage.success('删除成功')
      // 3. 重新加载表格数据
      load()
    } catch (error) {
      ElMessage.error('删除失败，请检查后端接口')
    }
  }).catch(() => {
    // 用户点击取消，什么都不做
    ElMessage.info('已取消删除')
  })
}
function levelCls(level) {
  return { '国家级': 'b-national', '省级': 'b-province', '校级': 'b-school' }[level] || 'b-school'
}
</script>
