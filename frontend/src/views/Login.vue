<template>
  <div style="min-height:100vh;display:flex;align-items:center;justify-content:center;
              background:linear-gradient(135deg,#16283C 0%,#1E4078 60%,#0E7C7B 100%);">
    <el-card style="width:420px;border-radius:14px;">
      <h2 style="text-align:center;margin:0 0 4px;color:#16283C;">高校大学生学科竞赛管理系统</h2>
      <p style="text-align:center;color:#8A94A6;font-size:13px;margin-bottom:24px;">高校校内学科竞赛管理平台</p>
      <el-form :model="form" @submit.prevent="onLogin">
        <el-form-item>
          <el-input v-model="form.username" placeholder="账号（学号/工号）" size="large" />
        </el-form-item>
        <el-form-item>
          <el-input v-model="form.password" type="password" placeholder="密码" size="large" show-password />
        </el-form-item>
        <el-button type="primary" style="width:100%;" size="large" :loading="loading" @click="onLogin">登 录</el-button>
      </el-form>
      <div v-if="showTestAccounts" class="test-account-box">
        <div class="test-account-title">点击测试账号自动填充</div>
        <div class="test-account-grid">
          <button
            v-for="account in testAccounts"
            :key="account.username"
            type="button"
            class="test-account"
            @click="fillAccount(account)"
          >
            <b>{{ account.role }}</b>
            <span>{{ account.username }} · {{ account.name }}</span>
          </button>
        </div>
        <div class="register-note">
          账号由系统管理员统一开通，本系统不开放公开注册。
        </div>
      </div>
    </el-card>
  </div>
</template>

<script setup>
import { reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import api from '../api'

const router = useRouter()
const form = reactive({ username: '', password: '' })
const loading = ref(false)
const showTestAccounts = import.meta.env.DEV
const testAccounts = []
if (import.meta.env.DEV) {
  testAccounts.push(
    { role: '学生', username: '2023001', name: '吴灼斌' },
    { role: '教师', username: 't001', name: '陈建国' },
    { role: '学院管理员', username: 'c001', name: '王教学' },
    { role: '学校管理员', username: 's001', name: '赵处长' },
    { role: '评审专家', username: 'e001', name: '周教授' },
    { role: '系统管理员', username: 'admin', name: '系统管理员' }
  )
}
const roleHomes = {
  STUDENT: '/student/dashboard',
  TEACHER: '/teacher/dashboard',
  COLLEGE_ADMIN: '/college/dashboard',
  SCHOOL_ADMIN: '/school/dashboard',
  EXPERT: '/expert/tasks',
  SYS_ADMIN: '/sys/dashboard'
}

function fillAccount(account) {
  form.username = account.username
  form.password = '1234'
  ElMessage.success(`已填充${account.role}测试账号`)
}

async function onLogin() {
  if (!form.username || !form.password) {
    ElMessage.warning('请输入账号和密码')
    return
  }
  loading.value = true
  try {
    const { data } = await api.post('/auth/login', form)
    localStorage.setItem('token', data.token)
    localStorage.setItem('user', JSON.stringify(data.user))
    ElMessage.success('登录成功，欢迎 ' + data.user.realName)
    router.push(data.user.mustChangePassword
      ? '/change-password'
      : roleHomes[data.user.userType] || '/login')
  } catch (e) {
  } finally {
    loading.value = false
  }
}
</script>

<style scoped>
.test-account-box {
  margin-top: 20px;
  padding: 13px;
  border-radius: 9px;
  background: #f4f6f9;
}
.test-account-title {
  margin-bottom: 10px;
  color: #5a6472;
  font-size: 12px;
  font-weight: 600;
}
.test-account-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 7px;
}
.test-account {
  padding: 8px 10px;
  border: 1px solid #e1e6ee;
  border-radius: 7px;
  background: #fff;
  color: #1f2937;
  font-family: inherit;
  text-align: left;
  cursor: pointer;
  transition: border-color .15s, background .15s;
}
.test-account:hover {
  border-color: #1e4078;
  background: #eef3fa;
}
.test-account b {
  display: block;
  color: #1e4078;
  font-size: 12px;
}
.test-account span {
  display: block;
  margin-top: 2px;
  color: #8a94a6;
  font-size: 11px;
}
.register-note {
  margin-top: 10px;
  padding-top: 9px;
  border-top: 1px solid #e5e9f0;
  color: #8a94a6;
  font-size: 11.5px;
}
@media (max-width: 480px) {
  .test-account-grid {
    grid-template-columns: 1fr;
  }
}
</style>
