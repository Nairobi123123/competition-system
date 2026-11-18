<template>
  <div>
    <div class="panel">
      <div class="section-head">
        <div>
          <h3>学校信息</h3>
          <p>学校名称将显示在组织架构和系统页面中。</p>
        </div>
        <button class="btn btn-primary" @click="saveSchool">保存学校名称</button>
      </div>
      <el-input v-model="schoolName" maxlength="128" style="max-width:520px">
        <template #prepend>学校名称</template>
      </el-input>
    </div>

    <div class="panel">
      <div class="section-head">
        <div>
          <h3>学院与专业</h3>
          <p>停用后不会出现在新的导入、报名和通知选项中，历史数据仍会保留。</p>
        </div>
        <button class="btn btn-primary" @click="openCollege()">+ 新增学院</button>
      </div>

      <el-empty v-if="org.length === 0" description="尚未配置学院" />
      <div v-for="college in org" :key="college.id" class="org-card">
        <div class="org-head">
          <div>
            <b>{{ college.name }}</b>
            <span class="badge" :class="college.enabled === 1 ? 'st-pass' : 'st-reject'">
              {{ college.enabled === 1 ? '启用' : '停用' }}
            </span>
            <span v-if="college.shortName" class="muted">{{ college.shortName }}</span>
            <span v-if="college.dean" class="muted">负责人：{{ college.dean }}</span>
          </div>
          <div class="actions">
            <button class="btn btn-sm btn-teal" @click="openMajor(college)">+ 专业</button>
            <button class="btn btn-sm btn-ghost" @click="openCollege(college)">编辑</button>
            <button class="btn btn-sm btn-ghost" @click="toggleCollege(college)">
              {{ college.enabled === 1 ? '停用' : '启用' }}
            </button>
            <button class="btn btn-sm btn-red" @click="deleteCollege(college)">删除</button>
          </div>
        </div>
        <div class="major-list">
          <div v-for="major in college.majors" :key="major.id" class="major-item">
            <span>{{ major.name }}</span>
            <span class="badge" :class="major.enabled === 1 ? 'st-pass' : 'st-reject'">
              {{ major.enabled === 1 ? '启用' : '停用' }}
            </span>
            <button class="link-btn" @click="openMajor(college, major)">编辑</button>
            <button class="link-btn" @click="toggleMajor(major)">
              {{ major.enabled === 1 ? '停用' : '启用' }}
            </button>
            <button class="link-btn danger" @click="deleteMajor(major)">删除</button>
          </div>
          <span v-if="college.majors.length === 0" class="muted">暂无专业</span>
        </div>
      </div>
    </div>

    <div class="panel">
      <div class="section-head">
        <div>
          <h3>账号管理</h3>
          <p>学生支持批量导入，其他角色仍使用单条创建。</p>
        </div>
        <div class="actions">
          <button class="btn btn-teal" @click="openImport">批量导入学生</button>
          <button class="btn btn-primary" @click="openCreate">+ 新增账号</button>
        </div>
      </div>

      <div class="filters">
        <el-input v-model="searchKeyword" placeholder="搜索姓名或学号" clearable style="width:180px" />
        <el-select v-model="typeFilter" placeholder="全部角色" clearable style="width:145px">
          <el-option label="学生" value="STUDENT" />
          <el-option label="指导教师" value="TEACHER" />
          <el-option label="学院管理员" value="COLLEGE_ADMIN" />
          <el-option label="学校管理员" value="SCHOOL_ADMIN" />
          <el-option label="评审专家" value="EXPERT" />
          <el-option label="系统管理员" value="SYS_ADMIN" />
        </el-select>
        <el-input v-model="searchCollege" placeholder="搜索学院或专业" clearable style="width:180px" />
      </div>

      <table class="tbl">
        <thead>
        <tr>
          <th>姓名</th><th>学号/工号</th><th>角色</th><th>学院/专业</th><th>状态</th><th>操作</th>
        </tr>
        </thead>
        <tbody>
        <tr v-for="user in filteredUsers" :key="user.id">
          <td><b>{{ user.realName }}</b></td>
          <td>{{ user.username }}</td>
          <td>{{ roleName(user.userType) }}</td>
          <td>
            {{ collegeName(user.collegeId) || '—' }}
            <span v-if="user.major"> · {{ user.major }}</span>
            <span v-if="user.grade"> · {{ user.grade }}级</span>
          </td>
          <td>
            <span class="badge" :class="user.status === 1 ? 'st-pass' : 'st-reject'">
              {{ user.status === 1 ? '正常' : '已停用' }}
            </span>
          </td>
          <td class="actions">
            <button class="btn btn-sm btn-ghost" @click="toggleUser(user)">
              {{ user.status === 1 ? '停用' : '启用' }}
            </button>
            <button class="btn btn-sm btn-ghost" @click="resetPwd(user)">重置密码</button>
          </td>
        </tr>
        <tr v-if="filteredUsers.length === 0">
          <td colspan="6" class="empty">暂无符合条件的账号</td>
        </tr>
        </tbody>
      </table>
    </div>

    <el-dialog v-model="collegeDialog" :title="collegeForm.id ? '编辑学院' : '新增学院'" width="460px">
      <el-form label-width="80px">
        <el-form-item label="学院名称" required><el-input v-model="collegeForm.name" /></el-form-item>
        <el-form-item label="学院简称"><el-input v-model="collegeForm.shortName" /></el-form-item>
        <el-form-item label="负责人"><el-input v-model="collegeForm.dean" /></el-form-item>
        <el-form-item label="启用"><el-switch v-model="collegeForm.enabled" /></el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="collegeDialog=false">取消</el-button>
        <el-button type="primary" @click="saveCollege">保存</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="majorDialog" :title="majorForm.id ? '编辑专业' : '新增专业'" width="440px">
      <el-form label-width="80px">
        <el-form-item label="所属学院">
          <el-input :model-value="majorForm.collegeName" disabled />
        </el-form-item>
        <el-form-item label="专业名称" required><el-input v-model="majorForm.name" /></el-form-item>
        <el-form-item label="启用"><el-switch v-model="majorForm.enabled" /></el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="majorDialog=false">取消</el-button>
        <el-button type="primary" @click="saveMajor">保存</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="createDialog" title="新增账号" width="500px">
      <el-form label-width="90px">
        <el-form-item label="姓名" required><el-input v-model="createForm.realName" /></el-form-item>
        <el-form-item label="学号/工号" required><el-input v-model="createForm.username" /></el-form-item>
        <el-form-item label="角色" required>
          <el-select v-model="createForm.userType" style="width:100%">
            <el-option v-for="role in roles" :key="role.value" :label="role.label" :value="role.value" />
          </el-select>
        </el-form-item>
        <el-form-item label="所属学院">
          <el-select v-model="createForm.collegeId" clearable style="width:100%">
            <el-option v-for="college in enabledColleges" :key="college.id"
                       :label="college.name" :value="college.id" />
          </el-select>
        </el-form-item>
        <el-form-item v-if="createForm.userType === 'STUDENT'" label="专业">
          <el-select v-model="createForm.major" clearable style="width:100%">
            <el-option v-for="major in creatableMajors" :key="major.id"
                       :label="major.name" :value="major.name" />
          </el-select>
        </el-form-item>
        <el-form-item v-if="createForm.userType === 'STUDENT'" label="年级" required>
          <el-input v-model="createForm.grade" placeholder="如 2026" />
        </el-form-item>
        <el-form-item v-if="createForm.userType === 'STUDENT'" label="班级">
          <el-input v-model="createForm.className" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="createDialog=false">取消</el-button>
        <el-button type="primary" @click="createUser">创建</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="importDialog" title="批量导入学生" width="760px" @closed="resetImport">
      <div class="import-toolbar">
        <button class="btn btn-ghost" @click="downloadTemplate('xlsx')">下载 Excel 模板</button>
        <button class="btn btn-ghost" @click="downloadTemplate('csv')">下载 CSV 模板</button>
      </div>
      <el-form label-width="95px" style="margin-top:14px">
        <el-form-item label="数据文件" required>
          <el-upload :auto-upload="false" :limit="1" accept=".xlsx,.csv"
                     :on-change="onImportFile" :file-list="importFiles">
            <el-button plain>选择 XLSX 或 CSV</el-button>
          </el-upload>
        </el-form-item>
        <el-form-item label="统一密码" required>
          <el-input v-model="importPassword" type="password" show-password
                    placeholder="8 至 32 位，本批次所有学生相同" />
        </el-form-item>
        <el-form-item label="确认密码" required>
          <el-input v-model="importPasswordConfirm" type="password" show-password />
        </el-form-item>
      </el-form>
      <div class="import-actions">
        <el-button type="primary" plain :loading="previewing" @click="previewImport">预检数据</el-button>
        <el-button type="primary" :loading="importing" :disabled="!previewData || previewData.validRows === 0"
                   @click="confirmImport">正式导入</el-button>
      </div>
      <div v-if="previewData" class="preview-summary">
        <span>总行数：<b>{{ previewData.totalRows }}</b></span>
        <span class="ok">可导入：<b>{{ previewData.validRows }}</b></span>
        <span class="danger-text">错误：<b>{{ previewData.invalidRows }}</b></span>
      </div>
      <div v-if="importResult" class="preview-summary">
        <span class="ok">成功创建：<b>{{ importResult.created }}</b></span>
        <span class="danger-text">跳过：<b>{{ importResult.skipped }}</b></span>
      </div>
      <table v-if="importErrors.length" class="tbl import-errors">
        <thead><tr><th>行号</th><th>学号</th><th>姓名</th><th>错误原因</th></tr></thead>
        <tbody>
        <tr v-for="error in importErrors" :key="`${error.rowNumber}-${error.username}`">
          <td>{{ error.rowNumber }}</td>
          <td>{{ error.username || '—' }}</td>
          <td>{{ error.realName || '—' }}</td>
          <td>{{ error.reasons.join('；') }}</td>
        </tr>
        </tbody>
      </table>
      <template #footer>
        <el-button @click="importDialog=false">关闭</el-button>
        <el-button v-if="importErrors.length" @click="downloadErrors">下载错误行</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { computed, onMounted, reactive, ref, watch } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import api, { downloadAuthenticatedFile } from '../../api'
