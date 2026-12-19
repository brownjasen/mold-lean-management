import dayjs from 'dayjs'

export const MODULE_TYPES = [
  { type: 'FRAME', name: '模架' },
  { type: 'MAIN_PARTS', name: '三大件' },
  { type: 'ACCESSORIES', name: '辅料' },
  { type: 'ASSEMBLY', name: '组装' },
  { type: 'TESTING', name: '试模' },
  { type: 'REPAIR', name: '返修' }
]

const MODULE_ALIAS = {
  frame: 'FRAME',
  FRAME: 'FRAME',
  mainParts: 'MAIN_PARTS',
  MAIN_PARTS: 'MAIN_PARTS',
  accessories: 'ACCESSORIES',
  ACCESSORIES: 'ACCESSORIES',
  assembly: 'ASSEMBLY',
  ASSEMBLY: 'ASSEMBLY',
  testing: 'TESTING',
  TESTING: 'TESTING',
  repair: 'REPAIR',
  REPAIR: 'REPAIR'
}

const MOLD_STATUS_ALIAS = {
  pending: 'PENDING',
  PENDING: 'PENDING',
  processing: 'PROCESSING',
  PROCESSING: 'PROCESSING',
  completed: 'COMPLETED',
  COMPLETED: 'COMPLETED'
}

const PROCESS_STATUS_ALIAS = {
  pending: 'PENDING',
  notStarted: 'PENDING',
  PENDING: 'PENDING',
  processing: 'PROCESSING',
  inProgress: 'PROCESSING',
  PROCESSING: 'PROCESSING',
  completed: 'COMPLETED',
  COMPLETED: 'COMPLETED'
}

export function normalizeModuleType(val) {
  return MODULE_ALIAS[val] || val || 'FRAME'
}

export function normalizeMoldStatus(val) {
  return MOLD_STATUS_ALIAS[val] || 'PENDING'
}

export function normalizeProcessStatus(val) {
  return PROCESS_STATUS_ALIAS[val] || 'PENDING'
}

export function getModuleLabel(moduleType) {
  const normalized = normalizeModuleType(moduleType)
  return MODULE_TYPES.find(m => m.type === normalized)?.name || normalized
}

export function getMoldStatusMeta(status) {
  switch (normalizeMoldStatus(status)) {
    case 'PROCESSING':
      return { text: '生产中', type: 'warning' }
    case 'COMPLETED':
      return { text: '已完成', type: 'success' }
    default:
      return { text: '待开始', type: 'info' }
  }
}

export function getProcessStatusMeta(status) {
  switch (normalizeProcessStatus(status)) {
    case 'PROCESSING':
      return { text: '进行中', type: 'warning' }
    case 'COMPLETED':
      return { text: '已完成', type: 'success' }
    default:
      return { text: '未开始', type: 'info' }
  }
}

export function getPriorityMeta(priority) {
  const p = Number(priority) || 3
  if (p === 1) return { label: 'P1 紧急', type: 'danger' }
  if (p === 2) return { label: 'P2 高', type: 'warning' }
  if (p === 3) return { label: 'P3 中', type: '' }
  return { label: `P${p} 低`, type: 'info' }
}

export function formatTime(val, fallback = '-') {
  if (!val) return fallback
  const d = dayjs(val)
  return d.isValid() ? d.format('YYYY-MM-DD HH:mm') : fallback
}

export function formatDuration(start, end) {
  if (!start) return '-'
  const endMs = end ? dayjs(end).valueOf() : Date.now()
  const diffMin = Math.max(0, Math.floor((endMs - dayjs(start).valueOf()) / 60000))
  if (diffMin < 60) return `${diffMin} 分钟`
  const hours = Math.floor(diffMin / 60)
  const mins = diffMin % 60
  if (hours < 24) return mins > 0 ? `${hours} 小时 ${mins} 分` : `${hours} 小时`
  const days = Math.floor(hours / 24)
  const remHours = hours % 24
  return remHours > 0 ? `${days} 天 ${remHours} 小时` : `${days} 天`
}

export function exportToCsv(filename, headers, rows) {
  const escapeCell = (cell) => {
    const str = cell === null || cell === undefined ? '' : String(cell)
    if (/[",\n\r]/.test(str)) {
      return `"${str.replace(/"/g, '""')}"`
    }
    return str
  }
  const lines = [
    headers.map(escapeCell).join(','),
    ...rows.map(row => row.map(escapeCell).join(','))
  ]
  const blob = new Blob(['\uFEFF' + lines.join('\r\n')], {
    type: 'text/csv;charset=utf-8;'
  })
  const url = URL.createObjectURL(blob)
  const link = document.createElement('a')
  link.href = url
  link.download = filename
  document.body.appendChild(link)
  link.click()
  document.body.removeChild(link)
  URL.revokeObjectURL(url)
}
