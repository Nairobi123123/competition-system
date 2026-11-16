<template>
  <div class="panel">
    <h3>经费校级终审</h3>
    <div style="display:flex; justify-content:space-between; align-items:center; margin-bottom:12px;">
      <div>
        <h3 style="margin:0">经费审批</h3>
        <p class="panel-tip" style="margin:0;">...</p>
      </div>
      <el-select v-model="selectedEditionId" placeholder="按赛事筛选" clearable filterable style="width: 260px">
        <el-option v-for="e in editionOptions" :key="e.id" :label="e.name" :value="e.id" />
      </el-select>
    </div>
    <p style="color:var(--ink-3);font-size:12.5px;margin-bottom:12px;">在此对学院已通过的比赛经费进行最终审核。通过后即可作为财务打款依据。</p>

    <el-empty v-if="filteredList.length === 0" description="暂无待终审的经费申请" />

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
          <a v-if="f.invoicePath" :href="'http://localhost:8080' + f.invoicePath" target="_blank" class="btn btn-sm btn-primary" style="text-decoration:none; padding:4px 8px;">查看发票</a>
          <span v-else style="color:#999">未上传</span>
        </td>
        <td>{{ fmtTime(f.createTime) }}</td>
        <td class="row-act">
          <button class="btn btn-sm btn-teal" @click="audit(f, true)">终审通过</button>
          <button class="btn btn-sm btn-red" @click="audit(f, false)">驳回</button>
        </td>
      </tr>
      </tbody>
    </table>
  </div>
</template>

<script setup>
import { ref, computed, onMounted } from 'vue'
import api from '../../api'
import { ElMessage } from 'element-plus'
import { fmtTime } from '../../utils/ui'

const list = ref([])
const selectedEditionId = ref('')
const filterOptions = ref([])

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
  const { data } = await api.get('/fund/pending-school')
  list.value = data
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
  await api.post(`/fund/${item.id}/audit-school`, { pass: String(pass) })
  ElMessage.success(pass ? '终审通过！经费已核准' : '已驳回')
  load()
}
</script>