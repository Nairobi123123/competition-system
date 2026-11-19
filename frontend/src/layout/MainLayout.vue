<template>
  <div>
    <!-- 侧边栏 -->
    <aside class="sidebar">
      <div class="brand">
        <div class="brand-mark">竞</div>
        <div>
          <div class="brand-name">学科竞赛管理</div>
          <div class="brand-sub">高校校内竞赛管理平台</div>
        </div>
      </div>
      <nav class="nav">
        <template v-for="m in menus" :key="m.label">
          <div v-if="m.sec" class="nav-sec">{{ m.sec }}</div>
          <router-link v-else :to="m.path" class="nav-item" :class="{ active: isActive(m.path) }" :title="m.label">
            <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" v-html="m.icon"></svg>
            {{ m.label }}
            <span v-if="m.badge" class="num">{{ m.badge }}</span>
          </router-link>
        </template>
      </nav>
    </aside>

    <!-- 主区 -->
    <div class="main-area">
      <header class="topbar">
        <div class="crumb">{{ roleSection }} / <b>{{ pageTitle }}</b></div>
        <div class="top-right">
          <span class="role-tag">{{ roleName }}</span>
          <div class="avatar">
            <div class="dot">{{ avatarChar }}</div>
            <div class="who">{{ user.realName }}<small>{{ userSub }}</small></div>
          </div>
          <el-button size="small" plain @click="openPasswordDialog">修改密码</el-button>
          <el-button size="small" plain @click="logout">退出</el-button>
        </div>
      </header>
      <div class="content">
        <router-view />
      </div>
    </div>

    <el-dialog v-model="passwordDialog" title="修改密码" width="440px">
      <el-form label-width="90px">
        <el-form-item label="原密码" required>
          <el-input v-model="passwordForm.oldPassword" type="password" show-password placeholder="请输入原密码" />
        </el-form-item>
        <el-form-item label="新密码" required>
          <el-input v-model="passwordForm.newPassword" type="password" show-password placeholder="8 至 32 位" />
        </el-form-item>
        <el-form-item label="确认密码" required>
          <el-input v-model="passwordForm.confirmPassword" type="password" show-password placeholder="再次输入新密码" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="passwordDialog=false">取消</el-button>
        <el-button type="primary" :loading="passwordSaving" @click="submitPasswordChange">确认修改</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, computed, onMounted, onUnmounted } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import api from '../api'
import { ElMessage } from 'element-plus'
import { loadStatusCatalog } from '../utils/statusCatalog'
import { roleProfiles } from '../config/roleCatalog'

const route = useRoute()
const router = useRouter()
const user = JSON.parse(localStorage.getItem('user') || '{}')
const unread = ref(0)
const passwordDialog = ref(false)
const passwordSaving = ref(false)
const passwordForm = ref({ oldPassword: '', newPassword: '', confirmPassword: '' })

