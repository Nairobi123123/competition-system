<template>
  <div>
    <div class="panel" style="display:flex;justify-content:space-between;align-items:center;padding:14px 22px;">
      <h3 style="margin:0">我的经费报销</h3>
      <button class="btn btn-primary" @click="openApply">+ 发起报销申请</button>
    </div>

    <div class="panel">
      <el-empty v-if="list.length === 0" description="暂无经费报销记录" />
      <table class="tbl" v-else>
        <thead>
        <tr>
          <th>所属队伍</th>
          <th>费用类型</th>
          <th>金额(元)</th>
          <th>说明</th>
          <th>发票凭证</th>
          <th>状态</th>
          <th>打款账户</th>
          <th>操作</th>
          <th>申请时间</th>
        </tr>
        </thead>
        <tbody>
        <tr v-for="f in list" :key="f.id">
          <td><b>{{ f.teamName || '队伍' }}</b></td>
          <td>{{ f.fundType }}</td>
          <td><strong style="color:var(--accent)">{{ f.amount }}</strong></td>
          <td>{{ f.description }}</td>
          <td>
            <button v-if="f.invoicePath" class="btn btn-sm btn-ghost" @click="openProtectedFile(f.invoicePath)">查看发票</button>
            <span v-else style="color:#999">无</span>
          </td>

          <!-- 状态列 -->
          <td>
            <div style="display: flex; flex-direction: column; gap: 4px;">
              <span class="badge" :class="displayFundStatus(f).cls">{{ displayFundStatus(f).text }}</span>
              <span v-if="f.auditNote" style="font-size:12px; color:#F56C6C;">
                {{ f.auditNote }}
              </span>
            </div>
          </td>

          <!-- 打款账户列 -->
          <td>
            <div v-if="f.bankAccount">
              <div style="font-size:12px">{{ f.bankName }}</div>
              <div style="font-size:12px;color:#666">{{ f.bankAccount }}</div>
              <div style="font-size:12px;color:var(--ok);margin-top:2px">已提交，待打款</div>
            </div>
            <span v-else-if="f.status === 'APPROVED' && isBankInfoRejected(f)" style="color:#F56C6C">账户被退回</span>
            <span v-else-if="f.status === 'APPROVED'" style="color:#F56C6C">待填写</span>
            <span v-else style="color:#ccc">-</span>
          </td>

          <!-- 操作列 -->
          <td class="row-act">
            <!-- 🔥 核心修复：支持被打回后重新填写 -->
            <button
                v-if="f.status === 'APPROVED' && (!f.bankAccount || isBankInfoRejected(f))"
                class="btn btn-sm btn-teal"
                @click="openBank(f)"
            >
              {{ f.bankAccount ? '重新填写' : '填写账户' }}
            </button>
            <button v-else-if="f.status === 'REJECTED'" class="btn btn-sm btn-primary"
                    @click="reapply(f)">重新申请</button>
            <span v-else style="font-size:12px;color:#ccc">-</span>
          </td>
          <td>{{ fmtTime(f.createTime) }}</td>
        </tr>
        </tbody>
      </table>
    </div>

    <!-- 发起报销弹窗 -->
    <el-dialog v-model="dialog" title="发起经费报销" width="520px">
      <el-form label-width="90px">
        <el-form-item label="选择队伍" required>
          <el-select v-model="form.teamId" style="width:100%" placeholder="请选择通过审核的队伍">
            <el-option v-for="t in myTeams" :key="t.id" :label="t.teamName" :value="t.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="费用类型" required>
          <el-select v-model="form.fundType" style="width:100%">
            <el-option label="报名费" value="报名费" />
            <el-option label="交通费" value="交通费" />
            <el-option label="住宿费" value="住宿费" />
            <el-option label="资料费" value="资料费" />
            <el-option label="其他" value="其他" />
          </el-select>
        </el-form-item>
        <el-form-item label="报销金额" required>
          <el-input-number v-model="form.amount" :min="1" :precision="2" style="width:100%" />
        </el-form-item>
        <el-form-item label="费用说明" required>
          <el-input v-model="form.description" type="textarea" :rows="2" placeholder="如：3人高铁票、报名费等" />
        </el-form-item>
        <el-form-item label="上传发票" required>
          <el-upload :auto-upload="false" :limit="1" :on-change="onInvoiceChange">
            <el-button size="small" type="primary" plain>选择发票图片/PDF</el-button>
          </el-upload>
          <span v-if="form.invoicePath" style="color:var(--ok);font-size:12px;margin-left:10px;">已上传</span>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialog=false">取消</el-button>
        <el-button
            type="primary"
            :disabled="!form.invoicePath || !form.description || !form.teamId || !form.amount || !form.fundType"
            @click="submit">
          提交申请
        </el-button>
      </template>
    </el-dialog>

    <!-- 填写打款账户弹窗 -->
    <el-dialog v-model="bankDialog" title="填写打款账户" width="400px">
      <el-form label-width="80px">
        <el-form-item label="开户行" required>
          <el-input v-model="bankForm.bankName" placeholder="如：中国工商银行泉州分行" />
        </el-form-item>
        <el-form-item label="银行卡号" required>
          <el-input v-model="bankForm.bankAccount" placeholder="请输入本人银行卡号" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="bankDialog=false">取消</el-button>
        <el-button type="primary" @click="submitBank">提交</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import api, { openProtectedFile } from '../../api'