import { fmtTime } from '../../utils/ui'

const org = ref([])
const users = ref([])
const schoolName = ref('')
const searchKeyword = ref('')
const typeFilter = ref('')
const searchCollege = ref('')

const collegeDialog = ref(false)
const collegeForm = reactive({ id: null, name: '', shortName: '', dean: '', enabled: true })
const majorDialog = ref(false)
const majorForm = reactive({ id: null, collegeId: null, collegeName: '', name: '', enabled: true })
const createDialog = ref(false)
const createForm = reactive({
  realName: '', username: '', userType: 'STUDENT', collegeId: null,
  major: '', grade: '', className: ''
})
const importDialog = ref(false)
const importFiles = ref([])
const importFile = ref(null)
const importPassword = ref('')
const importPasswordConfirm = ref('')
const previewData = ref(null)
const importResult = ref(null)
const importErrors = ref([])
const previewing = ref(false)
const importing = ref(false)

const roles = [
  { label: '学生', value: 'STUDENT' },
  { label: '指导教师', value: 'TEACHER' },
  { label: '学院管理员', value: 'COLLEGE_ADMIN' },
  { label: '学校管理员', value: 'SCHOOL_ADMIN' },
  { label: '评审专家', value: 'EXPERT' },
  { label: '系统管理员', value: 'SYS_ADMIN' }
]

