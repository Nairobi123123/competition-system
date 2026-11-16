<template>
  <div>
    <div class="panel">
      <h3>我的获奖记录</h3>
      <el-empty v-if="list.length === 0" description="暂无获奖记录，获奖后由学校录入并核验" />
      <table class="tbl" v-else>
        <thead><tr><th>竞赛</th><th>队伍</th><th>获奖等级</th><th>核验状态</th></tr></thead>
        <tbody>
          <tr v-for="a in list" :key="a.id">
            <td><b>{{ a.compName || a.editionName }}</b></td>
            <td>{{ a.teamName }}</td>
            <td><span class="badge b-school">{{ a.awardLevel || a.awardRank }}</span></td>
            <td><span class="badge" :class="stCls(a.status).cls">{{ stCls(a.status).text }}</span></td>
          </tr>
        </tbody>
      </table>
    </div>
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import api from '../../api'
import { auditStatus } from '../../utils/ui'

const list = ref([])
onMounted(async () => {
  const { data } = await api.get('/student/my-awards')
  list.value = data
})
function stCls(s) { return auditStatus(s) }
</script>
