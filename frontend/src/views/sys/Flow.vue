<template>
  <div>
    <div class="panel">
      <h3>技术状态机（固定流程）</h3>
      <p class="panel-tip">
        只读目录版本：{{ catalog.version || '加载中' }}。审批顺序由后端状态机控制，页面不能修改状态或绕过前置条件。
      </p>
      <table class="tbl">
        <thead><tr><th>业务实体</th><th>当前状态</th><th>下一状态</th><th>执行角色</th><th>前置条件</th></tr></thead>
        <tbody>
        <tr v-for="(transition, index) in catalog.workflows || []" :key="index">
          <td><code>{{ transition.entity }}</code></td>
          <td><code>{{ transition.from }}</code></td>
          <td><code>{{ transition.to }}</code></td>
          <td>{{ transition.actor }}</td>
          <td>{{ transition.condition }}</td>
        </tr>
        </tbody>
      </table>
    </div>

    <div class="panel">
      <h3>提醒阈值</h3>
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
  const { data } = await api.get('/config/technical-catalog')
  catalog.value = data || {}
})
</script>