const enabledColleges = computed(() => org.value.filter(item => item.enabled === 1))
const creatableMajors = computed(() => {
  const college = org.value.find(item => item.id === createForm.collegeId)
  return college ? college.majors.filter(item => item.enabled === 1) : []
})
const collegeMap = computed(() => new Map(org.value.map(item => [item.id, item.name])))
const filteredUsers = computed(() => users.value.filter(user => {
  const keyword = searchKeyword.value.trim()
  const collegeText = searchCollege.value.trim()
  return (!keyword || user.realName?.includes(keyword) || user.username?.includes(keyword))
    && (!typeFilter.value || user.userType === typeFilter.value)
    && (!collegeText || collegeName(user.collegeId)?.includes(collegeText)
      || user.major?.includes(collegeText))
}))

onMounted(loadAll)

watch(() => createForm.collegeId, () => {
  if (!creatableMajors.value.some(item => item.name === createForm.major)) createForm.major = ''
})

async function loadAll() {
  const [school, organization, userList] = await Promise.all([
    api.get('/sys/school'), api.get('/sys/org'), api.get('/sys/users')
  ])
  schoolName.value = school.data.name || ''
  org.value = organization.data || []
  users.value = userList.data || []
}

async function saveSchool() {
  if (!schoolName.value.trim()) return ElMessage.warning('请输入学校名称')
  await api.put('/sys/school', { name: schoolName.value.trim() })
  ElMessage.success('学校名称已保存')
  loadAll()
}

