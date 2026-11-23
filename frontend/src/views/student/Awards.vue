<template>
  <div>
    <div class="panel">
      <h3>我的获奖记录</h3>
      <el-empty v-if="list.length === 0" description="暂无获奖记录，获奖后由学校录入并核验" />
      <table class="tbl" v-else>
        <thead><tr><th>竞赛</th><th>队伍</th><th>获奖等级</th><th>核验状态</th><th>获奖证书</th></tr></thead>
        <tbody>
          <tr v-for="a in list" :key="a.id">
            <td><b>{{ a.compName || a.editionName }}</b></td>
            <td>{{ a.teamName }}</td>
            <td><span class="badge b-school">{{ a.awardLevel || a.awardRank }}</span></td>
            <td><span class="badge" :class="stCls(a.status).cls">{{ stCls(a.status).text }}</span></td>
            <td class="row-act">
              <template v-if="a.certificatePath">
                <button class="btn btn-sm btn-ghost" @click="openProtectedFile(a.certificatePath)">查看</button>
                <button class="btn btn-sm btn-teal" @click="downloadCertificate(a)">下载</button>
              </template>
              <span v-else class="muted">未上传</span>
            </td>
          </tr>
        </tbody>
      </table>
    </div>
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import api, { downloadProtectedFile, openProtectedFile } from '../../api'
import { auditStatus } from '../../utils/ui'

const list = ref([])
onMounted(async () => {
  const { data } = await api.get('/student/my-awards')
  list.value = data
})
function stCls(s) { return auditStatus(s) }

function downloadCertificate(award) {
  const match = String(award.certificatePath || '').match(/\.[a-z0-9]+$/i)
  downloadProtectedFile(award.certificatePath, `获奖证书${match ? match[0] : ''}`)
}
</script>

<style scoped>
.muted { color: var(--ink-3); font-size: 12px; }
</style>
