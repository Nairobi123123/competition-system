<template>
  <div>
    <div class="panel">
      <div style="display:flex;justify-content:space-between;align-items:flex-start;gap:16px">
        <div>
          <h3 style="margin:0">竞赛类别管理</h3>
          <p class="panel-tip" style="margin:5px 0 0">
            每所学校可在本页面维护自己的竞赛类别。学校管理员只能选择启用类别，历史竞赛仍会保留原类别。
          </p>
        </div>
        <button class="btn btn-primary" @click="openCreate">+ 新增类别</button>
      </div>

      <el-empty v-if="categories.length === 0" description="暂无竞赛类别，请先新增" />
      <table v-else class="tbl" style="margin-top:12px">
        <thead><tr><th>类别名称</th><th>使用竞赛数</th><th>排序</th><th>状态</th><th>更新时间</th><th>操作</th></tr></thead>
        <tbody>
        <tr v-for="category in categories" :key="category.id">
          <td><b>{{ category.name }}</b></td>
          <td>{{ category.usageCount }}</td>
          <td>{{ category.sortOrder }}</td>
          <td><span class="badge" :class="category.enabled === 1 ? 'st-pass' : 'st-info'">{{ category.enabled === 1 ? '启用' : '停用' }}</span></td>
          <td>{{ fmtTime(category.updateTime) }}</td>
          <td class="row-act">
            <button class="btn btn-sm btn-ghost" @click="openEdit(category)">编辑</button>
            <button class="btn btn-sm" :class="category.enabled === 1 ? 'btn-red' : 'btn-teal'"
                    @click="toggle(category)">
              {{ category.enabled === 1 ? '停用' : '启用' }}
            </button>
          </td>
        </tr>
        </tbody>
      </table>
    </div>

    <div class="panel">
      <h3>技术数据字典与状态码</h3>
      <p class="panel-tip">以下内容只读，用于系统维护、接口排查和状态解释；业务状态值由固定状态机控制。</p>
      <div v-for="group in groups" :key="group.code" class="dict-group">
        <div class="dict-head">
          <b>{{ group.name }}</b>
          <code>{{ group.code }}</code>
          <span v-if="group.editable" class="badge st-pending">业务可配置</span>
        </div>
        <table class="tbl">
          <thead><tr><th>值</th><th>显示名称</th><th>说明</th></tr></thead>
          <tbody>
          <tr v-for="option in group.options" :key="option.value">
            <td><code>{{ option.value }}</code></td>
            <td>{{ option.label }}</td>
            <td>{{ option.description || '—' }}</td>
          </tr>
          </tbody>
        </table>
      </div>
    </div>

    <el-dialog v-model="dialog" :title="form.id ? '编辑竞赛类别' : '新增竞赛类别'" width="440px">
      <el-form label-width="90px">
        <el-form-item label="类别名称" required>
          <el-input v-model="form.name" maxlength="32" show-word-limit />
        </el-form-item>
        <el-form-item label="排序">
          <el-input-number v-model="form.sortOrder" :min="1" :max="9999" style="width:100%" />
          <div style="font-size:12px;color:var(--ink-3);margin-top:4px">数字越小，在竞赛表单中越靠前。</div>
        </el-form-item>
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
import { fmtTime } from '../../utils/ui'

const categories = ref([])
const groups = ref([])
const dialog = ref(false)
const form = ref({ id: null, name: '', sortOrder: 100 })

onMounted(load)

async function load() {
  const [categoryResult, catalogResult] = await Promise.all([
    api.get('/sys/competition-categories'),
    api.get('/config/technical-catalog')
  ])
  categories.value = categoryResult.data || []
  groups.value = catalogResult.data.dictionaryGroups || []
}

function openCreate() {
  const maxSort = categories.value.reduce((max, item) => Math.max(max, Number(item.sortOrder || 0)), 0)
  form.value = { id: null, name: '', sortOrder: maxSort + 10 }
  dialog.value = true
}

function openEdit(category) {
  form.value = { id: category.id, name: category.name, sortOrder: category.sortOrder }
  dialog.value = true
}

async function submit() {
  const name = form.value.name.trim()
  if (name.length < 2) return ElMessage.warning('类别名称至少需要 2 个字符')
  if (form.value.id) {
    await api.put(`/sys/competition-categories/${form.value.id}`, {
      name,
      sortOrder: form.value.sortOrder
    })
    ElMessage.success('类别已更新，历史竞赛中的同名类别已同步')
  } else {
    await api.post('/sys/competition-categories', {
      name,
      sortOrder: form.value.sortOrder
    })
    ElMessage.success('类别已新增')
  }
  dialog.value = false
  load()
}

async function toggle(category) {
  const enable = category.enabled !== 1
  await ElMessageBox.confirm(
    enable
      ? `确认启用竞赛类别【${category.name}】吗？`
      : `停用后不能在新竞赛中选择【${category.name}】，已有竞赛不受影响。确认停用吗？`,
    enable ? '启用类别' : '停用类别',
    { type: 'warning' }
  )
  await api.post(`/sys/competition-categories/${category.id}/toggle?enabled=${enable}`)
  ElMessage.success(enable ? '类别已启用' : '类别已停用')
  load()
}
</script>

<style scoped>
.dict-group { margin-top:18px; border:1px solid var(--line); border-radius:10px; overflow:hidden; }
.dict-head { display:flex; align-items:center; gap:10px; padding:12px 14px; background:#f7f9fc; }
.dict-head code { color:var(--ink-3); }
</style>