function openCollege(college = null) {
  Object.assign(collegeForm, {
    id: college?.id || null,
    name: college?.name || '',
    shortName: college?.shortName || '',
    dean: college?.dean || '',
    enabled: college ? college.enabled === 1 : true
  })
  collegeDialog.value = true
}

async function saveCollege() {
  if (!collegeForm.name.trim()) return ElMessage.warning('请输入学院名称')
  const payload = {
    name: collegeForm.name.trim(),
    shortName: collegeForm.shortName,
    dean: collegeForm.dean,
    enabled: collegeForm.enabled
  }
  if (collegeForm.id) await api.put(`/sys/college/${collegeForm.id}`, payload)
  else await api.post('/sys/college', payload)
  ElMessage.success('学院信息已保存')
  collegeDialog.value = false
  loadAll()
}

async function toggleCollege(college) {
  await api.post(`/sys/college/${college.id}/toggle`, null,
    { params: { enabled: college.enabled !== 1 } })
  loadAll()
}

async function deleteCollege(college) {
  await ElMessageBox.confirm(
    `确定删除学院“${college.name}”吗？被引用的学院无法删除。`,
    '删除学院',
    { type: 'warning' }
  )
  await api.delete(`/sys/college/${college.id}`)
  ElMessage.success('学院已删除')
  loadAll()
}

function openMajor(college, major = null) {
  Object.assign(majorForm, {
    id: major?.id || null,
    collegeId: college.id,
    collegeName: college.name,
    name: major?.name || '',
    enabled: major ? major.enabled === 1 : true
  })
  majorDialog.value = true
}

async function saveMajor() {
  if (!majorForm.name.trim()) return ElMessage.warning('请输入专业名称')
  const payload = {
    collegeId: majorForm.collegeId,
    name: majorForm.name.trim(),
    enabled: majorForm.enabled
  }
  if (majorForm.id) await api.put(`/sys/major/${majorForm.id}`, payload)
  else await api.post('/sys/major', payload)
  ElMessage.success('专业信息已保存')
  majorDialog.value = false
  loadAll()
}

async function toggleMajor(major) {
  await api.post(`/sys/major/${major.id}/toggle`, null,
    { params: { enabled: major.enabled !== 1 } })
  loadAll()
}

async function deleteMajor(major) {
  await ElMessageBox.confirm(
    `确定删除专业“${major.name}”吗？已被学生引用的专业无法删除。`,
    '删除专业',
    { type: 'warning' }
  )
  await api.delete(`/sys/major/${major.id}`)
  ElMessage.success('专业已删除')
  loadAll()
}

function openCreate() {
  Object.assign(createForm, {
    realName: '', username: '', userType: 'STUDENT',
    collegeId: enabledColleges.value[0]?.id || null,
    major: '', grade: '', className: ''
  })
  createDialog.value = true
}

async function createUser() {
  const { data } = await api.post('/sys/user', { ...createForm })
  if (data.temporaryPassword) {
    await ElMessageBox.alert(`临时密码：${data.temporaryPassword}`, '账号已创建',
      { type: 'success' })
  }
  createDialog.value = false
  const refreshed = await api.get('/sys/users')
  users.value = refreshed.data || []
}

async function toggleUser(user) {
  await api.post(`/sys/user/${user.id}/toggle`, null,
    { params: { status: user.status === 1 ? 0 : 1 } })
  const refreshed = await api.get('/sys/users')
  users.value = refreshed.data || []
}

async function resetPwd(user) {
  const { data } = await api.post(`/sys/user/${user.id}/reset-pwd`)
  await ElMessageBox.alert(`临时密码：${data.temporaryPassword}`, '密码已重置',
    { type: 'warning' })
}

function openImport() {
  importDialog.value = true
}

function resetImport() {
  importFiles.value = []
  importFile.value = null
  importPassword.value = ''
  importPasswordConfirm.value = ''
  previewData.value = null
  importResult.value = null
  importErrors.value = []
}

function onImportFile(file) {
  importFiles.value = [file]
  importFile.value = file.raw
  previewData.value = null
  importResult.value = null
  importErrors.value = []
}

