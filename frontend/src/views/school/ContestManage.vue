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
              <button class="btn btn-sm btn-ghost" @click="edit(c)">编辑</button>
              <button class="btn btn-sm btn-ghost" style="color: #F56C6C;" @click="handleDelete(c)">删除</button>
            </td>
          </tr>
        </tbody>
      </table>
    </div>

    <el-dialog v-model="dialog" :title="form.id ? '编辑竞赛' : '新增竞赛'" width="520px">
      <el-form label-width="80px">
        <el-form-item label="名称" required><el-input v-model="form.name" /></el-form-item>
        <el-form-item label="级别">
          <el-select v-model="form.level" style="width:100%">
            <el-option label="国家级" value="国家级" /><el-option label="省级" value="省级" /><el-option label="校级" value="校级" />
          </el-select>
        </el-form-item>
        <el-form-item label="类别"><el-input v-model="form.category" placeholder="如 学科专业 / 创新创业" /></el-form-item>
        <el-form-item label="主办单位"><el-input v-model="form.organizer" /></el-form-item>
        <el-form-item label="简介"><el-input v-model="form.description" type="textarea" :rows="3" /></el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialog=false">取消</el-button>
        <el-button type="primary" @click="submit">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import api from '../../api'
import { ElMessage, ElMessageBox } from 'element-plus'

const list = ref([])
const dialog = ref(false)
const form = ref({ id: null, name: '', level: '校级', category: '', organizer: '', description: '' })

onMounted(load)
async function load() {
  const { data } = await api.get('/competition/all')
  list.value = data
}
function openCreate() { form.value = { id: null, name: '', level: '校级', category: '', organizer: '', description: '' }; dialog.value = true }
function edit(c) { form.value = { ...c }; dialog.value = true }
async function submit() {
  if (form.value.id) await api.put('/competition', form.value)
  else await api.post('/competition', form.value)
  ElMessage.success(form.value.id ? '竞赛信息已保存' : '竞赛已保存为草稿，请点击“发布”后学生才可见')
  dialog.value = false
  load()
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
