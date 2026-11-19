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
                      @click="configureEdition(c)">配置首个届次</button>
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
        <el-form-item label="竞赛附件">
          <div style="width:100%">
            <el-upload :auto-upload="false" :limit="1" :file-list="attachmentFiles"
                       :on-change="onAttachmentChange" :on-remove="onAttachmentRemove">
              <el-button size="small" type="primary" plain>
                {{ form.attachmentPath ? '更换附件' : '选择附件' }}
              </el-button>
            </el-upload>
            <div v-if="form.attachmentPath" style="margin-top:8px;font-size:12px;color:var(--ink-3)">
              当前附件：{{ form.attachmentName || '竞赛附件' }}
              <button class="btn btn-sm btn-ghost" style="margin-left:8px"
                      @click="openProtectedFile(form.attachmentPath)">查看</button>
            </div>
            <div style="font-size:12px;color:var(--ink-3);margin-top:6px">
              支持 PDF、Word、Excel、PPT、压缩包和图片，最大 50MB。
            </div>
          </div>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialog=false">取消</el-button>
        <el-button type="primary" :disabled="categories.length === 0" @click="submit">
          {{ form.id ? '保存档案' : '保存并继续配置届次' }}
        </el-button>
      </template>
    </el-dialog>

  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import api, { openProtectedFile } from '../../api'
import { ElMessage, ElMessageBox } from 'element-plus'
import { useRouter } from 'vue-router'

const router = useRouter()
const list = ref([])
const editions = ref([])
const categories = ref([])
const dialog = ref(false)
const attachmentFile = ref(null)
const attachmentFiles = ref([])
const form = ref({
  id: null, name: '', level: '校级', category: '',
  organizer: '', description: '', rules: '',
  attachmentName: null, attachmentPath: null
})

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
    organizer: '', description: '', rules: '',
    attachmentName: null, attachmentPath: null
  }
  attachmentFile.value = null
  attachmentFiles.value = []
  dialog.value = true
}
function edit(c) {
  form.value = { ...c }
  attachmentFile.value = null
  attachmentFiles.value = []
  dialog.value = true
}
function manageEditions(competition) {
  router.push({ path: '/school/editions', query: { competitionId: competition.id } })
}
async function submit() {
  if (!form.value.category) return ElMessage.warning('请选择竞赛类别')
  const wasCreate = !form.value.id
  let competitionId = form.value.id
  if (form.value.id) {
    await api.put('/competition', form.value)
  } else {
    const { data } = await api.post('/competition', form.value)
    competitionId = data.id
    form.value.id = data.id
  }
  if (attachmentFile.value) {
    const formData = new FormData()
    formData.append('file', attachmentFile.value)
    try {
      const { data } = await api.post(`/competition/${competitionId}/attachment`, formData, {
        headers: { 'Content-Type': 'multipart/form-data' }
      })
      form.value.attachmentName = data.attachmentName
      form.value.attachmentPath = data.attachmentPath
    } catch (error) {
      if (wasCreate) {
        dialog.value = false
        router.push({ path: '/school/editions', query: { competitionId, create: '1' } })
        ElMessage.error('竞赛档案已保存，但附件上传失败，请编辑档案后重新上传')
        return
      }
      throw error
    }
  }
  dialog.value = false
  if (wasCreate) {
    router.push({ path: '/school/editions', query: { competitionId, create: '1' } })
    ElMessage.success('竞赛档案已保存，请继续配置首个届次')
    return
  } else {
    ElMessage.success('竞赛信息已保存')
  }
  load()
}
function onAttachmentChange(file) {
  attachmentFile.value = file.raw
  attachmentFiles.value = [file]
}
function onAttachmentRemove() {
  attachmentFile.value = null
  attachmentFiles.value = []
}
function configureEdition(competition) {
  router.push({ path: '/school/editions', query: { competitionId: competition.id, create: '1' } })
}
function editionCount(competitionId) {
  return editions.value.filter(item => item.competitionId === competitionId).length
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
