<template>
  <div>
    <!-- 组织架构面板保持原样 -->
    <div class="panel">
      <h3>组织架构（学校—学院—专业）</h3>
      <div style="font-size:14px;font-weight:600;color:var(--primary);padding:6px 0;border-bottom:1px solid var(--line)">泉州信息工程学院</div>
      <div v-for="o in org" :key="o.id" style="margin-top:10px">
        <div style="font-size:13.5px;font-weight:600;padding:5px 8px;background:#F0F4FA;border-radius:6px">{{ o.name }}</div>
        <div style="padding:6px 0 2px 18px;color:var(--ink-2);font-size:13px">
          <span v-for="m in o.majors" :key="m" style="display:inline-block;margin:4px 6px 0 0;padding:2px 10px;border:1px solid var(--line);border-radius:20px">{{ m }}</span>
        </div>
      </div>
    </div>

    <div class="panel">
      <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:12px;flex-wrap:wrap;gap:10px;">
        <h3 style="margin:0">账号管理</h3>

        <div style="display:flex;gap:8px;align-items:center;">
          <!-- 1. 关键字搜索 -->
          <el-input v-model="searchKeyword" placeholder="搜姓名/学号" clearable style="width:150px" />

          <!-- 2. 角色筛选 -->
          <el-select v-model="typeFilter" style="width:130px" placeholder="角色" clearable>
            <el-option label="全部角色" value="" />
            <el-option label="学生" value="STUDENT" />
            <el-option label="教师" value="TEACHER" />
            <el-option label="学院管理员" value="COLLEGE_ADMIN" />
            <el-option label="学校管理员" value="SCHOOL_ADMIN" />
            <el-option label="评审专家" value="EXPERT" />
          </el-select>

          <!-- 3. 专业/学院筛选 -->
          <el-input v-model="searchMajor" placeholder="搜学院/部门" clearable style="width:150px" />

          <button class="btn btn-primary" @click="openCreate">+ 新增账号</button>
        </div>
      </div>

      <!-- 表格展示 -->
      <table class="tbl">
        <thead>
        <tr>
          <th>姓名</th><th>学号/工号</th><th>角色</th><th>学院/专业</th><th>状态</th><th>操作</th>
        </tr>
        </thead>
        <tbody>
        <tr v-for="u in filteredUsers" :key="u.id">
          <td><b>{{ u.realName }}</b></td>
          <td>{{ u.username }}</td>
          <td>{{ roleName(u.userType) }}</td>
          <td>{{ u.major || '—' }}<span v-if="u.grade"> · {{ u.grade }}级</span></td>
          <td>
              <span class="badge" :class="u.status === 1 ? 'st-pass' : 'st-reject'">
                {{ u.status === 1 ? '正常' : '已停用' }}
              </span>
          </td>
          <td class="row-act">
            <button class="btn btn-sm btn-ghost" @click="toggle(u)">{{ u.status === 1 ? '停用' : '启用' }}</button>
            <button class="btn btn-sm btn-ghost" @click="resetPwd(u)">重置密码</button>
          </td>
        </tr>
        <!-- 无数据提示 -->
        <tr v-if="filteredUsers.length === 0">
          <td colspan="6" style="text-align:center;color:#999;padding:20px;">暂无符合条件的数据</td>
        </tr>
        </tbody>
      </table>
    </div>

    <el-dialog v-model="dialog" title="新增账号" width="480px">
      <el-form label-width="80px">
        <el-form-item label="姓名"><el-input v-model="form.realName" /></el-form-item>
        <el-form-item label="学号/工号"><el-input v-model="form.username" /></el-form-item>
        <el-form-item label="角色">
          <el-select v-model="form.userType" style="width:100%">
            <el-option label="学生" value="STUDENT" /><el-option label="教师" value="TEACHER" /><el-option label="学院管理员" value="COLLEGE_ADMIN" /><el-option label="学校管理员" value="SCHOOL_ADMIN" /><el-option label="评审专家" value="EXPERT" /><el-option label="系统管理员" value="SYS_ADMIN" />
          </el-select>
        </el-form-item>
        <el-form-item label="所属学院">
          <el-select v-model="form.collegeId" clearable style="width:100%">
            <el-option v-for="o in org" :key="o.id" :label="o.name" :value="o.id" />
          </el-select>
        </el-form-item>
        <el-form-item v-if="form.userType === 'STUDENT'" label="年级">
          <el-input v-model="form.grade" placeholder="如 2023" />
        </el-form-item>
        <el-form-item label="专业/部门"><el-input v-model="form.major" /></el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialog=false">取消</el-button>
        <el-button type="primary" @click="create">创建</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, onMounted, watch, computed } from 'vue'
import api from '../../api'
import { ElMessage, ElMessageBox } from 'element-plus'

const org = ref([])
const users = ref([])

// 筛选相关变量
const searchKeyword = ref('') // 姓名/学号
const typeFilter = ref('') // 角色
const searchMajor = ref('') // 专业/学院

const dialog = ref(false)
const form = ref({ realName: '', username: '', userType: 'STUDENT', collegeId: null, grade: '', major: '' })

// 初始化加载数据
onMounted(async () => {
  const [o, u] = await Promise.all([api.get('/sys/org'), api.get('/sys/users')])
  org.value = o.data
  users.value = u.data
})

watch(typeFilter, async v => {
  const { data } = await api.get('/sys/users', { params: { type: v || undefined } })
  users.value = data
})

const filteredUsers = computed(() => {
  return users.value.filter(u => {
    // 1. 姓名或学号模糊匹配
    const matchKeyword = !searchKeyword.value ||
        (u.realName && u.realName.includes(searchKeyword.value)) ||
        (u.username && u.username.includes(searchKeyword.value))

    // 2. 角色匹配（如果使用了后端 watch，这里可能会重复过滤，但为了保证立刻响应，加上更稳）
    const matchType = !typeFilter.value || u.userType === typeFilter.value

    // 3. 学院/专业模糊匹配
    const matchMajor = !searchMajor.value ||
        (u.major && u.major.includes(searchMajor.value))

    return matchKeyword && matchType && matchMajor
  })
})

function roleName(t) {
  return { STUDENT: '学生', TEACHER: '指导教师', COLLEGE_ADMIN: '学院管理员', SCHOOL_ADMIN: '学校管理员', EXPERT: '评审专家', SYS_ADMIN: '系统管理员' }[t] || t
}

async function toggle(u) {
  await api.post(`/sys/user/${u.id}/toggle?status=${u.status === 1 ? 0 : 1}`)
  ElMessage.success('已切换状态')
  const { data } = await api.get('/sys/users')
  users.value = data
}

async function resetPwd(u) {
  const { data } = await api.post(`/sys/user/${u.id}/reset-pwd`)
  await ElMessageBox.alert(
    `临时密码：${data.temporaryPassword}\n请安全告知用户，并要求首次登录后立即修改。`,
    '密码已重置',
    { type: 'warning' }
  )
}

function openCreate() {
  form.value = { realName: '', username: '', userType: 'STUDENT', collegeId: null, grade: '', major: '' };
  dialog.value = true
}

async function create() {
  const created = await api.post('/sys/user', form.value)
  if (created.data.temporaryPassword) {
    await ElMessageBox.alert(
      `初始密码：${created.data.temporaryPassword}\n请安全告知用户，并要求首次登录后立即修改。`,
      '账号已创建',
      { type: 'success' }
    )
  } else {
    ElMessage.success('账号已创建')
  }
  dialog.value = false
  const refreshed = await api.get('/sys/users')
  users.value = refreshed.data
}
</script>
