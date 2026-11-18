<template>
  <div>
    <div class="hello">
      <div>
        <h1>{{ collegeLabel }}工作台</h1>
        <p>学院层面报名审核、获奖核验、学分和经费院级审核。</p>
      </div>
    </div>

    <div class="stats">
      <div class="stat"><div class="ic ic-amber"><svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M9 11l3 3L22 4"/></svg></div><div><div class="num">{{ stats.total }}</div><div class="lbl">累计报名</div></div></div>
      <div class="stat"><div class="ic ic-blue"><svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><circle cx="12" cy="9" r="6"/><path d="M9 14.5L8 21l4-2.2L16 21l1-6.5"/></svg></div><div><div class="num">{{ stats.pendingCollege }}</div><div class="lbl">待审报名</div></div></div>
      <div class="stat"><div class="ic ic-teal"><svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M12 2v20M17 6H9.5a2.5 2.5 0 000 5h5a2.5 2.5 0 010 5H6"/></svg></div><div><div class="num">{{ pendingAward }}</div><div class="lbl">待核证书</div></div></div>
      <div class="stat"><div class="ic ic-green"><svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M4 20V10M10 20V4M16 20v-8M22 20H2"/></svg></div><div><div class="num">{{ stats.awards }}</div><div class="lbl">已核获奖</div></div></div>
    </div>

    <div class="panel">
      <h3>快捷入口</h3>
      <div style="display:flex;gap:10px;flex-wrap:wrap">
        <button class="btn btn-primary" @click="$router.push('/college/register')">报名审核</button>
        <button class="btn btn-primary" @click="$router.push('/college/award')">获奖核验</button>
        <button class="btn btn-primary" @click="$router.push('/college/credit')">学分审核</button>
        <button class="btn btn-primary" @click="$router.push('/college/fund')">经费审核</button>
        <button class="btn btn-ghost" @click="$router.push('/college/stats')">本院统计</button>
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref, onMounted, computed } from 'vue'
import api from '../../api'

const stats = ref({ total: 0, pendingCollege: 0, awards: 0 })
const pendingAward = ref(0)
const user = JSON.parse(localStorage.getItem('user') || '{}')
const collegeLabel = computed(() => user.collegeName || '学院')

onMounted(async () => {
  const [s, a] = await Promise.all([api.get('/stats/college'), api.get('/award/pending-college')])
  stats.value = s.data
  pendingAward.value = a.data.length
})
</script>
