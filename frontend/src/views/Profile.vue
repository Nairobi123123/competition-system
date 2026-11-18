<template>
  <div>
    <div class="profile-hero">
      <div class="avatar">{{ (profile.realName || '用').charAt(0) }}</div>
      <div>
        <h2>{{ profile.realName || '个人中心' }}</h2>
        <p>{{ roleName }} · {{ profile.collegeName || '未绑定学院' }}</p>
      </div>
    </div>

    <div class="profile-grid">
      <div class="panel">
        <div class="panel-head">
          <h3>账号资料</h3>
          <span class="tip">身份和组织信息由管理员维护</span>
        </div>
        <div class="info-grid">
          <div><span>账号</span><b>{{ profile.username || '—' }}</b></div>
          <div><span>姓名</span><b>{{ profile.realName || '—' }}</b></div>
          <div><span>角色</span><b>{{ roleName }}</b></div>
          <div><span>账号状态</span><b>{{ profile.status === 1 ? '正常' : '已停用' }}</b></div>
          <div><span>学院</span><b>{{ profile.collegeName || '—' }}</b></div>
          <div><span>专业</span><b>{{ profile.major || '—' }}</b></div>
          <div v-if="profile.userType === 'STUDENT'"><span>年级</span><b>{{ profile.grade || '—' }}</b></div>
          <div v-if="profile.userType === 'STUDENT'"><span>班级</span><b>{{ profile.className || '—' }}</b></div>
          <div><span>创建时间</span><b>{{ fmtTime(profile.createTime) }}</b></div>
        </div>
      </div>

      <div class="panel">
        <div class="panel-head">
          <h3>联系方式</h3>
          <button class="btn btn-primary" :loading="saving" @click="saveContact">保存</button>
        </div>
        <el-form label-position="top">
          <el-form-item label="手机号">
            <el-input v-model="form.phone" maxlength="20" placeholder="选填" />
          </el-form-item>
          <el-form-item label="邮箱">
            <el-input v-model="form.email" maxlength="64" placeholder="选填" />
          </el-form-item>
        </el-form>
        <p class="tip">手机号和邮箱可以自行修改，其他身份信息不能自行变更。</p>
      </div>
    </div>

    <div class="panel">
      <div class="panel-head">
        <div>
          <h3>账号安全</h3>
          <p class="tip">修改密码后，其他设备上的旧登录状态会立即失效。</p>
        </div>
        <button class="btn btn-teal" @click="openPassword">修改密码</button>
      </div>
    </div>

    <el-dialog v-model="passwordDialog" title="修改密码" width="440px">
      <el-form label-width="90px">
        <el-form-item label="原密码" required>
          <el-input v-model="passwordForm.oldPassword" type="password" show-password />
        </el-form-item>
        <el-form-item label="新密码" required>
          <el-input v-model="passwordForm.newPassword" type="password" show-password
                    placeholder="8 至 32 位" />
        </el-form-item>
        <el-form-item label="确认密码" required>
          <el-input v-model="passwordForm.confirmPassword" type="password" show-password />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="passwordDialog=false">取消</el-button>
        <el-button type="primary" :loading="passwordSaving" @click="changePassword">
          确认修改
        </el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { reactive, ref, onMounted, computed } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import api from '../api'
import { fmtTime } from '../utils/ui'

const router = useRouter()
const profile = ref({})
const saving = ref(false)
const form = reactive({ phone: '', email: '' })
const passwordDialog = ref(false)
const passwordSaving = ref(false)
const passwordForm = reactive({ oldPassword: '', newPassword: '', confirmPassword: '' })

const roleName = computed(() => ({
  STUDENT: '学生',
  TEACHER: '指导教师',
  COLLEGE_ADMIN: '学院管理员',
  SCHOOL_ADMIN: '学校管理员',
  EXPERT: '评审专家',
  SYS_ADMIN: '系统管理员'
}[profile.value.userType] || profile.value.userType || '用户'))

onMounted(load)

async function load() {
  const { data } = await api.get('/profile')
  profile.value = data
  form.phone = data.phone || ''
  form.email = data.email || ''
}

async function saveContact() {
  saving.value = true
  try {
    const { data } = await api.put('/profile', form)
    profile.value = data
    form.phone = data.phone || ''
    form.email = data.email || ''
    ElMessage.success('联系方式已保存')
  } finally {
    saving.value = false
  }
}

function openPassword() {
  Object.assign(passwordForm, { oldPassword: '', newPassword: '', confirmPassword: '' })
  passwordDialog.value = true
}

async function changePassword() {
  if (!passwordForm.oldPassword) return ElMessage.warning('请输入原密码')
  if (passwordForm.newPassword.length < 8 || passwordForm.newPassword.length > 32) {
    return ElMessage.warning('新密码长度应为 8 至 32 位')
  }
  if (passwordForm.newPassword !== passwordForm.confirmPassword) {
    return ElMessage.warning('两次输入的新密码不一致')
  }
  passwordSaving.value = true
  try {
    await api.post('/auth/change-password', {
      oldPassword: passwordForm.oldPassword,
      newPassword: passwordForm.newPassword
    })
    ElMessage.success('密码修改成功，请重新登录')
    localStorage.clear()
    router.replace('/login')
  } finally {
    passwordSaving.value = false
  }
}
</script>

<style scoped>
.profile-hero { display:flex; align-items:center; gap:16px; padding:22px; margin-bottom:16px; border-radius:12px; color:#fff; background:linear-gradient(120deg,#16283c,#1e4078); }
.profile-hero .avatar { width:58px; height:58px; border-radius:50%; display:grid; place-items:center; font-size:24px; font-weight:700; background:#0e7c7b; }
.profile-hero h2 { margin:0 0 5px; }
.profile-hero p { margin:0; color:#cbd5e1; }
.profile-grid { display:grid; grid-template-columns:1.4fr 1fr; gap:16px; }
.panel-head { display:flex; justify-content:space-between; align-items:flex-start; gap:10px; margin-bottom:14px; }
.panel-head h3 { margin:0; }
.info-grid { display:grid; grid-template-columns:repeat(2,minmax(0,1fr)); gap:12px; }
.info-grid div { padding:10px 12px; border-radius:7px; background:#f4f7fb; }
.info-grid span { display:block; color:var(--ink-3); font-size:12px; margin-bottom:4px; }
.info-grid b { color:var(--ink); font-size:14px; }
.tip { color:var(--ink-3); font-size:12.5px; margin:0; }
@media (max-width: 900px) { .profile-grid { grid-template-columns:1fr; } }
</style>
