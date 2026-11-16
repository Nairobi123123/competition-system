<template>
  <div>
    <div class="panel">
      <h3>指导成果（所指导学生获奖）</h3>
      <el-empty v-if="list.length === 0" description="暂无获奖记录" />
      <table class="tbl" v-else>
        <thead><tr><th>队伍</th><th>获奖等级</th><th>核验状态</th><th>录入时间</th></tr></thead>
        <tbody>
          <tr v-for="a in list" :key="a.id">
            <td><b>{{ a.teamName }}</b></td>
            <td><span class="badge b-province">{{ a.awardLevel || a.awardRank }}</span></td>
            <td><span class="badge" :class="stCls(a.status).cls">{{ stCls(a.status).text }}</span></td>
            <td>{{ fmtTime(a.createTime) }}</td>
          </tr>
        </tbody>
      </table>
      <p style="color:var(--ink-3);font-size:12.5px;margin-top:12px;">指导工作量与奖励核算见三期规划（经费与工作量模块）。</p>
    </div>
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import api from '../../api'
import { auditStatus, fmtTime } from '../../utils/ui'

const list = ref([])
onMounted(async () => {
  const { data } = await api.get('/teacher/achievements')
  list.value = data
})
function stCls(s) { return auditStatus(s) }
</script>
