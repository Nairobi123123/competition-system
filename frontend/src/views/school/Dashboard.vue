<template>
  <div>
    <div class="hello">
      <div>
        <h1>全校工作台</h1>
        <p>校级审核、竞赛库维护、届次通知、规则配置与全局数据。</p>
      </div>
    </div>

    <div class="stats">
      <div class="stat"><div class="ic ic-amber"><svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M9 11l3 3L22 4"/></svg></div><div><div class="num">{{ stats.totalTeams }}</div><div class="lbl">累计报名</div></div></div>
      <div class="stat"><div class="ic ic-blue"><svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><circle cx="12" cy="9" r="6"/><path d="M9 14.5L8 21l4-2.2L16 21l1-6.5"/></svg></div><div><div class="num">{{ stats.awards }}</div><div class="lbl">已核获奖</div></div></div>
      <div class="stat"><div class="ic ic-teal"><svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M12 2v20M17 6H9.5a2.5 2.5 0 000 5h5a2.5 2.5 0 010 5H6"/></svg></div><div><div class="num">{{ stats.approvedCredits }}</div><div class="lbl">已认学分</div></div></div>
      <div class="stat"><div class="ic ic-green"><svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M4 20V10M10 20V4M16 20v-8M22 20H2"/></svg></div><div><div class="num">{{ stats.approvedTeams }}</div><div class="lbl">已推荐队伍</div></div></div>
    </div>

    <div class="panel">
      <h3>快捷入口</h3>
      <div style="display:flex;gap:10px;flex-wrap:wrap">
        <button class="btn btn-primary" @click="$router.push('/school/contests')">竞赛库维护</button>
        <button class="btn btn-primary" @click="$router.push('/school/editions')">届次与通知</button>
        <button class="btn btn-primary" @click="$router.push('/school/register')">校级审核</button>
        <button class="btn btn-ghost" @click="$router.push('/school/stats')">数据大屏</button>
        <button class="btn btn-ghost" @click="$router.push('/school/config')">规则配置</button>
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import api from '../../api'

const stats = ref({ totalTeams: 0, approvedTeams: 0, awards: 0, approvedCredits: 0 })
onMounted(async () => {
  const { data } = await api.get('/stats/school')
  stats.value = data
})
</script>
