<template>
  <div>
    <div class="hello">
      <div>
        <h1>{{ collegeLabel }}工作台</h1>
        <p>学院层面报名审核、获奖核验、学分和经费院级审核。</p>
      </div>
    </div>

    <div class="panel">
      <h3>待办事项</h3>
      <el-empty v-if="todoItems.every(item => item.count === 0)" description="当前没有待办事项" />
      <div v-else class="todo-list">
        <div v-for="item in todoItems" :key="item.label" class="todo-row">
          <div>
            <b>{{ item.label }}</b>
            <small>{{ item.count }} 项待处理</small>
          </div>
          <button class="btn btn-sm btn-teal" :disabled="item.count === 0"
                  @click="$router.push(item.path)">去处理</button>
        </div>
      </div>
    </div>

    <div class="stats">
      <div class="stat"><div class="ic ic-amber"><svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M9 11l3 3L22 4"/></svg></div><div><div class="num">{{ stats.total }}</div><div class="lbl">累计报名</div></div></div>
      <div class="stat"><div class="ic ic-blue"><svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><circle cx="12" cy="9" r="6"/><path d="M9 14.5L8 21l4-2.2L16 21l1-6.5"/></svg></div><div><div class="num">{{ stats.pendingCollege }}</div><div class="lbl">待审报名</div></div></div>
      <div class="stat"><div class="ic ic-teal"><svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M12 2v20M17 6H9.5a2.5 2.5 0 000 5h5a2.5 2.5 0 010 5H6"/></svg></div><div><div class="num">{{ stats.pendingAward }}</div><div class="lbl">待核证书</div></div></div>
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

const stats = ref({
  total: 0, pendingCollege: 0, pendingAward: 0,
  pendingCredit: 0, pendingFund: 0, awards: 0
})
const user = JSON.parse(localStorage.getItem('user') || '{}')
const collegeLabel = computed(() => user.collegeName || '学院')
const todoItems = computed(() => [
  { label: '报名审核', count: Number(stats.value.pendingCollege || 0), path: '/college/register' },
  { label: '获奖核验', count: Number(stats.value.pendingAward || 0), path: '/college/award' },
  { label: '学分院级审核', count: Number(stats.value.pendingCredit || 0), path: '/college/credit' },
  { label: '经费院级审核', count: Number(stats.value.pendingFund || 0), path: '/college/fund' }
])

onMounted(async () => {
  const { data: s } = await api.get('/stats/college')
  stats.value = s
})
</script>

<style scoped>
.todo-list { display:grid; gap:10px; }
.todo-row { display:flex; align-items:center; justify-content:space-between; gap:12px; padding:11px 13px; border:1px solid var(--line); border-radius:8px; background:#fbfcfe; }
.todo-row small { display:block; margin-top:3px; color:var(--ink-3); }
.todo-row .btn:disabled { opacity:.45; cursor:not-allowed; }
</style>
