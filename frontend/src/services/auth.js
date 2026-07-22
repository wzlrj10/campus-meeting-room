const SESSION_KEY = 'meeting-room-session'

export function saveSession(session) {
  localStorage.setItem(SESSION_KEY, JSON.stringify(session))
}

export function getSession() {
  const raw = localStorage.getItem(SESSION_KEY)
  if (!raw) return null

  try {
    return JSON.parse(raw)
  } catch {
    clearSession()
    return null
  }
}

export function getToken() {
  return getSession()?.token || ''
}

export function getCurrentUser() {
  return getSession()?.user || null
}

export function clearSession() {
  localStorage.removeItem(SESSION_KEY)
}

export function getRoleLabel(roleCode) {
  const labels = {
    STUDENT: '学生',
    TEACHER: '教师管理员',
    SYS_ADMIN: '系统管理员'
  }
  return labels[roleCode] || '用户'
}

export function canManage(roleCode) {
  return ['TEACHER', 'SYS_ADMIN'].includes(roleCode)
}
