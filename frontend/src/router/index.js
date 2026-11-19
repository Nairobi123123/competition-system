import { createRouter, createWebHistory } from 'vue-router'

const routes = [
  { path: '/login', component: () => import('../views/Login.vue') },
  { path: '/change-password', component: () => import('../views/ChangePassword.vue') },
  {
    path: '/',
    component: () => import('../layout/MainLayout.vue'),
    redirect: '/student/dashboard',
    children: [
      // ===== 学生端 =====
      { path: 'student/dashboard', meta: { title: '工作台' }, component: () => import('../views/student/Dashboard.vue') },
      { path: 'student/contests', meta: { title: '竞赛库' }, component: () => import('../views/student/Contests.vue') },
      { path: 'student/teams', meta: { title: '我的队伍' }, component: () => import('../views/student/Teams.vue') },
      { path: 'student/submit', meta: { title: '作品提交' }, component: () => import('../views/student/Submit.vue') },
      { path: 'student/awards', meta: { title: '我的获奖' }, component: () => import('../views/student/Awards.vue') },
      { path: 'student/credits', meta: { title: '学分认定' }, component: () => import('../views/student/Credits.vue') },
      { path: 'student/fund', meta: { title: '经费报销' }, component: () => import('../views/student/Fund.vue') },
      { path: 'student/messages', meta: { title: '消息通知' }, component: () => import('../views/student/Messages.vue') },
      // ===== 教师端 =====
      { path: 'teacher/dashboard', meta: { title: '工作台' }, component: () => import('../views/teacher/Dashboard.vue') },
      { path: 'teacher/pending', meta: { title: '待确认队伍' }, component: () => import('../views/teacher/Pending.vue') },
      { path: 'teacher/teams', meta: { title: '我的指导队伍' }, component: () => import('../views/teacher/Teams.vue') },
      { path: 'teacher/works', meta: { title: '作品进度' }, component: () => import('../views/teacher/Works.vue') },
      { path: 'teacher/fund', meta: { title: '经费审批' }, component: () => import('../views/teacher/FundAudit.vue') },
      { path: 'teacher/achievements', meta: { title: '指导成果' }, component: () => import('../views/teacher/Achievements.vue') },
      { path: 'teacher/messages', meta: { title: '消息通知' }, component: () => import('../views/student/Messages.vue') },
      // ===== 学院管理 =====
      { path: 'college/dashboard', meta: { title: '工作台' }, component: () => import('../views/college/Dashboard.vue') },
      { path: 'college/register', meta: { title: '报名审核' }, component: () => import('../views/college/RegisterAudit.vue') },
      { path: 'college/award', meta: { title: '获奖核验' }, component: () => import('../views/college/AwardAudit.vue') },
      { path: 'college/credit', meta: { title: '学分院级审核' }, component: () => import('../views/college/CreditAudit.vue') },
      { path: 'college/fund', meta: { title: '经费院级审核' }, component: () => import('../views/college/FundAudit.vue') },
      { path: 'college/messages', meta: { title: '消息通知' }, component: () => import('../views/student/Messages.vue') },
      { path: 'college/stats', meta: { title: '本院统计' }, component: () => import('../views/college/Stats.vue') },
      // ===== 学校管理 =====
      { path: 'school/dashboard', meta: { title: '工作台' }, component: () => import('../views/school/Dashboard.vue') },
      { path: 'school/contests', meta: { title: '竞赛库维护' }, component: () => import('../views/school/ContestManage.vue') },
      { path: 'school/editions', meta: { title: '届次与通知' }, component: () => import('../views/school/Editions.vue') },
      { path: 'school/register', meta: { title: '校级审核' }, component: () => import('../views/school/RegisterReview.vue') },
      { path: 'school/award', meta: { title: '获奖复核' }, component: () => import('../views/school/AwardReview.vue') },
      { path: 'school/credit', meta: { title: '学分终审' }, component: () => import('../views/school/CreditFinal.vue') },
      { path: 'school/fund', meta: { title: '经费终审' }, component: () => import('../views/school/FundAudit.vue') },
      { path: 'school/fund-pay', meta: { title: '财务打款结算' }, component: () => import('../views/school/FundPay.vue') },
      { path: 'school/messages', meta: { title: '消息通知' }, component: () => import('../views/student/Messages.vue') },
      { path: 'school/stats', meta: { title: '数据大屏' }, component: () => import('../views/school/Stats.vue') },
      { path: 'school/config', meta: { title: '规则与流程说明' }, component: () => import('../views/school/Config.vue') },
      // ===== 评审专家 =====
      { path: 'expert/tasks', meta: { title: '评审任务' }, component: () => import('../views/expert/Tasks.vue') },
      { path: 'expert/messages', meta: { title: '消息通知' }, component: () => import('../views/student/Messages.vue') },
      // ===== 系统管理员 =====
      { path: 'sys/dashboard', meta: { title: '工作台' }, component: () => import('../views/sys/Dashboard.vue') },
      { path: 'sys/org', meta: { title: '组织架构与账号' }, component: () => import('../views/sys/OrgManagement.vue') },
      { path: 'sys/roles', meta: { title: '角色权限说明' }, component: () => import('../views/sys/Roles.vue') },
      { path: 'sys/dict', meta: { title: '数据字典与类别' }, component: () => import('../views/sys/Dict.vue') },
      { path: 'sys/flow', meta: { title: '工作流说明' }, component: () => import('../views/sys/Flow.vue') },
      { path: 'sys/logs', meta: { title: '操作日志' }, component: () => import('../views/sys/Logs.vue') },
      { path: 'profile', meta: { title: '个人中心' }, component: () => import('../views/Profile.vue') },
    ]
  },
  { path: '/:pathMatch(.*)*', redirect: '/' }
]

const router = createRouter({ history: createWebHistory(), routes })

const roleHomes = {
  STUDENT: '/student/dashboard',
  TEACHER: '/teacher/dashboard',
  COLLEGE_ADMIN: '/college/dashboard',
  SCHOOL_ADMIN: '/school/dashboard',
  EXPERT: '/expert/tasks',
  SYS_ADMIN: '/sys/dashboard'
}

router.beforeEach((to, from, next) => {
  const token = localStorage.getItem('token')
  let user = {}
  try {
    user = JSON.parse(localStorage.getItem('user') || '{}')
  } catch (e) {
    localStorage.clear()
  }
  if (to.path === '/login') {
    return next()
  }
  if (!token || !roleHomes[user.userType]) {
    localStorage.clear()
    return next('/login')
  }
  const home = roleHomes[user.userType]
  if (user.mustChangePassword) {
    return to.path === '/change-password' ? next() : next('/change-password')
  }
  if (to.path === '/change-password') return next(home)
  if (to.path === '/profile') return next()
  if (to.path === '/') return next(home)
  const rolePrefix = home.substring(0, home.indexOf('/', 1))
  if (!to.path.startsWith(rolePrefix)) return next(home)
  next()
})

export default router
