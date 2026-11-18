<template>
  <div>
    <div class="hello">
      <div>
        <h1>全校工作台</h1>
        <p>校级审核、竞赛库维护、届次通知、规则配置与全局数据。</p>
      </div>
    </div>

    <div class="panel">
      <div style="display:flex;justify-content:space-between;align-items:center;gap:12px">
        <div>
          <h3 style="margin:0">我的待办</h3>
          <p class="panel-tip" style="margin:4px 0 0">按当前业务状态实时计算，处理完成后自动减少。</p>
        </div>
        <button class="btn btn-sm btn-ghost" @click="loadDashboard">刷新待办</button>
      </div>
      <el-empty v-if="todoItems.every(item => item.count === 0)" description="当前没有需要学校管理员处理的事项" />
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
      <div class="stat"><div class="ic ic-amber"><svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M9 11l3 3L22 4"/></svg></div><div><div class="num">{{ stats.totalTeams }}</div><div class="lbl">累计报名</div></div></div>
      <div class="stat"><div class="ic ic-blue"><svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><circle cx="12" cy="9" r="6"/><path d="M9 14.5L8 21l4-2.2L16 21l1-6.5"/></svg></div><div><div class="num">{{ stats.awards }}</div><div class="lbl">已核获奖</div></div></div>
      <div class="stat"><div class="ic ic-teal"><svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M12 2v20M17 6H9.5a2.5 2.5 0 000 5h5a2.5 2.5 0 010 5H6"/></svg></div><div><div class="num">{{ stats.approvedCredits }}</div><div class="lbl">已认学分</div></div></div>
      <div class="stat"><div class="ic ic-green"><svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M4 20V10M10 20V4M16 20v-8M22 20H2"/></svg></div><div><div class="num">{{ stats.approvedTeams }}</div><div class="lbl">已推荐队伍</div></div></div>
      <div class="stat"><div class="ic ic-amber"><svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M9 11l3 3L22 4"/></svg></div><div><div class="num">{{ stats.pendingSchool }}</div><div class="lbl">待校级推荐</div></div></div>
      <div class="stat"><div class="ic ic-blue"><svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M12 6v6l4 2"/><circle cx="12" cy="12" r="9"/></svg></div><div><div class="num">{{ stats.inReviewTeams }}</div><div class="lbl">作品评审中</div></div></div>
    </div>

    <div class="panel">
      <h3>快捷入口</h3>
      <div style="display:flex;gap:10px;flex-wrap:wrap">
        <button class="btn btn-primary" @click="$router.push('/school/contests')">竞赛库维护</button>
        <button class="btn btn-primary" @click="$router.push('/school/editions')">届次与通知</button>
        <button class="btn btn-primary" @click="$router.push('/school/register')">校级审核</button>
        <button class="btn btn-ghost" @click="$router.push('/school/stats')">数据大屏</button>
        <button class="btn btn-ghost" @click="$router.push('/school/config')">规则说明</button>
      </div>
    </div>

    <div class="panel">
      <div style="display:flex;justify-content:space-between;align-items:center;gap:12px;">
        <div>
          <h3 style="margin:0">截止与待办提醒</h3>
          <p class="panel-tip" style="margin:4px 0 0;">系统每天自动执行；也可手动触发一次。同一业务同一天不会重复发送。</p>
        </div>
        <button class="btn btn-teal" @click="runReminders">立即执行提醒</button>
      </div>
      <el-empty v-if="reminderLogs.length === 0" description="暂无提醒记录" />
      <div v-for="log in reminderLogs.slice(0, 6)" :key="log.id" class="member-row">
        <div class="av" style="background:var(--primary)">提</div>
        <div class="info"><b>{{ log.reminderType }}</b><small>{{ log.message }}</small></div>
        <span style="color:var(--ink-3);font-size:12px">{{ fmtTime(log.createTime) }}</span>
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref, computed, onMounted } from 'vue'
import api from '../../api'
import { ElMessage } from 'element-plus'
import { fmtTime } from '../../utils/ui'

const stats = ref({
  totalTeams: 0, approvedTeams: 0, pendingSchool: 0,
  pendingReviewAssignment: 0, inReviewTeams: 0, waitingWorkTeams: 0,
  awards: 0, approvedCredits: 0, pendingAwardSchool: 0,
  pendingCreditSchool: 0, pendingFundSchool: 0, pendingFundPayment: 0
})
const reminderLogs = ref([])
const todoItems = computed(() => [
  { label: '作品待分配评审', count: Number(stats.value.pendingReviewAssignment || 0), path: '/school/register?tab=assign' },
  { label: '评审完成待校级推荐', count: Number(stats.value.pendingSchool || 0), path: '/school/register?tab=recommend' },
  { label: '获奖信息待校级复核', count: Number(stats.value.pendingAwardSchool || 0), path: '/school/award' },
  { label: '学分申请待学校终审', count: Number(stats.value.pendingCreditSchool || 0), path: '/school/credit' },
  { label: '经费申请待学校终审', count: Number(stats.value.pendingFundSchool || 0), path: '/school/fund' },
  { label: '已审批经费待打款', count: Number(stats.value.pendingFundPayment || 0), path: '/school/fund-pay' }
])

onMounted(loadDashboard)

async function loadDashboard() {
  const [statsResult, reminderResult] = await Promise.all([
    api.get('/stats/school'),
    api.get('/reminder/logs')
  ])
  stats.value = statsResult.data
  reminderLogs.value = reminderResult.data || []
}

async function runReminders() {
  const { data } = await api.post('/reminder/run')
  const total = Object.entries(data || {})
      .filter(([key]) => !['errors', 'skipped'].includes(key))
      .reduce((sum, [, value]) => sum + Number(value || 0), 0)
  ElMessage.success(`提醒执行完成，本次发送 ${total} 条`)
  const result = await api.get('/reminder/logs')
  reminderLogs.value = result.data || []
}
</script>

<style scoped>
.todo-list { display:grid; gap:10px; margin-top:12px; }
.todo-row { display:flex; align-items:center; justify-content:space-between; gap:12px; padding:11px 13px; border:1px solid var(--line); border-radius:8px; background:#fbfcfe; }
.todo-row small { display:block; margin-top:3px; color:var(--ink-3); }
.todo-row .btn:disabled { opacity:.45; cursor:not-allowed; }
</style>
