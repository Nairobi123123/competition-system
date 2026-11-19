<template>
  <div>
    <div class="stats">
      <div class="stat">
        <div class="ic ic-blue"><svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M12 2l3 7h7l-5.5 4.5L18 21l-6-4-6 4 1.5-7.5L2 9h7z"/></svg></div>
        <div><div class="num">{{ totalCredit }}</div><div class="lbl">已获学分</div></div>
      </div>
      <div class="stat">
        <div class="ic ic-teal"><svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M9 11l3 3L22 4"/></svg></div>
        <div><div class="num">{{ pending }}</div><div class="lbl">待审核申请</div></div>
      </div>
      <div class="stat">
        <div class="ic ic-amber"><svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M12 2v20M17 6H9.5a2.5 2.5 0 000 5h5a2.5 2.5 0 010 5H6"/></svg></div>
        <div><div class="num">15</div><div class="lbl">学分上限</div></div>
      </div>
    </div>

    <div class="panel">
      <h3>学分认定规则</h3>
      <table class="tbl">
        <thead><tr><th>获奖级别与等级</th><th>可认学分</th><th>课程性质</th></tr></thead>
        <tbody>
        <tr v-for="rule in rules" :key="rule.id">
          <td>{{ rule.awardLevel }}</td>
          <td><b>{{ rule.creditValue }}</b></td>
          <td>{{ rule.remark || '创新创业实践' }}</td>
        </tr>
        </tbody>
      </table>
      <div v-if="rules.length === 0" class="empty">暂未配置学分认定规则</div>
    </div>

    <div class="panel">
      <h3>校内获奖学分申请</h3>
      <el-empty v-if="awardOptions.length === 0" description="暂无可申请学分的已核验获奖" />
      <table v-else class="tbl">
        <thead><tr><th>竞赛</th><th>队伍</th><th>获奖等级</th><th>可认学分</th><th>操作</th></tr></thead>
        <tbody>
        <tr v-for="award in awardOptions" :key="award.id">
          <td><b>{{ award.compName || award.editionName }}</b></td>
          <td>{{ award.teamName }}</td>
          <td>{{ award.awardLevel }}</td>
          <td><b>{{ award.creditValue }}</b></td>
          <td><button class="btn btn-sm btn-teal" @click="applyAwardCredit(award)">提交申请</button></td>
        </tr>
        </tbody>
      </table>
    </div>

    <div class="panel">
      <h3>我的学分申请</h3>
      <div style="text-align:right;margin-bottom:12px">
        <button class="btn btn-teal" @click="openApply">
          + 发起校外学分认定申请
        </button>
      </div>
      <el-empty v-if="apps.length === 0" description="暂无学分申请" />
      <table v-else class="tbl">
        <thead><tr><th>关联获奖 / 比赛</th><th>申请学分</th><th>当前状态</th><th>申请时间</th></tr></thead>
        <tbody>
        <tr v-for="item in apps" :key="item.id">
          <!-- 🔥 修复：调用 parseNote 来美化显示比赛名和时间 -->
          <td>{{ item.compName || item.externalCompetition || parseNote(item.auditNote) }}</td>
          <td><b>{{ item.creditApply }}</b></td>
          <td><span class="badge" :class="statusInfo(item.status).cls">{{ statusInfo(item.status).text }}</span></td>
          <td>{{ fmtTime(item.createTime) }}</td>
        </tr>
        </tbody>
      </table>
    </div>

    <el-dialog v-model="dialog" title="发起校外竞赛学分认定申请" width="540px">
      <el-form label-width="96px">
        <el-form-item label="竞赛名称" required>
          <el-input v-model="externalForm.compName" placeholder="如：全国大学生英语竞赛" />
        </el-form-item>

        <el-form-item label="获奖等级" required>
          <el-select v-model="externalForm.awardLevel" style="width:100%">
            <el-option label="国家级一等奖" value="国家级一等奖" />
            <el-option label="国家级二等奖" value="国家级二等奖" />
            <el-option label="国家级三等奖" value="国家级三等奖" />
            <el-option label="省级一等奖" value="省级一等奖" />
            <el-option label="省级二等奖" value="省级二等奖" />
            <el-option label="省级三等奖" value="省级三等奖" />
          </el-select>
        </el-form-item>

        <el-form-item label="证书上传" required>
          <el-upload :auto-upload="false" :limit="1" :on-change="onExternalFileChange">
            <el-button size="small" type="primary" plain>选择证书</el-button>
          </el-upload>
          <span v-if="externalForm.certificatePath" style="margin-left:10px;color:var(--ok);font-size:12px;">已上传</span>
        </el-form-item>

        <el-form-item label="证书获取时间" required>
          <el-date-picker
              v-model="externalForm.certDate"
              type="date"
              placeholder="选择证书上的日期"
              value-format="YYYY-MM-DD"
              style="width: 100%"
          />
        </el-form-item>

        <el-form-item label="认定说明">
          <p style="font-size:13px;color:var(--ink-3);line-height:1.7">
            校外比赛申请提交后，需依次由学院核验证书、学校终审。通过后学分正式入账。
          </p>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialog=false">取消</el-button>
        <el-button type="primary" :disabled="!canSubmitExternal" @click="submitExternalApply">提交申请</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, computed, onMounted } from 'vue'
