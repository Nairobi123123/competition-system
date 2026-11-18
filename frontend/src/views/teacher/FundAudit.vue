<template>
  <div>
    <div class="panel">
      <h3>经费报销审批</h3>
      <p style="color:var(--ink-3);font-size:12.5px;margin-bottom:12px;">审核你指导的队伍提交的比赛经费报销申请。</p>

      <el-empty v-if="list.length === 0" description="暂无待审批的经费申请" />

      <table class="tbl" v-else>
        <thead>
        <tr>
          <th>队伍名称</th>
          <th>费用类型</th>
          <th>报销金额(元)</th>
          <th>费用说明</th>
          <th>发票凭证</th>
          <th>申请时间</th>
          <th>操作</th>
        </tr>
        </thead>
        <tbody>
        <tr v-for="f in list" :key="f.id">
          <td><b>{{ f.teamName || '队伍' }}</b></td>
          <td>{{ f.fundType }}</td>
          <td><strong style="color:var(--accent);font-size:16px;">¥{{ f.amount }}</strong></td>
          <td>{{ f.description }}</td>
          <td>
            <!-- 点击可以查看发票原件 -->
            <button v-if="f.invoicePath" class="btn btn-sm btn-primary" @click="openProtectedFile(f.invoicePath)">查看发票</button>
            <span v-else style="color:#999">未上传</span>
          </td>
          <td>{{ fmtTime(f.createTime) }}</td>
          <td class="row-act">
            <button class="btn btn-sm btn-teal" @click="audit(f, true)">通过</button>
            <button class="btn btn-sm btn-red" @click="audit(f, false)">驳回</button>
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
import { ref, onMounted } from 'vue'
import api, { openProtectedFile } from '../../api'
import { ElMessage, ElMessageBox } from 'element-plus'
import { fmtTime } from '../../utils/ui'

const list = ref([])
const page = ref(1)
const size = 20
const total = ref(0)

onMounted(load)

async function load() {
  // 调用教师端的待审批接口
  const { data } = await api.get('/fund/pending-teacher/page', { params: { page: page.value, size } })
  list.value = data.records || []
  total.value = data.total || 0
}

async function audit(item, pass) {
  let note = ''
  if (!pass) {
    const result = await ElMessageBox.prompt('请输入驳回经费申请的原因', '教师驳回',
      { inputValidator: value => Boolean(value?.trim()) || '请填写原因' })
    note = result.value.trim()
  } else {
    await ElMessageBox.confirm('确认通过该经费申请并提交学院审核吗？', '教师审核', { type: 'warning' })
  }
  await api.post(`/fund/${item.id}/audit-teacher`, { pass: String(pass), note })
  ElMessage.success(pass ? '审批通过，已进入学院审核' : '已驳回')
  load()
}
</script>
