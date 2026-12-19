import dayjs from 'dayjs'
import utc from 'dayjs/plugin/utc.js'
import { normalizeMoldStatus, normalizeProcessStatus } from './format.js'

dayjs.extend(utc)

// API 的 LocalDateTime 是车间墙上时间。演示数据使用浏览器本地时间戳。
export function workshopNow(mock) {
  return mock ? dayjs() : dayjs(dayjs().utcOffset(8).format('YYYY-MM-DDTHH:mm:ss'))
}

const machine = task => task.machineCode?.trim().toUpperCase() || ''
const time = value => value == null ? null : dayjs(value).valueOf()
const stamp = value => dayjs(value).format('YYYY-MM-DDTHH:mm:ss')
const duration = task => Math.round((task.plannedHours ?? 8) * 3600) * 1000

export function plannedFinish(task) {
  if (task.plannedEnd != null) return time(task.plannedEnd)
  if (task.plannedStart == null) return null
  return time(task.plannedStart) + duration(task)
}

export function scheduleIssue(task, now) {
  const status = normalizeProcessStatus(task.status)
  if (status === 'COMPLETED') return ''
  if (status === 'PAUSED') return task.exceptionNote || '工序暂停'
  if (!machine(task)) return '未分配机台'
  const end = plannedFinish(task)
  if (!task.plannedStart || !end) return '未设置排期'
  if (end <= now) return status === 'PROCESSING' ? '加工超时' : '超过计划完成时间'
  if (status === 'PENDING' && time(task.plannedStart) < now) return '未按时开工'
  return ''
}

function reserve(calendar, code, start, end) {
  if (!calendar.has(code)) calendar.set(code, [])
  const windows = calendar.get(code)
  const index = windows.findIndex(slot => slot.start > start)
  windows.splice(index < 0 ? windows.length : index, 0, { start, end })
}

function firstGap(windows, earliest, length) {
  let start = Math.ceil(earliest / 1000) * 1000
  for (const slot of windows) {
    if (start + length <= slot.start) break
    start = Math.max(start, Math.ceil(slot.end / 1000) * 1000)
  }
  return start
}

function compareOrders(a, b) {
  const dueA = time(a.dueDate) ?? Infinity
  const dueB = time(b.dueDate) ?? Infinity
  return dueA - dueB || (a.priority ?? 3) - (b.priority ?? 3) || a.id - b.id
}

// 同模具按建档顺序串行加工，整套工序具备条件才参与重排。
export function planSchedule(processes, molds, startAt, moldId = null, now = Date.now()) {
  const byMold = new Map()
  const blocked = new Set()
  const calendar = new Map()
  for (const task of processes) {
    const status = normalizeProcessStatus(task.status)
    if (status === 'COMPLETED') continue
    if (!byMold.has(task.moldId)) byMold.set(task.moldId, { pending: [], ready: time(startAt) })
    const group = byMold.get(task.moldId)
    if (status === 'PENDING') {
      group.pending.push(task)
      continue
    }
    const end = plannedFinish(task)
    if (status === 'PAUSED' || !task.plannedStart || !end || end <= now) {
      group.reason = status === 'PAUSED' ? '有暂停工序，需先恢复' : '需更新在制工序的计划完成时间'
      if (machine(task)) blocked.add(machine(task))
    } else {
      group.ready = Math.max(group.ready, end)
      if (machine(task)) reserve(calendar, machine(task), now, end)
    }
  }

  const skipped = []
  const orders = []
  for (const mold of molds) {
    const group = byMold.get(mold.id)
    if (!group?.pending.length) continue
    const selected = moldId == null || mold.id === moldId
    const missing = group.pending.find(task => !machine(task) || !(duration(task) > 0))
    const busy = group.pending.find(task => blocked.has(machine(task)))
    let reason = group.reason
    if (normalizeMoldStatus(mold.status) === 'COMPLETED') reason = '模具已完工'
    if (missing) reason = '请补全「' + missing.name + '」的机台或工时'
    if (busy) reason = machine(busy) + ' 有暂停或超时工序'
    if (selected && !reason) {
      orders.push(mold)
    } else {
      if (selected) skipped.push({ mold, reason })
      for (const task of group.pending) {
        if (machine(task) && task.plannedStart) {
          reserve(calendar, machine(task), time(task.plannedStart), plannedFinish(task))
        }
      }
    }
  }

  const rows = []
  for (const mold of orders.sort(compareOrders)) {
    const group = byMold.get(mold.id)
    let ready = group.ready
    group.pending.sort((a, b) => time(a.createdAt) - time(b.createdAt) || a.id - b.id)
    for (const task of group.pending) {
      const code = machine(task)
      const length = duration(task)
      const start = firstGap(calendar.get(code) || [], ready, length)
      const end = start + length
      reserve(calendar, code, start, end)
      ready = end
      const change = {
        id: task.id, moldId: mold.id, machineCode: code, plannedHours: task.plannedHours ?? null,
        previousStart: task.plannedStart ?? null, previousEnd: task.plannedEnd ?? null,
        priority: mold.priority ?? null, dueDate: mold.dueDate ?? null,
        start: stamp(start), end: stamp(end)
      }
      rows.push({ task, mold, change, late: mold.dueDate != null && end > time(mold.dueDate) })
    }
  }
  return { rows, skipped }
}
