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
      <h3>待办事项</h3>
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
  </div>
</template>

<script setup>
import { ref, computed, onMounted } from 'vue'
import api from '../../api'

const user = JSON.parse(localStorage.getItem('user') || '{}')
const stats = ref({ pending: 0, totalTeams: 0, works: 0, awards: 0 })
const pendingList = ref([])

const now = new Date()
const greet = now.getHours() < 12 ? '上午好' : now.getHours() < 18 ? '下午好' : '晚上好'

onMounted(async () => {
  const [s, p] = await Promise.all([api.get('/teacher/stats'), api.get('/team/pending-teacher')])
  stats.value = s.data
  pendingList.value = p.data
})
</script>
