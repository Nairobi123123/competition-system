<template>
  <div>
    <div class="panel">
      <h3>报表导出</h3>
      <p class="panel-tip">导出全校报名、名额、评分、获奖、学分和经费数据。</p>
      <ExportButtons />
    </div>

    <div class="stats">
      <div class="stat"><div class="ic ic-blue"><svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M17 21v-2a4 4 0 00-4-4H7a4 4 0 00-4 4v2"/></svg></div><div><div class="num">{{ stats.totalTeams }}</div><div class="lbl">累计报名</div></div></div>
      <div class="stat"><div class="ic ic-green"><svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M9 11l3 3L22 4"/></svg></div><div><div class="num">{{ stats.awards }}</div><div class="lbl">获奖数</div></div></div>
      <div class="stat"><div class="ic ic-teal"><svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M4 20V10M10 20V4M16 20v-8"/></svg></div><div><div class="num">{{ approvedRate }}</div><div class="lbl">审核通过率</div></div></div>
      <div class="stat"><div class="ic ic-amber"><svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><circle cx="12" cy="12" r="9"/><path d="M12 7v5l3 3"/></svg></div><div><div class="num">{{ stats.approvedTeams }}</div><div class="lbl">已推荐队伍</div></div></div>
    </div>

    <div class="grid2">
      <div class="panel">
        <h3>各学院报名分布</h3>
        <el-empty v-if="collegeEntries.length === 0" description="暂无数据" />
        <div v-for="d in collegeEntries" :key="d[0]" class="bar-row">
          <div class="lbl">{{ d[0] }}</div>
          <div class="track"><div class="fill" :style="{ width: pct(d[1], collegeMax) }"></div></div>
          <div class="v">{{ d[1] }}</div>
        </div>
      </div>
      <div class="panel">
        <h3>获奖级别分布</h3>
        <el-empty v-if="awardEntries.length === 0" description="暂无数据" />
        <div v-for="d in awardEntries" :key="d[0]" class="bar-row">
          <div class="lbl">{{ d[0] }}</div>
          <div class="track"><div class="fill" :style="{ width: pct(d[1], awardMax), background: barColor(d[0]) }"></div></div>
          <div class="v">{{ d[1] }}</div>
        </div>
        <p style="color:var(--ink-3);font-size:12px;margin-top:14px;">数据来源：竞赛业务库，实时统计。</p>
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref, computed, onMounted } from 'vue'
import api from '../../api'
import ExportButtons from '../../components/ExportButtons.vue'

const stats = ref({ totalTeams: 0, approvedTeams: 0, awards: 0, credits: 0, collegeDist: {}, awardDist: {} })
onMounted(async () => {
  const { data } = await api.get('/stats/school')
  stats.value = data
})
const collegeEntries = computed(() => Object.entries(stats.value.collegeDist || {}))
const awardEntries = computed(() => Object.entries(stats.value.awardDist || {}))
const collegeMax = computed(() => Math.max(1, ...collegeEntries.value.map(d => d[1])))
const awardMax = computed(() => Math.max(1, ...awardEntries.value.map(d => d[1])))
const approvedRate = computed(() => {
  if (!stats.value.totalTeams) return '0%'
  return Math.round(stats.value.approvedTeams / stats.value.totalTeams * 100) + '%'
})
function pct(n, max) { return Math.round(n / max * 100) + '%' }
function barColor(level) {
  if (String(level).includes('国家')) return 'var(--danger)'
  if (String(level).includes('省')) return 'var(--warn)'
  return 'var(--primary)'
}
</script>
