export const roleLabels = {
  ADMIN: '教务管理员',
  TEACHER: '任课教师',
  STUDENT: '学生',
}

export const categoryLabels = {
  GENERAL_REQUIRED: '通识必修',
  MAJOR_REQUIRED: '专业必修',
  MAJOR_ELECTIVE: '专业选修',
  GENERAL_ELECTIVE: '通识选修',
}

export const categoryTone = {
  GENERAL_REQUIRED: 'blue',
  MAJOR_REQUIRED: 'green',
  MAJOR_ELECTIVE: 'amber',
  GENERAL_ELECTIVE: 'muted',
}

export const examStatusLabels = {
  NORMAL: '正常',
  ABSENT: '缺考',
  DEFERRED: '缓考',
  CHEAT: '违纪',
}

export const gradeStatusLabels = {
  DRAFT: '草稿',
  SUBMITTED: '待审核',
  PUBLISHED: '已发布',
}

export const offeringStateLabels = {
  DRAFT: '待录入',
  SUBMITTED: '待审核',
  PUBLISHED: '已发布',
  REOPENED: '更正中',
  EMPTY: '无名单',
}

export const appealStatusLabels = {
  PENDING: '待处理',
  ACCEPTED: '已受理',
  REJECTED: '已驳回',
}

export const appealDecisionLabels = {
  ACCEPT: '受理并退回更正',
  REJECT: '驳回并维持原成绩',
}

export const auditActionLabels = {
  CREATE: '新建教学班',
  UPDATE: '调整教学安排',
  SUBMIT: '提交成绩',
  PUBLISH: '发布成绩',
  REJECT: '审核退回',
  APPEAL_ACCEPT: '受理复查',
  APPEAL_REJECT: '驳回复查',
}

export function formatDateTime(value) {
  if (!value) return '—'
  const date = new Date(String(value).replace(' ', 'T'))
  if (Number.isNaN(date.getTime())) return String(value)
  const pad = (number) => String(number).padStart(2, '0')
  return `${date.getFullYear()}-${pad(date.getMonth() + 1)}-${pad(date.getDate())} ${pad(date.getHours())}:${pad(date.getMinutes())}`
}

export function formatDate(value) {
  if (!value) return '—'
  const date = new Date(String(value).replace(' ', 'T'))
  if (Number.isNaN(date.getTime())) return String(value)
  const pad = (number) => String(number).padStart(2, '0')
  return `${date.getFullYear()}-${pad(date.getMonth() + 1)}-${pad(date.getDate())}`
}

export function formatShortDate(value) {
  if (!value) return '—'
  const date = new Date(String(value).replace(' ', 'T'))
  if (Number.isNaN(date.getTime())) return String(value)
  const pad = (number) => String(number).padStart(2, '0')
  return `${pad(date.getMonth() + 1)}-${pad(date.getDate())}`
}

export function formatScore(value) {
  if (value === null || value === undefined || value === '') return '—'
  const number = Number(value)
  return Number.isFinite(number) ? number.toFixed(1) : '—'
}

export function formatCredits(value) {
  if (value === null || value === undefined) return '—'
  const number = Number(value)
  return Number.isFinite(number) ? number.toFixed(1) : '—'
}

export function formatNumber(value, digits = 2) {
  if (value === null || value === undefined) return '—'
  const number = Number(value)
  return Number.isFinite(number) ? number.toFixed(digits) : '—'
}

export function formatPercent(value) {
  if (value === null || value === undefined) return '—'
  return `${Number(value).toFixed(2)}%`
}

export function todayText() {
  const date = new Date()
  const weekdays = ['星期日', '星期一', '星期二', '星期三', '星期四', '星期五', '星期六']
  return `${date.getFullYear()}年${date.getMonth() + 1}月${date.getDate()}日 · ${weekdays[date.getDay()]}`
}

export function greetingText() {
  const hour = new Date().getHours()
  if (hour < 6) return '夜深了'
  if (hour < 11) return '上午好'
  if (hour < 14) return '中午好'
  if (hour < 18) return '下午好'
  return '晚上好'
}

export function scoreTone(value) {
  if (value === null || value === undefined) return 'score-muted'
  const number = Number(value)
  if (number >= 90) return 'score-excellent'
  if (number >= 60) return 'score-pass'
  return 'score-fail'
}

export function pad2(value) {
  return String(value).padStart(2, '0')
}