const roleMap = {
  STUDENT: {
    menus: [
      { path: '/student/dashboard', label: '工作台', icon: '<path d="M3 12l9-9 9 9M5 10v10h14V10"/>' },
      { path: '/student/contests', label: '竞赛库', icon: '<rect x="3" y="4" width="18" height="16" rx="2"/><path d="M3 9h18M9 4v16"/>' },
      { path: '/student/teams', label: '我的队伍', icon: '<circle cx="9" cy="8" r="3.5"/><path d="M2.5 20c0-3.3 2.9-5.5 6.5-5.5s6.5 2.2 6.5 5.5"/>' },
      { path: '/student/submit', label: '作品提交', icon: '<path d="M12 16V4M12 4l-4 4M12 4l4 4M4 20h16"/>' },
      { path: '/student/awards', label: '我的获奖', icon: '<circle cx="12" cy="9" r="6"/><path d="M9 14.5L8 21l4-2.2L16 21l-1-6.5"/>' },
      { path: '/student/credits', label: '学分认定', icon: '<path d="M4 19V5M4 19h16M8 15l3-4 3 2 4-6"/>' },
      { path: '/student/fund', label: '经费报销', icon: '<path d="M12 1v22M17 5H9.5a3.5 3.5 0 000 7h5a3.5 3.5 0 010 7H6"/>' },
      { path: '/student/messages', label: '消息通知', icon: '<path d="M18 8a6 6 0 10-12 0c0 7-3 9-3 9h18s-3-2-3-9M10.3 21a2 2 0 003.4 0"/>', badge: unread },
    ]
  },
  TEACHER: {
    menus: [
      { path: '/teacher/dashboard', label: '工作台', icon: '<path d="M3 12l9-9 9 9M5 10v10h14V10"/>' },
      { path: '/teacher/pending', label: '待确认队伍', icon: '<circle cx="9" cy="8" r="3.5"/><path d="M2.5 20c0-3.3 2.9-5.5 6.5-5.5s6.5 2.2 6.5 5.5"/>' },
      { path: '/teacher/teams', label: '我的指导队伍', icon: '<circle cx="9" cy="8" r="3.5"/><path d="M17 21v-2a4 4 0 00-3-3.87M9 11h6M9 15h4"/>' },
      { path: '/teacher/works', label: '作品进度', icon: '<path d="M12 20h9M16.5 3.5a2.12 2.12 0 013 3L7 19l-4 1 1-4L16.5 3.5z"/>' },
      { path: '/teacher/fund', label: '经费审批', icon: '<path d="M12 1v22M17 5H9.5a3.5 3.5 0 000 7h5a3.5 3.5 0 010 7H6"/>' },
      { path: '/teacher/achievements', label: '指导成果', icon: '<circle cx="12" cy="9" r="6"/><path d="M9 14.5L8 21l4-2.2L16 21l1-6.5"/>' },
      { path: '/teacher/messages', label: '消息通知', icon: '<path d="M18 8a6 6 0 10-12 0c0 7-3 9-3 9h18s-3-2-3-9M10.3 21a2 2 0 003.4 0"/>', badge: unread },
    ]
  },
  COLLEGE_ADMIN: {
    menus: [
      { path: '/college/dashboard', label: '工作台', icon: '<path d="M3 12l9-9 9 9M5 10v10h14V10"/>' },
      { path: '/college/register', label: '报名审核', icon: '<path d="M9 11l3 3L22 4M21 12v7a2 2 0 01-2 2H5a2 2 0 01-2-2V5a2 2 0 012-2h11"/>' },
      { path: '/college/award', label: '获奖核验', icon: '<circle cx="12" cy="9" r="6"/><path d="M9 14.5L8 21l4-2.2L16 21l1-6.5"/>' },
      { path: '/college/credit', label: '学分院级审核', icon: '<path d="M12 2v20M17 6H9.5a2.5 2.5 0 000 5h5a2.5 2.5 0 010 5H6"/>' },
      { path: '/college/fund', label: '经费院级审核', icon: '<path d="M12 1v22M17 5H9.5a3.5 3.5 0 000 7h5a3.5 3.5 0 010 7H6"/>' },
      { path: '/college/messages', label: '消息通知', icon: '<path d="M18 8a6 6 0 10-12 0c0 7-3 9-3 9h18s-3-2-3-9M10.3 21a2 2 0 003.4 0"/>', badge: unread },
      { path: '/college/stats', label: '本院统计', icon: '<path d="M4 20V10M10 20V4M16 20v-8M22 20H2"/>' },
    ]
  },
  SCHOOL_ADMIN: {
    menus: [
      { path: '/school/dashboard', label: '工作台', icon: '<path d="M3 12l9-9 9 9M5 10v10h14V10"/>' },
      { path: '/school/contests', label: '竞赛库维护', icon: '<rect x="3" y="4" width="18" height="16" rx="2"/><path d="M3 9h18M9 4v16"/>' },
      { path: '/school/editions', label: '届次与通知', icon: '<path d="M8 2v4M16 2v4M3 9h18M5 5h14a2 2 0 012 2v12a2 2 0 01-2 2H5a2 2 0 01-2-2V7a2 2 0 012-2z"/>' },
      { path: '/school/register', label: '校级审核', icon: '<path d="M9 11l3 3L22 4M21 12v7a2 2 0 01-2 2H5a2 2 0 01-2-2V5a2 2 0 012-2h11"/>' },
      { path: '/school/award', label: '获奖复核', icon: '<circle cx="12" cy="9" r="6"/><path d="M9 14.5L8 21l4-2.2L16 21l1-6.5"/>' },
      { path: '/school/credit', label: '学分终审', icon: '<path d="M12 2v20M17 6H9.5a2.5 2.5 0 000 5h5a2.5 2.5 0 010 5H6"/>' },
      { path: '/school/fund', label: '经费终审', icon: '<path d="M12 1v22M17 5H9.5a3.5 3.5 0 000 7h5a3.5 3.5 0 010 7H6"/>' },
      { path: '/school/fund-pay', label: '财务打款结算', icon: '<path d="M12 1v22M17 5H9.5a3.5 3.5 0 000 7h5a3.5 3.5 0 010 7H6"/>' },
      { path: '/school/messages', label: '消息通知', icon: '<path d="M18 8a6 6 0 10-12 0c0 7-3 9-3 9h18s-3-2-3-9M10.3 21a2 2 0 003.4 0"/>', badge: unread },
      { path: '/school/stats', label: '数据大屏', icon: '<path d="M4 20V10M10 20V4M16 20v-8M22 20H2"/>' },
      { path: '/school/config', label: '规则与流程说明', icon: '<path d="M12 15a3 3 0 100-6 3 3 0 000 6z"/><path d="M19.4 15a1.7 1.7 0 00.3 1.9l.1.1a2 2 0 11-2.8 2.8l-.1-.1a1.7 1.7 0 00-1.9-.3 1.7 1.7 0 00-1 1.5V21a2 2 0 11-4 0v-.1a1.7 1.7 0 00-1-1.6 1.7 1.7 0 00-1.9.3l-.1.1a2 2 0 11-2.8-2.8l.1-.1a1.7 1.7 0 00.3-1.9 1.7 1.7 0 00-1.5-1H3a2 2 0 110-4h.1a1.7 1.7 0 001.6-1 1.7 1.7 0 00-.3-1.9l-.1-.1a2 2 0 112.8-2.8l.1.1a1.7 1.7 0 001.9.3h.1a1.7 1.7 0 001-1.5V3a2 2 0 114 0v.1a1.7 1.7 0 001 1.5h.1a1.7 1.7 0 001.9-.3l.1-.1a2 2 0 112.8 2.8l-.1.1a1.7 1.7 0 00-.3 1.9v.1a1.7 1.7 0 001.5 1H21a2 2 0 110 4h-.1a1.7 1.7 0 00-1.5 1z"/>' },
    ]
  },
  EXPERT: {
    menus: [
      { path: '/expert/tasks', label: '评审任务', icon: '<path d="M3 12l9-9 9 9M5 10v10h14V10"/>' },
      { path: '/expert/messages', label: '消息通知', icon: '<path d="M18 8a6 6 0 10-12 0c0 7-3 9-3 9h18s-3-2-3-9M10.3 21a2 2 0 003.4 0"/>', badge: unread },
    ]
  },
  SYS_ADMIN: {
    menus: [
      { path: '/sys/dashboard', label: '工作台', icon: '<path d="M3 12l9-9 9 9M5 10v10h14V10"/>' },
      { path: '/sys/org', label: '组织架构与账号', icon: '<path d="M3 21h18M5 21V7l7-4 7 4v14M9 21v-4h6v4M9 10h.01M15 10h.01M12 13h.01"/>' },
      { path: '/sys/roles', label: '角色权限说明', icon: '<path d="M17 21v-2a4 4 0 00-4-4H7a4 4 0 00-4 4v2M13 7a4 4 0 11-8 0 4 4 0 018 0zM21 21v-2a4 4 0 00-3-3.87M15 3.13a4 4 0 010 7.75"/>' },
      { path: '/sys/dict', label: '数据字典与类别', icon: '<path d="M4 6h16M4 12h16M4 18h10"/>' },
      { path: '/sys/flow', label: '工作流说明', icon: '<path d="M3 5h18M3 12h18M3 19h18M6 5v2M12 12v2M15 19v2"/>' },
      { path: '/sys/logs', label: '操作日志', icon: '<path d="M8 6h13M8 12h13M8 18h13M3 6h.01M3 12h.01M3 18h.01"/>' },
    ]
  },
}

