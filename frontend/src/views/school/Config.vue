<template>
  <div>
    <div class="panel">
      <h3>业务取值</h3>
      <p class="panel-tip">
        目录版本：{{ catalog.version || '加载中' }}。竞赛类别由系统管理员维护，其他业务值由系统固定。
      </p>
      <div class="value-grid">
        <div v-for="group in catalog.dictionaryGroups || []" :key="group.code" class="value-card">
          <b>{{ group.name }}</b>
          <div class="value-options">
            <span v-for="option in group.options" :key="option.value" class="badge st-info">{{ option.label }}</span>
          </div>
        </div>
      </div>
    </div>

    <div v-for="workflow in catalog.workflows || []" :key="workflow.key" class="panel">
      <h3>{{ workflow.name }}</h3>
      <table class="tbl">
        <thead><tr><th>步骤</th><th>处理角色</th><th>操作</th><th>前置条件</th></tr></thead>
        <tbody>
        <tr v-for="step in workflow.steps" :key="step.order">
          <td>{{ step.order }}</td>
          <td><b>{{ step.actor }}</b></td>
          <td>{{ step.action }}</td>
          <td>{{ step.condition }}</td>
        </tr>
        </tbody>
      </table>
    </div>

    <div class="panel">
      <h3>关键业务规则</h3>
      <div class="rule-list">
        <div v-for="rule in catalog.rules || []" :key="rule.key" class="rule-row">
          <b>{{ rule.title }}</b>
          <span>{{ rule.description }}</span>
        </div>
      </div>
    </div>

    <div class="panel">
      <h3>提醒阈值</h3>
      <p class="panel-tip">这些是当前系统实际执行的提醒时间，不是可在线修改的审批时限。</p>
      <table class="tbl">
        <thead><tr><th>提醒类型</th><th>触发阈值</th></tr></thead>
        <tbody>
        <tr v-for="rule in catalog.reminderRules || []" :key="rule.name">
          <td>{{ rule.name }}</td><td>{{ rule.threshold }}</td>
        </tr>
        </tbody>
      </table>
    </div>
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import api from '../../api'

const catalog = ref({})
onMounted(async () => {
  const { data } = await api.get('/config/business-catalog')
  catalog.value = data || {}
})
</script>

<style scoped>
.value-grid { display:grid; grid-template-columns:repeat(auto-fit,minmax(220px,1fr)); gap:12px; margin-top:12px; }
.value-card { padding:13px; border:1px solid var(--line); border-radius:9px; background:#fbfcfe; }
.value-options { display:flex; flex-wrap:wrap; gap:6px; margin-top:9px; }
.rule-list { display:grid; gap:10px; margin-top:12px; }
.rule-row { display:grid; gap:4px; padding:11px 13px; border:1px solid var(--line); border-radius:8px; background:#fbfcfe; }
.rule-row span { color:var(--ink-2); font-size:13px; line-height:1.7; }
</style>