import api from '../../api'
import { ElMessage } from 'element-plus'
import { creditStatus, fmtTime } from '../../utils/ui'

const rules = ref([])
const apps = ref([])
const awardOptions = ref([])
const dialog = ref(false)

const externalForm = ref({
  compName: '',
  awardLevel: '省级一等奖',
  certificatePath: '',
  certDate: ''
})

const totalCredit = computed(() => apps.value
    .filter(item => item.status === 'APPROVED' && item.approvedCredit)
    .reduce((sum, item) => sum + Number(item.approvedCredit), 0))
const pending = computed(() => apps.value
    .filter(item => !['APPROVED', 'REJECTED'].includes(item.status)).length)

const canSubmitExternal = computed(() => {
  return !!externalForm.value.compName &&
      !!externalForm.value.certificatePath &&
      !!externalForm.value.certDate
})

onMounted(load)

async function load() {
  const [ruleResult, appResult, awardResult] = await Promise.all([
    api.get('/student/credit-rules'),
    api.get('/credit/my'),
    api.get('/student/my-awards')
  ])
  rules.value = ruleResult.data || []
  apps.value = appResult.data || []
  awardOptions.value = (awardResult.data || [])
      .filter(item => item.status === 'APPROVED' && !item.creditApplied)
}

function openApply() {
  // 🔥 修复：重置表单时一定要把 certDate 一起清空
  externalForm.value = { compName: '', awardLevel: '省级一等奖', certificatePath: '', certDate: '' }
  dialog.value = true
}

async function onExternalFileChange(file) {
  const formData = new FormData()
  formData.append('file', file.raw)
  const { data } = await api.post('/award/certificate', formData, {
    headers: { 'Content-Type': 'multipart/form-data' }
  })
  externalForm.value.certificatePath = data.path
  ElMessage.success('证书上传成功')
}

async function submitExternalApply() {
  await api.post('/credit/apply', {
    compName: externalForm.value.compName,
    awardLevel: externalForm.value.awardLevel,
    certificatePath: externalForm.value.certificatePath,
    certDate: externalForm.value.certDate
  })
  ElMessage.success('校外学分认定申请已提交，等待学院审核')
  dialog.value = false
  load()
}

async function applyAwardCredit(award) {
  await api.post('/credit/apply', { awardId: award.id })
  ElMessage.success('学分申请已提交，等待学院审核')
  load()
}

function statusInfo(status) {
  return creditStatus(status)
}

// 🔥 新增：解析后端传回来的冗长字符串，只提取关键信息展示
function parseNote(note) {
  if (!note) return '校外个人赛'
  if (!note.includes('【校外】')) return note // 如果是校内统赛直接显示

  const parts = note.split('|')
  if (parts.length >= 3) {
    const name = parts[0].replace('【校外】', '').trim()
    const level = parts[1].trim()
    const date = parts[2].replace('证书日期:', '').trim()
    return `${name} (${level}) - 获证: ${date}`
  }
  return note
}
</script>

<style scoped>
.stats { display: flex; gap: 16px; margin-bottom: 16px; }
.stat { flex: 1; background: #fff; border-radius: 8px; padding: 16px; display: flex; align-items: center; gap: 12px; box-shadow: 0 2px 8px rgba(0,0,0,0.04); }
.stat .ic { width: 40px; height: 40px; border-radius: 8px; display: flex; align-items: center; justify-content: center; }
.stat .num { font-size: 20px; font-weight: bold; color: var(--ink); }
.stat .lbl { font-size: 12px; color: var(--ink-3); }
.ic-blue { background: #E6F0FF; color: #1E4078; }
.ic-teal { background: #E6F7F4; color: #0D9488; }
.ic-amber { background: #FEF3C7; color: #B45309; }
</style>