import { ElMessage } from 'element-plus'
import { fundStatus, fmtTime } from '../../utils/ui'

const list = ref([])
const myTeams = ref([])
const dialog = ref(false)
const form = ref({ teamId: null, fundType: '报名费', amount: 100, description: '', invoicePath: '' })

// 打款账户弹窗状态
const bankDialog = ref(false)
const bankForm = ref({ id: null, bankName: '', bankAccount: '' })

onMounted(load)

async function load() {
  const { data: teamData } = await api.get('/team/my')
  myTeams.value = (teamData || [])
      .filter(t => t.team && ['APPROVED', 'RECOMMENDED'].includes(t.team.status))
      .map(t => t.team)

  const { data: fundData } = await api.get('/fund/my')
  list.value = fundData || []
}

function openApply() {
  form.value = { teamId: null, fundType: '报名费', amount: 100, description: '', invoicePath: '' }
  dialog.value = true
}

function reapply(fund) {
  const team = myTeams.value.find(item => item.id === fund.teamId)
  if (!team) return ElMessage.warning('原队伍当前不在可报销状态，请选择其他队伍')
  form.value = {
    teamId: fund.teamId,
    fundType: fund.fundType,
    amount: Number(fund.amount),
    description: fund.description,
    invoicePath: fund.invoicePath
  }
  dialog.value = true
}

function isBankInfoRejected(fund) {
  return fund.status === 'APPROVED' && fund.auditNote?.includes('打回')
}

function displayFundStatus(fund) {
  if (isBankInfoRejected(fund)) return { text: '打款账户被退回', cls: 'st-reject' }
  if (fund.status === 'APPROVED' && !fund.bankAccount) {
    return { text: '已终审，待填写账户', cls: 'st-pending' }
  }
  if (fund.status === 'APPROVED' && fund.bankAccount) {
    return { text: '待财务打款', cls: 'st-pass' }
  }
  return fundStatus(fund.status)
}

async function onInvoiceChange(file) {
  const formData = new FormData()
  formData.append('file', file.raw)
  const { data } = await api.post('/award/certificate', formData, {
    headers: { 'Content-Type': 'multipart/form-data' }
  })
  form.value.invoicePath = data.path
  ElMessage.success('发票上传成功')
}

async function submit() {
  await api.post('/fund/apply', form.value)
  ElMessage.success('报销申请已提交，等待教师审批')
  dialog.value = false
  load()
}

// 打开填写账户弹窗
function openBank(f) {
  bankForm.value = { id: f.id, bankName: f.bankName || '', bankAccount: f.bankAccount || '' }
  bankDialog.value = true
}

// 提交打款账户
async function submitBank() {
  if (!bankForm.value.bankName || !bankForm.value.bankAccount) return ElMessage.warning('请填写完整账户信息')
  await api.post(`/fund/${bankForm.value.id}/bank-info`, {
    bankName: bankForm.value.bankName,
    bankAccount: bankForm.value.bankAccount
  })
  ElMessage.success('打款账户已提交')
  bankDialog.value = false
  load()
}

</script>
