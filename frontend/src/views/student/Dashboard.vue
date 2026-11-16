<template>
  <div>
    <div class="hello">
      <div>
        <h1>{{ greet }}，{{ user.realName }}</h1>
        <p>{{ summary }}</p>
      </div>
      <div style="font-size:13px;color:#9FB2C8;">{{ dateStr }}</div>
    </div>

    <div class="stats">
      <div class="stat"><div class="ic ic-blue"><svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M9 11l3 3L22 4M21 12v7a2 2 0 01-2 2H5a2 2 0 01-2-2V5a2 2 0 012-2h11"/></svg></div><div><div class="num">{{ stats.myContests }}</div><div class="lbl">我报名的竞赛</div></div></div>
      <div class="stat"><div class="ic ic-teal"><svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><circle cx="12" cy="12" r="9"/><path d="M12 7v5l3 3"/></svg></div><div><div class="num">{{ stats.inProgress }}</div><div class="lbl">进行中</div></div></div>
      <div class="stat"><div class="ic ic-amber"><svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M8 21h8M12 17v4M17 4H7v5a5 5 0 0010 0V4z"/></svg></div><div><div class="num">{{ stats.awards }}</div><div class="lbl">累计获奖</div></div></div>
      <div class="stat"><div class="ic ic-green"><svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M12 2l3 7h7l-5.5 4.5L18 21l-6-4-6 4 1.5-7.5L2 9h7z"/></svg></div><div><div class="num">{{ stats.credit }}</div><div class="lbl">已获学分</div></div></div>
    </div>

    <div style="display:flex;gap:22px;border-bottom:1px solid var(--line);margin-bottom:16px;">
      <div class="tab" :class="{on: tab==='open'}" @click="tab='open'">可报名竞赛</div>
      <div class="tab" :class="{on: tab==='mine'}" @click="tab='mine'">我的报名</div>
    </div>

    <!-- 可报名竞赛 -->
    <div v-if="tab==='open'">
      <div v-if="openContests.length" v-for="c in openContests" :key="c.id" class="cc" @click="goDetail(c.id)">
        <div class="cc-tag" :style="{background: barColor(c.level)}"></div>
        <div class="cc-main">
          <div class="cc-title">{{ c.name }} <span class="badge" :class="levelCls(c.level)">{{ c.level }}</span></div>
          <div class="cc-meta"><span>{{ c.editionName }}</span><span>{{ c.category }}</span><span>主办：{{ c.organizer }}</span></div>
        </div>
        <div class="cc-side">
          <div class="cc-deadline">截止 {{ fmtTime(c.registerEnd) }}</div>
          <button class="btn btn-primary" @click.stop="apply(c)">立即报名</button>
        </div>
      </div>
      <div v-else class="empty">暂无正在报名的竞赛</div>
    </div>

    <!-- 我的报名 -->
    <div v-if="tab==='mine'">
      <div v-if="myTeams.length" v-for="t in myTeams" :key="t.team.id" class="cc">
        <div class="cc-tag" style="background:#1E4078"></div>
        <div class="cc-main">
          <div class="cc-title">{{ t.team.teamName }} <span class="badge" :class="stCls(t.team.status).cls">{{ stCls(t.team.status).text }}</span></div>
          <div class="cc-meta"><span>队员 {{ t.memberCount }} 人</span><span>指导教师：{{ t.teacherName || '未指定' }}</span></div>
        </div>
        <div class="cc-side">
          <button class="btn btn-ghost" @click="$router.push('/student/teams')">查看详情</button>
        </div>
      </div>
      <div v-else class="empty">暂无报名记录，去竞赛库看看吧</div>
    </div>

    <!-- 竞赛详情弹窗 -->
    <el-dialog v-model="detailDialog" :title="detail?.name || '竞赛详情'" width="720px">
      <div v-if="detail">
        <p style="color:var(--ink-2);font-size:13.5px;line-height:1.8;margin-bottom:14px">{{ detail.description }}</p>
        <div style="display:grid;grid-template-columns:1fr 1fr;gap:12px;margin-bottom:14px;">
          <div class="apply-card row">
            <div style="padding:8px 0;border-bottom:1px dashed var(--line);display:flex;justify-content:space-between"><span class="k">级别</span><b>{{ detail.level }}</b></div>
          </div>
          <div style="padding:8px 0;border-bottom:1px dashed var(--line);display:flex;justify-content:space-between"><span class="k">主办</span><b>{{ detail.organizer }}</b></div>
        </div>
        <h4 style="color:#16283C;margin-bottom:10px;">赛事阶段</h4>
        <div v-for="(e,i) in detailEditions" :key="e.id" class="tl-item">
          <div class="tl-dot" :class="{done: isPast(e)}"></div>
          <div><div class="tl-time" style="font-size:13px;color:#4B5563;">{{ e.editionName }}</div><div class="tl-label" style="font-size:12px;color:#8A94A6;">{{ e.year }} 届 · {{ edStatus(e.status) }}</div></div>
        </div>
        <div v-if="detailEditions.length === 0" class="empty">暂无届次安排</div>
      </div>
      <template #footer>
        <el-button @click="detailDialog=false">关闭</el-button>
        <el-button v-if="openEditionForDetail" type="primary" @click="apply(detail)">立即报名</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, computed, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import api from '../../api'
import { ElMessage } from 'element-plus'
import { teamStatus, fmtTime } from '../../utils/ui'

const user = JSON.parse(localStorage.getItem('user') || '{}')
const router = useRouter()
const tab = ref('open')
const stats = ref({ myContests: 0, inProgress: 0, awards: 0, credit: 0 })
const contests = ref([])
const myTeams = ref([])
const detail = ref(null)
const detailEditions = ref([])
const detailDialog = ref(false)

const now = new Date()
const week = ['日','一','二','三','四','五','六'][now.getDay()]
const dateStr = `${now.getFullYear()}年${now.getMonth()+1}月${now.getDate()}日 星期${week}`
const hour = now.getHours()
const greet = hour < 12 ? '上午好' : hour < 18 ? '下午好' : '晚上好'
const summary = computed(() => `本周有 ${openContests.value.length} 项竞赛报名中`)

const openContests = computed(() => contests.value)
const openEditionForDetail = computed(() => detailEditions.value.find(e => e.status === 'REGISTERING') || null)

onMounted(async () => {
  const [s, c, t] = await Promise.all([
    api.get('/student/stats'),
    api.get('/competition/open'),
    api.get('/team/my'),
  ])
  stats.value = s.data
  contests.value = c.data
  myTeams.value = t.data
})

function levelCls(level) {
  return { '国家级': 'b-national', '省级': 'b-province', '校级': 'b-school' }[level] || 'b-school'
}
function barColor(level) {
  return { '国家级': '#B91C1C', '省级': '#B45309', '校级': '#1E4078' }[level] || '#1E4078'
}
function stCls(s) { return teamStatus(s) }
function edStatus(s) {
  return { REGISTERING: '报名中', NOT_STARTED: '未开始', IN_PROGRESS: '进行中', ENDED: '已结束' }[s] || '状态更新中'
}
function isPast(e) {
  return e.status === 'ENDED'
}

async function goDetail(id) {
  const { data } = await api.get(`/student/contest/${id}`)
  detail.value = data.contest
  detailEditions.value = data.editions || []
  detailDialog.value = true
}

async function apply(c) {
  const editionId = c.editionId || openEditionForDetail.value?.id
  if (!editionId) return ElMessage.warning('当前没有可报名的届次')
  detailDialog.value = false
  router.push({ path: '/student/teams', query: { editionId } })
}
</script>
