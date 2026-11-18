<template>
  <div>
    <div class="panel">
      <h3>本院报表导出</h3>
      <p class="panel-tip">仅导出本学院授权范围内的数据。</p>
      <ExportButtons />
    </div>

    <div class="stats">
      <div class="stat"><div class="ic ic-blue"><svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M17 21v-2a4 4 0 00-4-4H7a4 4 0 00-4 4v2"/></svg></div><div><div class="num">{{ stats.total }}</div><div class="lbl">累计报名</div></div></div>
      <div class="stat"><div class="ic ic-green"><svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M9 11l3 3L22 4"/></svg></div><div><div class="num">{{ stats.awards }}</div><div class="lbl">已核获奖</div></div></div>
      <div class="stat"><div class="ic ic-amber"><svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><circle cx="12" cy="12" r="9"/><path d="M12 7v5l3 3"/></svg></div><div><div class="num">{{ stats.pendingCollege }}</div><div class="lbl">待审报名</div></div></div>
    </div>

    <div class="panel">
      <h3>各竞赛报名分布（本学院）</h3>
      <el-empty v-if="distEntries.length === 0" description="暂无报名数据" />
      <div v-for="d in distEntries" :key="d[0]" class="bar-row">
        <div class="lbl">{{ d[0] }}</div>
        <div class="track"><div class="fill" :style="{ width: pct(d[1]) }"></div></div>
        <div class="v">{{ d[1] }}</div>
      </div>
      <p style="color:var(--ink-3);font-size:12px;margin-top:14px;">数据来源：竞赛业务库，实时统计。</p>
    </div>
  </div>
</template>

<script setup>
import { ref, computed, onMounted } from 'vue'
import api from '../../api'
import ExportButtons from '../../components/ExportButtons.vue'

const stats = ref({ total: 0, pendingCollege: 0, awards: 0, distribution: {} })
onMounted(async () => {
  const { data } = await api.get('/stats/college')
  stats.value = data
})
const distEntries = computed(() => Object.entries(stats.value.distribution || {}))
const max = computed(() => Math.max(1, ...distEntries.value.map(d => d[1])))
function pct(n) { return Math.round(n / max.value * 100) + '%' }
</script>
