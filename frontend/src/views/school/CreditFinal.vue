<template>
  <div>
    <div class="panel">
      <h3>学分终审与发放</h3>
      <p style="color:var(--ink-3);font-size:12.5px;margin-bottom:12px;">审核学院已通过的学分申请，核对证书无误后，终审通过将直接发放学分至学生账户。</p>

      <el-empty v-if="list.length === 0" description="暂无待终审学分申请" />

      <table class="tbl" v-else>
        <thead>
        <tr>
          <th>学生</th>
          <th>学号</th>
          <th>申请类型</th>
          <th>申请学分</th>
          <th>操作</th>
        </tr>
        </thead>
        <tbody>
        <tr v-for="c in list" :key="c.id">
          <td><b>{{ c.studentName }}</b></td>
          <td>{{ c.studentUsername }}</td>
          <td>
            <span v-if="c.teamName">{{ c.teamName }} (统赛)</span>
            <span v-else style="color:var(--primary);">校外个人赛</span>
          </td>
          <td><b style="color:var(--accent)">{{ c.creditApply }}</b></td>
          <td class="row-act">
            <!-- 🔥 新增：学校端也必须能查看到详情和证书 -->
            <button class="btn btn-sm btn-ghost" @click="showDetail(c)">查看详情</button>
            <button class="btn btn-sm btn-teal" @click="audit(c, true)">终审通过</button>
            <button class="btn btn-sm btn-red" @click="audit(c, false)">驳回</button>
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

    <!-- 🔥 详情弹窗 -->
    <el-dialog v-model="detailDialog" title="学分终审详情" width="500px">
      <div v-if="currentItem" class="apply-card">
        <div class="row"><span class="k">学生姓名</span><b>{{ currentItem.studentName }} ({{ currentItem.studentUsername }})</b></div>
        <div class="row"><span class="k">申请类型</span><b>{{ currentItem.teamName ? '校内统赛' : '校外个人赛' }}</b></div>
        <div class="row"><span class="k">申请学分</span><b style="color:var(--accent)">{{ currentItem.creditApply }} 分</b></div>

        <template v-if="!currentItem.teamName">
          <div class="row"><span class="k">比赛信息</span><b>{{ creditMeta(currentItem).name }}</b></div>
          <div class="row"><span class="k">获奖等级</span><b>{{ creditMeta(currentItem).level }}</b></div>
          <div class="row"><span class="k">获证时间</span><b>{{ creditMeta(currentItem).date }}</b></div>
        </template>
        <template v-else>
          <div class="row"><span class="k">关联队伍</span><b>{{ currentItem.teamName }}</b></div>
          <div class="row"><span class="k">关联奖项</span><b>{{ currentItem.award }}</b></div>
        </template>

        <div class="row" style="margin-top: 16px; border-top: 1px solid #eee; padding-top: 16px;">
          <span class="k">核验证书</span>
          <div style="flex:1;">
            <!-- 🔥 检查这里，确保变量名是 currentItem.certificatePath -->
            <button
                v-if="currentItem.certificatePath"
                class="btn btn-sm btn-primary"
                @click="openProtectedFile(currentItem.certificatePath)"
            >
              点击查看原件
            </button>
            <span v-else style="color:#F56C6C;">未查询到证书路径</span>
          </div>
        </div>
      </div>
      <template #footer>
        <el-button @click="detailDialog = false">关闭</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import api, { openProtectedFile } from '../../api'
import { ElMessage, ElMessageBox } from 'element-plus'

const list = ref([])
const page = ref(1)
const size = 20
const total = ref(0)
const detailDialog = ref(false)
const currentItem = ref(null)

onMounted(load)

async function load() {
  // 调用学校端的待终审接口
  const { data } = await api.get('/credit/pending-school/page', { params: { page: page.value, size } })
  list.value = data.records || []
  total.value = data.total || 0
}

function showDetail(item) {
  currentItem.value = item
  detailDialog.value = true
}

function parseNote(note) {
  if (!note) return { name: '-', level: '-', date: '-' }
  if (!note.includes('【校外】')) return { name: note, level: '-', date: '-' }
  const parts = note.split('|')
  if (parts.length >= 3) {
    return {
      name: parts[0].replace('【校外】', '').trim(),
      level: parts[1].trim(),
      date: parts[2].replace('证书日期:', '').trim()
    }
  }
  return { name: note, level: '-', date: '-' }
}

function creditMeta(item) {
  const legacy = parseNote(item?.auditNote)
  return {
    name: item?.externalCompetition || legacy.name,
    level: item?.externalAwardLevel || legacy.level,
    date: item?.certificateDate || legacy.date
  }
}

async function audit(c, pass) {
  let note = ''
  if (!pass) {
    const result = await ElMessageBox.prompt('请输入驳回学分申请的原因', '学分终审驳回',
      { inputValidator: value => Boolean(value?.trim()) || '请填写原因' })
    note = result.value.trim()
  } else {
    await ElMessageBox.confirm('确认终审通过并正式认定学分吗？', '学分终审', { type: 'warning' })
  }
  await api.post(`/credit/${c.id}/audit-school`, { pass: String(pass), note })
  ElMessage.success(pass ? '终审通过，学分已正式下发！' : '已驳回')
  load()
}
</script>

<style scoped>
.panel-tip { color: var(--ink-3); font-size: 12.5px; margin: -5px 0 14px; }
.apply-card .row { display: flex; margin-bottom: 12px; font-size: 14px; }
.apply-card .k { width: 80px; color: var(--ink-3); }
.apply-card b { color: var(--ink); font-weight: 600; }
</style>
