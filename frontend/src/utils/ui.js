import { statusInfo } from './statusCatalog'

/** 状态中文与徽标 */
export function teamStatus(s) {
  return statusInfo('TEAM', s)
}

export function auditStatus(s) {
  return statusInfo('AWARD', s)
}

export function creditStatus(s) {
  return statusInfo('CREDIT', s)
}

export function fundStatus(s) {
  return statusInfo('FUND', s)
}

/** 格式化时间 */
export function fmtTime(t) {
  if (!t) return ''
  return String(t).replace('T', ' ').substring(0, 16)
}
