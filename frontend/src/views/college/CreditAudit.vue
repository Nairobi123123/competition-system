<template>
  <div>
    <div class="panel">
      <h3>学分院级审核</h3>
      <p style="color:var(--ink-3);font-size:12.5px;margin-bottom:12px;">审核学生学分认定申请，通过后进入教务处终审。</p>

      <el-empty v-if="list.length === 0" description="暂无待审核学分申请" />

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
          <td><b>{{ c.creditApply }}</b></td>
          <td class="row-act">
            <!-- 🔥 新增：查看详情按钮 -->
            <button class="btn btn-sm btn-ghost" @click="showDetail(c)">查看详情</button>
            <button class="btn btn-sm btn-teal" @click="audit(c, true)">通过</button>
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
    <el-dialog v-model="detailDialog" title="学分申请详情" width="500px">
      <div v-if="currentItem" class="apply-card">
        <div class="row"><span class="k">学生姓名</span><b>{{ currentItem.studentName }} ({{ currentItem.studentUsername }})</b></div>
        <div class="row"><span class="k">申请类型</span><b>{{ currentItem.teamName ? '校内统赛' : '校外个人赛' }}</b></div>
        <div class="row"><span class="k">申请学分</span><b style="color:var(--accent)">{{ currentItem.creditApply }} 分</b></div>

        <!-- 校外申请：展示学生填写的比赛信息 -->
        <template v-if="!currentItem.teamName">
          <div class="row"><span class="k">比赛信息</span><b>{{ creditMeta(currentItem).name }}</b></div>
          <div class="row"><span class="k">获奖等级</span><b>{{ creditMeta(currentItem).level }}</b></div>
          <div class="row"><span class="k">获证时间</span><b>{{ creditMeta(currentItem).date }}</b></div>
        </template>
        <!-- 校内申请：展示关联奖项 -->
        <template v-else>
          <div class="row"><span class="k">关联奖项</span><b>{{ currentItem.award }}</b></div>
        </template>

        <div class="row" style="margin-top: 16px; border-top: 1px solid #eee; padding-top: 16px;">
          <span class="k">核验证书</span>
          <div style="flex:1;">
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
  const { data } = await api.get('/credit/pending-college/page', { params: { page: page.value, size } })
  list.value = data.records || []
  total.value = data.total || 0
}

function showDetail(item) {
  currentItem.value = item
  detailDialog.value = true
}

// 解析备注里的文字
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
    const result = await ElMessageBox.prompt('请输入驳回学分申请的原因', '学分驳回',
      { inputValidator: value => Boolean(value?.trim()) || '请填写原因' })
    note = result.value.trim()
  } else {
    await ElMessageBox.confirm('确认通过该学分申请并提交学校终审吗？', '学院审核', { type: 'warning' })
  }
  await api.post(`/credit/${c.id}/audit-college`, { pass: String(pass), note })
  ElMessage.success(pass ? '已通过，进入教务处终审' : '已驳回')
  load()
}
</script>

<style scoped>
.panel-tip { color: var(--ink-3); font-size: 12.5px; margin: -5px 0 14px; }
.apply-card .row { display: flex; margin-bottom: 12px; font-size: 14px; }
.apply-card .k { width: 80px; color: var(--ink-3); }
.apply-card b { color: var(--ink); font-weight: 600; }
</style>
