<template>
  <div>
    <div class="panel">
      <h3>操作日志与审计</h3>
      <el-empty v-if="list.length === 0" description="暂无日志" />
      <table class="tbl" v-else>
        <thead><tr><th>时间</th><th>操作人</th><th>模块</th><th>动作</th><th>结果</th></tr></thead>
        <tbody>
          <tr v-for="l in list" :key="l.id">
            <td>{{ fmtTime(l.createTime) }}</td>
            <td>{{ l.userName }}</td>
            <td>{{ l.bizType }}</td>
            <td>{{ l.detail || l.action }}</td>
            <td><span class="badge st-pass">成功</span></td>
          </tr>
        </tbody>
      </table>
      <el-pagination
          v-if="total > size"
          v-model:current-page="page"
          :page-size="size"
          :total="total"
          layout="prev, pager, next, total"
          style="margin-top:16px;justify-content:flex-end"
          @current-change="load"
      />
      <p style="color:var(--ink-3);font-size:12.5px;margin-top:12px;">关键业务操作与审批留痕，数据变更可追溯（需求文档安全要求章节）。</p>
    </div>
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import api from '../../api'
import { fmtTime } from '../../utils/ui'

const list = ref([])
const page = ref(1)
const size = 20
const total = ref(0)
onMounted(load)
async function load() {
  const { data } = await api.get('/sys/logs/page', { params: { page: page.value, size } })
  list.value = data.records || []
  total.value = data.total || 0
}
</script>
