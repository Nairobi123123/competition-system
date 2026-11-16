<template>
  <el-card>
    <h3 style="margin:0 0 16px;">获奖校级认定（自动发放学分）</h3>
    <el-table :data="list" stripe>
      <el-table-column prop="teamName" label="参赛队伍" min-width="160" />
      <el-table-column prop="awardLevel" label="奖项" />
      <el-table-column prop="awardRank" label="等级" width="100" />
      <el-table-column label="操作" width="250">
        <template #default="{ row }">
          <el-button size="small" type="success" @click="audit(row, true)">认定通过（发学分）</el-button>
          <el-button size="small" type="danger" @click="audit(row, false)">驳回</el-button>
        </template>
      </el-table-column>
    </el-table>
  </el-card>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import api from '../../api'
import { ElMessage } from 'element-plus'
const list = ref([])
async function load() { const { data } = await api.get('/award/pending-school'); list.value = data }
onMounted(load)
async function audit(row, pass) {
  // 调用后端的审核接口，后端内部会自动下发学分
  await api.post(`/award/${row.id}/audit-school`, { pass: String(pass) })
  ElMessage.success(pass ? '认定通过，对应学分已自动发放给团队成员！' : '已驳回')
  load()
}
</script>