<template>
  <div>
    <div class="panel">
      <h3>我指导的队伍（{{ list.length }} 支）</h3>
      <el-empty v-if="list.length === 0" description="暂无指导队伍" />
      <table class="tbl" v-else>
        <thead><tr><th>队伍</th><th>队长</th><th>人数</th><th>当前状态</th></tr></thead>
        <tbody>
          <tr v-for="t in list" :key="t.id">
            <td><b>{{ t.teamName }}</b></td>
            <td>{{ (t.members || []).find(m => m.roleInTeam === 'LEADER')?.realName || '—' }}</td>
            <td>{{ t.memberCount }} 人</td>
            <td><span class="badge" :class="stCls(t.status).cls">{{ stCls(t.status).text }}</span></td>
          </tr>
        </tbody>
      </table>
    </div>
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import api from '../../api'
import { teamStatus } from '../../utils/ui'

const list = ref([])
onMounted(async () => {
  const { data } = await api.get('/teacher/my-teams')
  list.value = data
})
function stCls(s) { return teamStatus(s) }
</script>
