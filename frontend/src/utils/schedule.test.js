import test from 'node:test'
import assert from 'node:assert/strict'
import { planSchedule, scheduleIssue } from './schedule.js'

const start = '2027-05-01T08:00:00'
const now = new Date(start).getTime()
const molds = [
  { id: 1, priority: 1, dueDate: '2027-05-03T10:00:00' },
  { id: 2, priority: 3, dueDate: '2027-05-01T09:00:00' }
]

function task(id, moldId, overrides = {}) {
  return { id, moldId, status: 'PENDING', machineCode: 'CNC-01', plannedHours: 2, ...overrides }
}

test('prioritizes due dates, serializes each mold and keeps preview read-only', () => {
  const tasks = [task(3, 1, { machineCode: 'EDM-01' }), task(2, 2), task(1, 1)]
  const original = structuredClone(tasks)
  const { rows } = planSchedule(tasks, molds, start, null, now)
  assert.deepEqual(rows.map(row => row.task.id), [2, 1, 3])
  assert.deepEqual(rows.map(row => row.change.start), [start, '2027-05-01T10:00:00', '2027-05-01T12:00:00'])
  assert.equal(rows[0].late, true)
  assert.deepEqual(tasks, original)
})

test('uses the first available gap around fixed jobs and accepts back-to-back work', () => {
  const tasks = [
    task(1, 1), task(2, 1, { plannedHours: 0.5 }),
    task(3, 2, { machineCode: ' cnc-01 ', plannedStart: '2027-05-01T10:00:00' })
  ]
  const { rows } = planSchedule(tasks, molds, start, 1, now)
  assert.equal(rows[0].change.start, start)
  assert.equal(rows[1].change.start, '2027-05-01T12:00:00')
  assert.equal(rows[1].change.end, '2027-05-01T12:30:00')
})

test('waits for running work across machines and rounds up fractional seconds', () => {
  const tasks = [
    task(1, 1, { status: 'PROCESSING', plannedStart: start, plannedEnd: '2027-05-01T11:00:00.100' }),
    task(2, 1, { machineCode: 'EDM-01', plannedHours: null })
  ]
  const { rows } = planSchedule(tasks, molds, start, null, now)
  assert.equal(rows[0].change.start, '2027-05-01T11:00:01')
  assert.equal(rows[0].change.end, '2027-05-01T19:00:01')
})

test('excludes paused or overrun machines and incomplete routes', () => {
  for (const status of ['PAUSED', 'PROCESSING']) {
    const running = task(1, 1, { status, plannedStart: '2027-04-30T08:00:00' })
    const plan = planSchedule([running, task(2, 2)], molds, start, null, now)
    assert.equal(plan.rows.length, 0)
    assert.equal(plan.skipped.length, 1)
    assert.ok(scheduleIssue(running, now))
  }
  const missing = task(3, 1, { machineCode: null })
  assert.equal(planSchedule([missing, task(4, 1)], molds, start, null, now).rows.length, 0)
  assert.equal(scheduleIssue(missing, now), '未分配机台')
  assert.equal(scheduleIssue(task(5, 1, { status: 'COMPLETED' }), now), '')
})
