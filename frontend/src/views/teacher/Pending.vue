<template>
  <div>
    <div class="panel">
      <h3>待确认的指导邀请</h3>
      <p style="color:var(--ink-3);font-size:12.5px;margin-bottom:12px;">确认指导后，报名自动进入学院审核环节。</p>
      <el-empty v-if="list.length === 0" description="暂无待确认的指导邀请" />
      <table class="tbl" v-else>
        <thead><tr><th>队伍</th><th>队长</th><th>学号</th><th>申请时间</th><th>操作</th></tr></thead>
        <tbody>
          <tr v-for="t in list" :key="t.id">
            <td><b>{{ t.teamName }}</b></td>
            <td>{{ t.leaderName }}</td>
            <td>{{ t.leaderUsername }}</td>
            <td>{{ fmtTime(t.createTime) }}</td>
            <td class="row-act">
              <button class="btn btn-sm btn-teal" @click="audit(t, true)">确认指导</button>
              <button class="btn btn-sm btn-red" @click="audit(t, false)">拒绝</button>
            </td>
          </tr>
        </tbody>
      </table>
    </div>
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import api from '../../api'
import { ElMessage, ElMessageBox } from 'element-plus'
import { fmtTime } from '../../utils/ui'

const list = ref([])
onMounted(load)
async function load() {
  const { data } = await api.get('/team/pending-teacher')
  list.value = data
}
async function audit(t, agree) {
  let reason = ''
  if (!agree) {
    const result = await ElMessageBox.prompt(
      `请输入拒绝【${t.teamName}】指导申请的原因`,
      '拒绝指导',
      { inputPlaceholder: '例如：成员信息或选题需要调整', inputValidator: value => Boolean(value?.trim()) || '请填写原因' }
    )
    reason = result.value.trim()
  } else {
    await ElMessageBox.confirm(`确认指导【${t.teamName}】吗？`, '确认指导', { type: 'warning' })
  }
  await api.post(`/team/${t.id}/confirm-teacher`, { agree: String(agree), reason })
  ElMessage.success(agree ? '已确认指导，进入学院审核' : '已拒绝该指导邀请')
  load()
}
</script>
