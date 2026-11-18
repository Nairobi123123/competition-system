<template>
  <div class="panel">
    <div style="display:flex; justify-content:space-between; margin-bottom:12px;">
      <h3>经费院级审核</h3>
      <el-select v-model="selectedEditionId" placeholder="按赛事筛选" clearable filterable style="width: 260px">
        <el-option v-for="e in editionOptions" :key="e.id" :label="e.name" :value="e.id" />
      </el-select>
    </div>
    <p style="color:var(--ink-3);font-size:12.5px;margin-bottom:12px;">审核指导教师已通过的比赛经费申请，通过后将交由学校教务处终审。</p>

    <el-empty v-if="filteredList.length === 0" description="暂无待审核的经费申请" />

    <table class="tbl" v-else>
      <thead>
      <tr>
        <th>队伍名称</th>
        <th>费用类型</th>
        <th>报销金额(元)</th>
        <th>费用说明</th>
        <th>发票凭证</th>
        <th>申请时间</th>
        <th>操作</th>
      </tr>
      </thead>
      <tbody>
      <tr v-for="f in filteredList" :key="f.id">
        <td><b>{{ f.teamName || '队伍' }}</b></td>
        <td>{{ f.fundType }}</td>
        <td><strong style="color:var(--accent);font-size:16px;">¥{{ f.amount }}</strong></td>
        <td>{{ f.description }}</td>
        <td>
          <button v-if="f.invoicePath" class="btn btn-sm btn-primary" @click="openProtectedFile(f.invoicePath)">查看发票</button>
          <span v-else style="color:#999">未上传</span>
        </td>
        <td>{{ fmtTime(f.createTime) }}</td>
        <td class="row-act">
          <button class="btn btn-sm btn-teal" @click="audit(f, true)">通过</button>
          <button class="btn btn-sm btn-red" @click="audit(f, false)">驳回</button>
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
</template>

<script setup>
import { ref, computed, onMounted } from 'vue'
import api, { openProtectedFile } from '../../api'
import { ElMessage, ElMessageBox } from 'element-plus'
import { fmtTime } from '../../utils/ui'

const list = ref([])
const page = ref(1)
const size = 20
const total = ref(0)
const selectedEditionId = ref('')
const filterOptions = ref([])

// 摊平字典：每个届次一个选项，name 用 "竞赛名 · 届次名" 便于区分
const editionOptions = computed(() =>
    filterOptions.value.flatMap(c =>
        (c.editions || []).map(e => ({ id: e.id, name: `${c.name} · ${e.name}` }))
    )
)

const filteredList = computed(() => {
  if (!selectedEditionId.value) return list.value
  return list.value.filter(f => f.editionId === selectedEditionId.value)
})

onMounted(async () => {
  await load()
  await loadFilterOptions()
})

async function load() {
  const { data } = await api.get('/fund/pending-college/page', { params: { page: page.value, size } })
  list.value = data.records || []
  total.value = data.total || 0
}

async function loadFilterOptions() {
  try {
    const { data } = await api.get('/credit/competition/filter-options')
    filterOptions.value = data
  } catch (e) {
    console.error('获取竞赛级联字典失败', e)
  }
}

async function audit(item, pass) {
  let note = ''
  if (!pass) {
    const result = await ElMessageBox.prompt('请输入驳回经费申请的原因', '学院驳回',
      { inputValidator: value => Boolean(value?.trim()) || '请填写原因' })
    note = result.value.trim()
  } else {
    await ElMessageBox.confirm('确认通过该经费申请并提交学校终审吗？', '学院审核', { type: 'warning' })
  }
  await api.post(`/fund/${item.id}/audit-college`, { pass: String(pass), note })
  ElMessage.success(pass ? '已通过，进入学校终审' : '已驳回')
  load()
}
</script>
