<template>
  <div class="password-page">
    <el-card class="password-card">
      <h2>首次登录修改密码</h2>
      <p>当前账号使用统一初始密码，请修改后才能进入系统。</p>
      <el-form label-position="top">
        <el-form-item label="原密码">
          <el-input v-model="form.oldPassword" type="password" show-password />
        </el-form-item>
        <el-form-item label="新密码">
          <el-input v-model="form.newPassword" type="password" show-password
                    placeholder="8 至 32 位" />
        </el-form-item>
        <el-form-item label="确认新密码">
          <el-input v-model="form.confirmPassword" type="password" show-password />
        </el-form-item>
        <el-button type="primary" class="submit" :loading="saving" @click="submit">
          修改密码
        </el-button>
      </el-form>
    </el-card>
  </div>
</template>

<script setup>
import { reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import api from '../api'

const router = useRouter()
const saving = ref(false)
const form = reactive({ oldPassword: '', newPassword: '', confirmPassword: '' })

async function submit() {
  if (!form.oldPassword) return ElMessage.warning('请输入原密码')
  if (form.newPassword.length < 8 || form.newPassword.length > 32) {
    return ElMessage.warning('新密码长度应为 8 至 32 位')
  }
  if (form.newPassword !== form.confirmPassword) {
    return ElMessage.warning('两次输入的新密码不一致')
  }
  saving.value = true
  try {
    await api.post('/auth/change-password', {
      oldPassword: form.oldPassword,
      newPassword: form.newPassword
    })
    ElMessage.success('密码修改成功，请重新登录')
    localStorage.clear()
    router.replace('/login')
  } finally {
    saving.value = false
  }
}
</script>

<style scoped>
.password-page {
  min-height: 100vh;
  display: grid;
  place-items: center;
  background: linear-gradient(135deg, #16283c 0%, #1e4078 60%, #0e7c7b 100%);
}
.password-card { width: 440px; border-radius: 14px; }
.password-card h2 { margin: 0 0 8px; color: #16283c; }
.password-card p { margin: 0 0 22px; color: #8a94a6; font-size: 13px; }
.submit { width: 100%; }
</style>
