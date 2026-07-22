export const statusMeta = {
  AVAILABLE: {
    label: '可预约',
    type: 'success'
  },
  MAINTENANCE: {
    label: '维护中',
    type: 'warning'
  },
  DISABLED: {
    label: '停用',
    type: 'info'
  },
  PENDING: {
    label: '待审批',
    type: 'warning'
  },
  APPROVED: {
    label: '已通过',
    type: 'success'
  },
  REJECTED: {
    label: '已驳回',
    type: 'danger'
  },
  CANCELLED: {
    label: '已取消',
    type: 'info'
  },
  COMPLETED: {
    label: '已完成',
    type: 'primary'
  }
}

export function getStatusLabel(status) {
  return statusMeta[status]?.label || status
}

export function getStatusType(status) {
  return statusMeta[status]?.type || 'info'
}

export function formatTime(value) {
  if (!value) return ''
  return String(value).slice(0, 5)
}