const roleName = computed(() => roleProfiles[user.userType]?.name || '用户')
const roleSection = computed(() => roleProfiles[user.userType]?.section || '竞赛管理')
const menus = computed(() => {
  const r = roleMap[user.userType]
  if (!r) return []
  return [
    { sec: roleProfiles[user.userType]?.section || '竞赛管理' },
    ...r.menus.map(m => ({ ...m, badge: m.path.endsWith('/messages') && unread.value > 0 ? unread.value : m.badge })),
    { path: '/profile', label: '个人中心', icon: '<circle cx="12" cy="8" r="4"/><path d="M4 21c0-4 3.6-6 8-6s8 2 8 6"/>' }
  ]
})
const pageTitle = computed(() => route.meta.title || '工作台')
const avatarChar = computed(() => (user.realName || '用').charAt(0))
const userSub = computed(() => {
  if (user.userType === 'STUDENT') {
    return [user.collegeName || '所属学院', user.major || '学生'].join(' · ')
  }
  if (user.userType === 'TEACHER') {
    return [user.collegeName || '所属学院', '指导教师'].join(' · ')
  }
  if (user.userType === 'COLLEGE_ADMIN') return user.collegeName || '学院教学办'
  if (user.userType === 'SCHOOL_ADMIN') return '校竞赛管理中心'
  if (user.userType === 'EXPERT') return '评审专家'
  if (user.userType === 'SYS_ADMIN') return '平台运维中心'
  return ''
})

