// 共享 UI 工具函数（对应原型设计系统）

/** 统计卡片 HTML */
export function statCard(bg, color, ic, num, lbl) {
  return `<div class="stat"><div class="ic" style="background:${bg};color:${color}">
    <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2">${ic}</svg></div>
    <div><div class="num">${num}</div><div class="lbl">${lbl}</div></div></div>`
}

/** 状态中文与徽标 */
export function teamStatus(s) {
  return {
    PENDING_MEMBER: { text: '组队中', cls: 'st-pending' },
    PENDING_TEACHER: { text: '待老师确认', cls: 'st-pending' },
    PENDING_COLLEGE: { text: '待学院审核', cls: 'st-pending' },
    APPROVED: { text: '学院已通过·评审中', cls: 'st-pass' },
    RECOMMENDED: { text: '已推荐', cls: 'st-pass' },
    REJECTED: { text: '已驳回', cls: 'st-reject' },
    CANCELED: { text: '已取消', cls: 'st-info' },
  }[s] || { text: '处理中', cls: 'st-info' }
}

export function auditStatus(s) {
  return {
    PENDING_COLLEGE: { text: '待学院初核', cls: 'st-pending' },
    PENDING_SCHOOL: { text: '待学校复核', cls: 'st-pending' },
    APPROVED: { text: '已核验', cls: 'st-pass' },
    REJECTED: { text: '已驳回', cls: 'st-reject' },
  }[s] || { text: '处理中', cls: 'st-info' }
}

/** 竞赛级别徽标 */
export function levelBadge(level) {
  if (level === '国家级') return '<span class="badge b-national">国家级</span>'
  if (level === '省级') return '<span class="badge b-province">省级</span>'
  return '<span class="badge b-school">校级</span>'
}

/** 竞赛卡片 HTML */
export function ccCard(c, applied) {
  const isClosed = c.status === 'CLOSED'
  const st = isClosed ? { t: '已截止', d: true } : applied ? { t: '已报名', d: true } : { t: '立即报名', d: false }
  const bar = c.level === '国家级' ? '#B91C1C' : c.level === '省级' ? '#B45309' : '#1E4078'
  return `<div class="cc" data-c="${c.id}">
    <div class="cc-tag" style="background:${bar}"></div>
    <div class="cc-main">
      <div class="cc-title">${c.name} ${levelBadge(c.level)}</div>
      <div class="cc-meta"><span>${c.category || ''}</span><span>主办：${c.organizer || ''}</span></div>
    </div>
    <div class="cc-side">
      <div class="cc-deadline">${isClosed ? '已截止' : '报名中'}</div>
      <button class="btn ${st.d ? '' : 'btn-primary'}" ${st.d ? 'disabled' : ''} data-apply="${c.id}">${st.t}</button>
    </div></div>`
}

/** 格式化时间 */
export function fmtTime(t) {
  if (!t) return ''
  return String(t).replace('T', ' ').substring(0, 16)
}
