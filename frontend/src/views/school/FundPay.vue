<template>
  <div class="panel">
    <div style="display:flex; justify-content:space-between; align-items:flex-start; flex-wrap:wrap; gap:12px; margin-bottom:12px;">
      <div>
        <h3 style="margin:0">财务打款总表</h3>
        <p class="panel-tip" style="margin:0;">当前为模拟支付闭环：填写账户后可标记为已支付，并保留支付时间和操作备注。</p>
      </div>

      <div style="display:flex; gap:10px;">
        <!-- 赛事筛选 -->
        <el-select v-model="selectedComp" placeholder="全部赛事" clearable filterable style="width:240px">
          <el-option v-for="c in comps" :key="c" :label="c" :value="c" />
        </el-select>
        <button class="btn btn-primary" @click="exportExcel">导出打款表 (Excel)</button>
      </div>
    </div>

    <div class="stats" style="margin-bottom: 16px;">
      <div class="stat">
        <div class="ic ic-blue"><svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M12 1v22M17 5H9.5a3.5 3.5 0 000 7h5a3.5 3.5 0 010 7H6"/></svg></div>
        <div>
          <div class="num">¥ {{ totalAmount }}</div>
          <div class="lbl">本次待打款总额</div>
        </div>
      </div>
      <div class="stat">
        <div class="ic ic-teal"><svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M17 21v-2a4 4 0 00-4-4H7a4 4 0 00-4 4v2M13 7a4 4 0 11-8 0 4 4 0 018 0z"/></svg></div>
        <div>
          <div class="num">{{ pendingList.length }}</div>
          <div class="lbl">待打款人数/队伍数</div>
        </div>
      </div>
    </div>

    <el-empty v-if="filteredList.length === 0" description="暂无符合条件的数据" />
    <table v-else class="tbl">
      <thead>
      <tr>
        <th>所属赛事</th>
        <th>队伍</th>
        <th>申请人</th>
        <th>金额</th>
        <th>开户行</th>
        <th>银行卡号</th>
        <th>状态</th>
        <th>操作</th>
      </tr>
      </thead>
      <tbody>
      <tr v-for="f in filteredList" :key="f.id">
        <td>{{ f.editionName || '未知赛事' }}</td>
        <td><b>{{ f.teamName }}</b></td>
        <td>{{ f.applicantName || '-' }}</td>
        <td><strong style="color:var(--accent)">¥{{ f.amount }}</strong></td>
        <td>{{ f.bankName || '-' }}</td>
        <td>{{ f.bankAccount || '-' }}</td>
        <td>
          <span v-if="f.status === 'PAID'" style="color:var(--ok)">已支付</span>
          <span v-else-if="f.auditNote && f.auditNote.includes('打回')" style="color:#F56C6C">已打回重填</span>
          <!-- 如果没账户，等待填写 -->
          <span v-else-if="!f.bankAccount" style="color:#F56C6C">等待学生填账户</span>
          <!-- 有账户，待打款 -->
          <span v-else style="color:var(--ok)">待打款</span>
        </td>
        <td class="row-act">
          <button
              v-if="f.status === 'APPROVED' && f.bankAccount"
              class="btn btn-sm btn-teal"
              @click="markPaid(f)"
          >
            模拟完成打款
          </button>
          <button
              v-if="f.status === 'APPROVED' && f.bankAccount"
              class="btn btn-sm btn-red"
              @click="rejectBank(f)"
          >
            卡号有误，打回
          </button>
          <span v-else style="color:#ccc;font-size:12px;">-</span>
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
</template>

<script setup>
import { ref, computed, onMounted } from 'vue'
import api from '../../api'

const list = ref([])
const page = ref(1)
const size = 20
const total = ref(0)
const selectedComp = ref('')

const comps = computed(() => {
  return [...new Set(list.value.map(f => f.editionName).filter(Boolean))]
})

const filteredList = computed(() => {
  if (!selectedComp.value) return list.value
  return list.value.filter(f => f.editionName === selectedComp.value)
})

const pendingList = computed(() => {
  return filteredList.value.filter(f => f.status === 'APPROVED')
})

const totalAmount = computed(() => {
  return pendingList.value.reduce((sum, item) => sum + Number(item.amount || 0), 0).toFixed(2)
})

onMounted(load)

async function load() {
  const { data } = await api.get('/fund/approved-list/page', { params: { page: page.value, size } })
  list.value = data.records || []
  total.value = data.total || 0
}

function exportExcel() {
  let csvContent = '\uFEFF'
  csvContent += ['赛事名称', '所属队伍', '申请人', '报销金额', '开户行', '银行卡号']
    .map(csvValue).join(',') + '\r\n'

  pendingList.value.forEach(f => {
    csvContent += [
      f.editionName || '',
      f.teamName,
      f.applicantName || '',
      f.amount,
      f.bankName || '',
      f.bankAccount || ''
    ].map(csvValue).join(',') + '\r\n'
  });

  csvContent += ['合计', '', '', '', '', ''].map(csvValue).join(',') + '\r\n'
  csvContent += ['总金额', totalAmount.value, '', '', '', ''].map(csvValue).join(',') + '\r\n'

  const blob = new Blob([csvContent], { type: 'text/csv;charset=utf-8' })
  const url = URL.createObjectURL(blob)
  const link = document.createElement('a')
  link.href = url
  link.download = '竞赛经费打款表.csv'
  document.body.appendChild(link)
  link.click()
  link.remove()
  setTimeout(() => URL.revokeObjectURL(url), 1000)
}

function csvValue(value) {
  let text = value == null ? '' : String(value)
  const trimmed = text.trimStart()
  if (/^[=+\-@\t\r]/.test(trimmed)) text = `'${text}`
  return `"${text.replaceAll('"', '""')}"`
}

async function markPaid(f) {
  const paymentNote = prompt(
    `确认模拟完成【${f.teamName}】的 ${f.amount} 元打款？可填写支付备注：`,
    '模拟打款完成'
  )
  if (paymentNote === null) return
  await api.post(`/fund/${f.id}/mark-paid`, { paymentNote })
  load()
}

async function rejectBank(f) {
  if (!confirm(`确定要打回【${f.teamName}】的打款账户吗？打回后学生需要重新填写。`)) return;

  await api.post(`/fund/${f.id}/reject-bank`)
  alert('已打回，学生端将重新显示填写入口')
  load() // 刷新表格
}
</script>

<style scoped>
.stats { display: flex; gap: 16px; }
.stat { flex: 1; background: #fff; border-radius: 8px; padding: 16px; display: flex; align-items: center; gap: 12px; box-shadow: 0 2px 8px rgba(0,0,0,0.04); }
.stat .ic { width: 40px; height: 40px; border-radius: 8px; display: flex; align-items: center; justify-content: center; }
.stat .num { font-size: 20px; font-weight: bold; color: var(--accent); }
.stat .lbl { font-size: 12px; color: var(--ink-3); }
.ic-blue { background: #E6F0FF; color: #1E4078; }
.ic-teal { background: #E6F7F4; color: #0D9488; }
</style>