function isActive(path) {
  return route.path === path || (path !== '/student/dashboard' && route.path.startsWith(path))
}

function logout() {
  localStorage.clear()
  router.push('/login')
}

function openPasswordDialog() {
  passwordForm.value = { oldPassword: '', newPassword: '', confirmPassword: '' }
  passwordDialog.value = true
}

async function submitPasswordChange() {
  if (!passwordForm.value.oldPassword) return ElMessage.warning('请输入原密码')
  if (passwordForm.value.newPassword.length < 8) return ElMessage.warning('新密码至少 8 位')
  if (passwordForm.value.newPassword !== passwordForm.value.confirmPassword) {
    return ElMessage.warning('两次输入的新密码不一致')
  }
  passwordSaving.value = true
  try {
    await api.post('/auth/change-password', {
      oldPassword: passwordForm.value.oldPassword,
      newPassword: passwordForm.value.newPassword
    })
    passwordDialog.value = false
    ElMessage.success('密码修改成功，请重新登录')
    localStorage.clear()
    router.push('/login')
  } catch (e) {
  } finally {
    passwordSaving.value = false
  }
}

// 把原来的请求封装成一个函数
const fetchUnread = async () => {
  try {
    const { data } = await api.get('/message/unread-count')
    unread.value = data
  } catch (e) { /* ignore */ }
}

onMounted(() => {
  loadStatusCatalog()
  // 1. 页面加载时获取一次未读数
  fetchUnread()

  // 2. 🔥 核心：监听右侧发来的“已读”广播
  window.addEventListener('refresh-unread-count', fetchUnread)
})

onUnmounted(() => {
  // 3. 组件销毁时移除监听，防止内存泄漏
  window.removeEventListener('refresh-unread-count', fetchUnread)
})
</script>
