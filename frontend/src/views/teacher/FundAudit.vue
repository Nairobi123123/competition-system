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
            <a v-if="f.invoicePath" :href="'http://localhost:8080' + f.invoicePath" target="_blank" class="btn btn-sm btn-primary" style="text-decoration:none; padding:4px 8px;">查看发票</a>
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
    </div>
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import api from '../../api'
import { ElMessage } from 'element-plus'
import { fmtTime } from '../../utils/ui'

const list = ref([])

onMounted(load)

async function load() {
  // 调用教师端的待审批接口
  const { data } = await api.get('/fund/pending-teacher')
  list.value = data
}

async function audit(item, pass) {
  await api.post(`/fund/${item.id}/audit-teacher`, { pass: String(pass) })
  ElMessage.success(pass ? '审批通过，已进入学院审核' : '已驳回')
  load()
}
</script>