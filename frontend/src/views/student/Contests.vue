<template>
  <div>
    <div class="panel" style="margin-bottom:14px">
      <h3>竞赛库</h3>
      <div style="display:flex;gap:10px;flex-wrap:wrap;align-items:center">
        <el-input v-model="keyword" placeholder="搜索竞赛名称" style="width:220px" clearable @input="filter" />
        <el-select v-model="level" placeholder="级别" style="width:110px" @change="filter">
          <el-option label="全部" value="" />
          <el-option label="国家级" value="国家级" />
          <el-option label="省级" value="省级" />
          <el-option label="校级" value="校级" />
        </el-select>
        <span style="color:var(--ink-3);font-size:12.5px">共 {{ filtered.length }} 项竞赛</span>
      </div>
    </div>

    <div v-for="item in filtered" :key="item.id" class="cc" @click="openDetail(item)">
      <div class="cc-tag" :style="{ background: barColor(item.level) }"></div>
      <div class="cc-main">
        <div class="cc-title">{{ item.name }} <span class="badge" :class="levelCls(item.level)">{{ item.level }}</span></div>
        <div class="cc-meta">
          <span>{{ item.category || '学科竞赛' }}</span>
          <span>主办：{{ item.organizer || '校内竞赛管理部门' }}</span>
        </div>
      </div>
      <div class="cc-side">
        <div class="cc-deadline">{{ item.statusText }}<template v-if="item.registerEnd"> · 截止 {{ fmtTime(item.registerEnd) }}</template></div>
        <button class="btn" :class="item.canRegister ? 'btn-primary' : 'btn-ghost'" @click.stop="openDetail(item)">
          {{ item.canRegister ? '立即报名' : '查看详情' }}
        </button>
      </div>
    </div>
    <div v-if="filtered.length === 0" class="empty">没有符合筛选条件的竞赛</div>

    <el-dialog v-model="dialog" :title="detail?.name || '竞赛详情'" width="720px">
      <div v-if="detail">
        <p style="color:var(--ink-2);font-size:13.5px;line-height:1.8;margin-bottom:14px">
          {{ detail.description || '该竞赛暂未填写详细介绍。' }}
        </p>
        <div class="apply-card">
          <div class="row"><span class="k">竞赛级别</span><b>{{ detail.level }}</b></div>
          <div class="row"><span class="k">主办单位</span><b>{{ detail.organizer || '校内竞赛管理部门' }}</b></div>
        </div>
        <div v-if="detail.rules" style="margin-top:14px;padding:12px 14px;border:1px solid var(--line);border-radius:8px">
          <div style="font-weight:600;color:#16283C;margin-bottom:6px">竞赛规则</div>
          <div style="font-size:13px;color:var(--ink-2);line-height:1.75;white-space:pre-wrap">{{ detail.rules }}</div>
        </div>
        <div v-if="detail.attachmentPath" style="margin-top:14px;padding:12px 14px;border:1px solid var(--line);border-radius:8px;display:flex;align-items:center;justify-content:space-between;gap:12px">
          <div>
            <div style="font-weight:600;color:#16283C">竞赛附件</div>
            <div style="font-size:12px;color:var(--ink-3)">{{ detail.attachmentName || '竞赛附件' }}</div>
          </div>
          <button class="btn btn-sm btn-teal" @click="openProtectedFile(detail.attachmentPath)">
            查看 / 下载
          </button>
        </div>
        <h4 style="color:#16283C;margin:16px 0 10px;">赛事阶段</h4>
        <div v-for="edition in editions" :key="edition.id" class="tl-item">
          <div class="tl-dot" :class="{ done: edition.status === 'ENDED' }"></div>
          <div>
            <div style="font-size:13px;color:var(--ink-2)">{{ edition.editionName }}</div>
            <div style="font-size:12px;color:var(--ink-3)">
              {{ edition.year }} 届 · {{ editionStatus(edition.status) }}
              <template v-if="edition.registerEnd"> · 报名截止 {{ fmtTime(edition.registerEnd) }}</template>
            </div>
          </div>
        </div>
        <div v-if="editions.length === 0" class="empty">暂无届次安排</div>
      </div>
      <template #footer>
        <el-button @click="dialog=false">关闭</el-button>
        <el-button v-if="isRegistered" @click="goMyTeams">查看我的报名</el-button>
        <el-button v-else-if="openEdition" type="primary" @click="apply">立即报名</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, computed, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import api, { openProtectedFile } from '../../api'
import { fmtTime } from '../../utils/ui'

const router = useRouter()
const list = ref([])
const filtered = ref([])
const keyword = ref('')
const level = ref('')
const dialog = ref(false)
const detail = ref(null)
const editions = ref([])
const catalogItem = ref(null)

const isRegistered = computed(() => catalogItem.value?.statusText === '已报名')
const openEdition = computed(() => isRegistered.value ? null :
  editions.value.find(item => item.status === 'REGISTERING') || null)

onMounted(async () => {
  const { data } = await api.get('/competition/catalog')
  list.value = data
  filter()
})

function filter() {
  filtered.value = list.value.filter(item => {
    if (level.value && item.level !== level.value) return false
    return !keyword.value || item.name.includes(keyword.value)
  })
}

async function openDetail(item) {
  catalogItem.value = item
  const { data } = await api.get(`/student/contest/${item.id}`)
  detail.value = data.contest
  editions.value = data.editions || []
  dialog.value = true
}

function goMyTeams() {
  dialog.value = false
  router.push('/student/teams')
}

function apply() {
  if (!openEdition.value) return
  dialog.value = false
  router.push({ path: '/student/teams', query: { editionId: openEdition.value.id } })
}

function editionStatus(status) {
  return {
    REGISTERING: '报名中',
    NOT_STARTED: '未开始',
    IN_PROGRESS: '进行中',
    ENDED: '已结束'
  }[status] || '进行中'
}

function levelCls(itemLevel) {
  return { 国家级: 'b-national', 省级: 'b-province', 校级: 'b-school' }[itemLevel] || 'b-school'
}

function barColor(itemLevel) {
  return { 国家级: '#B91C1C', 省级: '#B45309', 校级: '#1E4078' }[itemLevel] || '#1E4078'
}
</script>
