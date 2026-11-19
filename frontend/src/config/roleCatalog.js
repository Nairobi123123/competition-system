export const roleHomes = {
  STUDENT: '/student/dashboard',
  TEACHER: '/teacher/dashboard',
  COLLEGE_ADMIN: '/college/dashboard',
  SCHOOL_ADMIN: '/school/dashboard',
  EXPERT: '/expert/tasks',
  SYS_ADMIN: '/sys/dashboard'
}

export const roleProfiles = {
  STUDENT: {
    name: '学生',
    section: '学生端',
    dataScope: '本人信息，以及本人正式加入队伍后的队伍、作品、获奖和申请数据',
    permissions: ['报名组队', '邀请成员', '提交作品', '申请学分', '申请经费', '查看消息']
  },
  TEACHER: {
    name: '指导教师',
    section: '教师端',
    dataScope: '本人收到的指导邀请，以及本人已确认指导队伍的数据；教师只审批经费，不发起经费申请',
    permissions: ['确认或拒绝指导', '查看指导队伍', '查看作品进度', '审批经费', '查看指导成果', '查看消息']
  },
  COLLEGE_ADMIN: {
    name: '学院管理员',
    section: '学院管理',
    dataScope: '本学院学生、队伍、获奖、学分、经费和统计数据',
    permissions: ['报名审核', '获奖核验', '学分审核', '经费审核', '查看本院统计', '查看消息']
  },
  SCHOOL_ADMIN: {
    name: '学校管理员',
    section: '学校管理',
    dataScope: '全校竞赛、报名、评审、获奖、学分、经费和统计数据',
    permissions: ['维护竞赛与届次', '分配专家', '校级推荐', '登记获奖', '获奖复核', '学分终审', '经费终审与打款', '查看消息']
  },
  EXPERT: {
    name: '评审专家',
    section: '评审端',
    dataScope: '仅本人被分配的评审任务和当前有效作品版本',
    permissions: ['查看评审任务', '下载当前作品', '在线评分与评语', '查看消息']
  },
  SYS_ADMIN: {
    name: '系统管理员',
    section: '系统管理',
    dataScope: '全校组织架构、账号、业务类别、系统状态字典和操作日志',
    permissions: ['维护学校与组织', '维护账号', '维护竞赛类别', '查看技术状态机', '查看操作日志']
  }
}
