<template>
  <div>
    <div class="hello">
      <div>
        <h1>{{ greet }}，{{ user.realName }}</h1>
        <p>{{ stats.pending }} 支队伍等待您确认指导关系；指导中 {{ stats.totalTeams }} 支队伍。</p>
      </div>
    </div>

    <div class="stats">
      <div class="stat"><div class="ic ic-amber"><svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M12 8v4l3 3"/></svg></div><div><div class="num">{{ stats.pending }}</div><div class="lbl">待确认队伍</div></div></div>
      <div class="stat"><div class="ic ic-blue"><svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><circle cx="9" cy="8" r="3.5"/><path d="M2.5 20c0-3.3 2.9-5.5 6.5-5.5s6.5 2.2 6.5 5.5"/></svg></div><div><div class="num">{{ stats.totalTeams }}</div><div class="lbl">指导中队伍</div></div></div>
      <div class="stat"><div class="ic ic-teal"><svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M12 20h9M16.5 3.5a2.12 2.12 0 013 3L7 19l-4 1 1-4L16.5 3.5z"/></svg></div><div><div class="num">{{ stats.works }}</div><div class="lbl">已提交作品</div></div></div>
      <div class="stat"><div class="ic ic-green"><svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><circle cx="12" cy="9" r="6"/><path d="M9 14.5L8 21l4-2.2L16 21l1-6.5"/></svg></div><div><div class="num">{{ stats.awards }}</div><div class="lbl">累计指导获奖</div></div></div>
    </div>

    <div class="panel">
      <h3>快捷入口</h3>
      <div style="display:flex;gap:10px;flex-wrap:wrap">
        <button class="btn btn-primary" @click="$router.push('/teacher/pending')">待确认队伍</button>
        <button class="btn btn-primary" @click="$router.push('/teacher/teams')">我的指导队伍</button>
        <button class="btn btn-primary" @click="$router.push('/teacher/works')">作品进度</button>
        <button class="btn btn-ghost" @click="$router.push('/teacher/achievements')">指导成果</button>
      </div>
    </div>

    <div class="panel">
      <h3>我的待办</h3>
      <el-empty v-if="todoItems.every(item => item.count === 0)" description="当前没有需要处理的待办" />
      <div v-else class="todo-list">
        <div v-for="item in todoItems" :key="item.label" class="todo-row">
          <div><b>{{ item.label }}</b><small>{{ item.count }} 项待处理</small></div>
          <button class="btn btn-sm btn-teal" :disabled="item.count === 0"
                  @click="$router.push(item.path)">去处理</button>
        </div>
      </div>
    </div>

    <div class="panel">
      <h3>待确认指导明细</h3>
      <el-empty v-if="pendingList.length === 0" description="暂无待办，一切顺利" />
      <table class="tbl" v-else>
        <thead><tr><th>队伍</th><th>队长</th><th>操作</th></tr></thead>
        <tbody>
          <tr v-for="t in pendingList" :key="t.id">
            <td><b>{{ t.teamName }}</b></td>
            <td>{{ t.leaderName }}</td>
            <td class="row-act"><button class="btn btn-sm btn-teal" @click="$router.push('/teacher/pending')">去处理</button></td>
          </tr>
        </tbody>
      </table>
    </div>

    <div class="panel">
      <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:10px">
        <h3 style="margin:0">已退回待学生修改</h3>
        <span style="color:var(--ink-3);font-size:12.5px">共 {{ returnedList.length }} 支</span>
      </div>
      <el-empty v-if="returnedList.length === 0" description="暂无已退回队伍" />
      <table v-else class="tbl">
        <thead><tr><th>队伍</th><th>当前状态</th><th>退回原因</th></tr></thead>
        <tbody>
        <tr v-for="team in returnedList" :key="team.teamId">
          <td><b>{{ team.teamName }}</b></td>
          <td><span class="badge st-reject">已退回</span></td>
          <td>{{ team.rejectReason || '等待学生查看' }}</td>
        </tr>
        </tbody>
      </table>
    </div>
  </div>
</template>

<script setup>
import { ref, computed, onMounted } from 'vue'
import api from '../../api'

const user = JSON.parse(localStorage.getItem('user') || '{}')
const stats = ref({
  pending: 0, totalTeams: 0, returned: 0,
  works: 0, awards: 0, pendingFund: 0
})
const pendingList = ref([])
const returnedList = ref([])
const todoItems = computed(() => [
  { label: '指导邀请待确认', count: Number(stats.value.pending || 0), path: '/teacher/pending' },
  { label: '经费申请待审批', count: Number(stats.value.pendingFund || 0), path: '/teacher/fund' }
])

const now = new Date()
const greet = now.getHours() < 12 ? '上午好' : now.getHours() < 18 ? '下午好' : '晚上好'

onMounted(async () => {
  const [s, p, works] = await Promise.all([
    api.get('/teacher/stats'),
    api.get('/team/pending-teacher'),
    api.get('/teacher/works')
  ])
  stats.value = s.data
  pendingList.value = p.data
  returnedList.value = (works.data || []).filter(team => team.teamStatus === 'REJECTED')
})
</script>

<style scoped>
.todo-list { display:grid; gap:10px; margin-top:12px; }
.todo-row { display:flex; align-items:center; justify-content:space-between; gap:12px; padding:11px 13px; border:1px solid var(--line); border-radius:8px; background:#fbfcfe; }
.todo-row small { display:block; margin-top:3px; color:var(--ink-3); }
.todo-row .btn:disabled { opacity:.45; cursor:not-allowed; }
</style>