function validateImportForm() {
  if (!importFile.value) {
    ElMessage.warning('请选择导入文件')
    return false
  }
  if (importPassword.value.length < 8 || importPassword.value.length > 32) {
    ElMessage.warning('统一密码长度应为 8 至 32 位')
    return false
  }
  if (importPassword.value !== importPasswordConfirm.value) {
    ElMessage.warning('两次输入的密码不一致')
    return false
  }
  return true
}

async function previewImport() {
  if (!validateImportForm()) return
  previewing.value = true
  try {
    const formData = new FormData()
    formData.append('file', importFile.value)
    const { data } = await api.post('/sys/import/students/preview', formData)
    previewData.value = data
    importErrors.value = data.errors || []
  } finally {
    previewing.value = false
  }
}

async function confirmImport() {
  if (!validateImportForm()) return
  await ElMessageBox.confirm(
    `将导入 ${previewData.value?.validRows || 0} 名学生，统一初始密码只在本次使用。`,
    '确认导入',
    { type: 'warning' }
  )
  importing.value = true
  try {
    const formData = new FormData()
    formData.append('file', importFile.value)
    formData.append('initialPassword', importPassword.value)
    const { data } = await api.post('/sys/import/students', formData)
    importResult.value = data
    importErrors.value = data.errors || []
    ElMessage.success(`成功导入 ${data.created} 名学生`)
    const refreshed = await api.get('/sys/users')
    users.value = refreshed.data || []
  } finally {
    importing.value = false
  }
}

function downloadTemplate(format) {
  downloadAuthenticatedFile(
    `/sys/import/students/template?format=${format}`,
    `学生导入模板.${format}`
  )
}

function downloadErrors() {
  const lines = [['行号', '学号', '姓名', '错误原因'], ...importErrors.value.map(error => [
    error.rowNumber, error.username, error.realName, error.reasons.join('；')
  ])]
  const csv = '\uFEFF' + lines.map(row => row.map(csvValue).join(',')).join('\r\n')
  const blob = new Blob([csv], { type: 'text/csv;charset=utf-8' })
  const url = URL.createObjectURL(blob)
  const link = document.createElement('a')
  link.href = url
  link.download = '学生导入错误.csv'
  link.click()
  setTimeout(() => URL.revokeObjectURL(url), 1000)
}

function csvValue(value) {
  let text = value == null ? '' : String(value)
  if (/^[=+\-@\t\r]/.test(text.trimStart())) text = `'${text}`
  return `"${text.replaceAll('"', '""')}"`
}

function collegeName(id) {
  return collegeMap.value.get(id) || ''
}

function roleName(type) {
  return roles.find(role => role.value === type)?.label || type
}
</script>

<style scoped>
.section-head { display:flex; justify-content:space-between; gap:16px; align-items:flex-start; margin-bottom:14px; }
.section-head h3 { margin:0 0 5px; }
.section-head p { margin:0; color:var(--ink-3); font-size:12.5px; }
.actions { display:flex; gap:7px; flex-wrap:wrap; align-items:center; }
.filters { display:flex; gap:10px; margin-bottom:12px; flex-wrap:wrap; }
.org-card { border:1px solid var(--line); border-radius:9px; padding:14px; margin-bottom:12px; background:#fbfcfe; }
.org-head { display:flex; justify-content:space-between; gap:12px; align-items:center; flex-wrap:wrap; }
.org-head b { margin-right:8px; }
.muted { color:var(--ink-3); font-size:12px; margin-left:10px; }
.major-list { display:flex; flex-wrap:wrap; gap:9px; margin-top:12px; padding-top:10px; border-top:1px dashed var(--line); }
.major-item { display:flex; align-items:center; gap:6px; padding:5px 8px; border:1px solid var(--line); border-radius:7px; background:#fff; font-size:12.5px; }
.link-btn { border:0; background:none; color:var(--primary); cursor:pointer; font-size:12px; padding:0 2px; }
.link-btn.danger { color:var(--danger); }
.empty { text-align:center; color:#999; padding:20px; }
.import-toolbar, .import-actions { display:flex; gap:10px; flex-wrap:wrap; }
.preview-summary { display:flex; gap:22px; padding:12px 14px; margin:12px 0; background:#f4f7fb; border-radius:8px; }
.preview-summary .ok, .ok { color:var(--ok); }
.danger-text { color:var(--danger); }
.import-errors { max-height:300px; display:block; overflow:auto; }
</style>
