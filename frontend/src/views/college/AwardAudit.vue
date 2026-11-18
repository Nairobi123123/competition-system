<template>
  <div>
    <div class="panel">
      <h3>获奖证书学院初核</h3>
      <p class="panel-tip">学校登记获奖后进入本环节。学院核验队伍、奖项和证书，通过后提交学校复核。</p>

      <el-empty v-if="list.length === 0" description="暂无待初核的获奖记录" />
      <table v-else class="tbl">
        <thead>
        <tr>
          <th>参赛队伍</th>
          <th>竞赛</th>
          <th>获奖等级</th>
          <th>证书</th>
          <th>登记时间</th>
          <th>操作</th>
        </tr>
        </thead>
        <tbody>
        <tr v-for="row in list" :key="row.id">
          <td><b>{{ row.teamName }}</b></td>
          <td>{{ row.editionName }}</td>
          <td>{{ row.awardLevel }}</td>
          <td>
            <button
                v-if="row.certificatePath"
                class="btn btn-sm btn-ghost"
                @click="openProtectedFile(row.certificatePath)"
            >
              查看证书
            </button>
            <span v-else class="muted">未上传</span>
          </td>
          <td>{{ fmtTime(row.createTime) }}</td>
          <td class="row-act">
            <button class="btn btn-sm btn-teal" @click="audit(row, true)">初核通过</button>
            <button class="btn btn-sm btn-red" @click="audit(row, false)">驳回</button>
          </td>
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
    </div>
  </div>
</template>

<script setup>
import { onMounted, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import api, { openProtectedFile } from '../../api'
import { fmtTime } from '../../utils/ui'

const list = ref([])
const page = ref(1)
const size = 20
const total = ref(0)

onMounted(load)

async function load() {
  const { data } = await api.get('/award/pending-college/page', { params: { page: page.value, size } })
  list.value = data.records || []
  total.value = data.total || 0
}

async function audit(row, pass) {
  let note = ''
  try {
    if (pass) {
      await ElMessageBox.confirm(`确认核验通过【${row.teamName}】的获奖证书吗？`, '学院初核', {
        type: 'warning'
      })
    } else {
      const result = await ElMessageBox.prompt('请填写驳回原因', '驳回获奖', {
        inputValidator: value => value?.trim() ? true : '请填写驳回原因'
      })
      note = result.value.trim()
    }
  } catch (e) {
    return
  }

  await api.post(`/award/${row.id}/audit-college`, { pass: String(pass), note })
  ElMessage.success(pass ? '已通过，进入学校复核' : '已驳回')
  load()
}
</script>

<style scoped>
.panel-tip { color: var(--ink-3); font-size: 12.5px; margin: -5px 0 14px; }
.muted { color: var(--ink-3); font-size: 12px; }
</style>
