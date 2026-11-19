<template>
  <div>
    <div class="hello">
      <div>
        <h1>系统管理控制台</h1>
        <p>组织架构、账号、角色权限、字典、流程与系统参数维护（仅系统管理员可用）。</p>
      </div>
    </div>

    <div class="stats">
      <div class="stat"><div class="ic ic-blue"><svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M3 21h18M5 21V7l7-4 7 4v14"/></svg></div><div><div class="num">{{ stats.orgCount }}</div><div class="lbl">学院组织</div></div></div>
      <div class="stat"><div class="ic ic-teal"><svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M17 21v-2a4 4 0 00-4-4H7a4 4 0 00-4 4v2M13 7a4 4 0 11-8 0 4 4 0 018 0z"/></svg></div><div><div class="num">{{ stats.userCount }}</div><div class="lbl">师生账号</div></div></div>
      <div class="stat"><div class="ic ic-amber"><svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M17 21v-2a4 4 0 00-4-4H7a4 4 0 00-4 4v2M13 7a4 4 0 11-8 0 4 4 0 018 0z"/></svg></div><div><div class="num">6</div><div class="lbl">角色</div></div></div>
      <div class="stat"><div class="ic ic-green"><svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M4 6h16M4 12h16M4 18h10"/></svg></div><div><div class="num">5</div><div class="lbl">字典项</div></div></div>
    </div>

    <div class="panel">
      <h3>快捷入口</h3>
      <div style="display:flex;gap:10px;flex-wrap:wrap">
        <button class="btn btn-primary" @click="$router.push('/sys/org')">组织架构与账号</button>
        <button class="btn btn-primary" @click="$router.push('/sys/roles')">角色权限说明</button>
        <button class="btn btn-primary" @click="$router.push('/sys/dict')">数据字典与类别</button>
        <button class="btn btn-primary" @click="$router.push('/sys/flow')">工作流说明</button>
        <button class="btn btn-ghost" @click="$router.push('/sys/logs')">操作日志</button>
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import api from '../../api'

const stats = ref({ orgCount: 0, userCount: 0 })
onMounted(async () => {
  const [o, u] = await Promise.all([api.get('/sys/org'), api.get('/sys/users')])
  stats.value.orgCount = o.data.length
  stats.value.userCount = u.data.length
})
</script>
