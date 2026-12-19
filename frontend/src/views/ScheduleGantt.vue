<template>
  <div class="ml-page schedule-page">
    <div class="page-head">
      <div>
        <h1 class="page-title">机台排程与工时负荷</h1>
        <p class="page-desc">直观查看 CNC / EDM / 线切割 / 试模机台的排期时间轴、工时偏差与卡点异常</p>
      </div>
      <div class="head-actions">
        <SchedulePlanner v-if="authStore.isAdmin" @applied="showPlan" />
        <el-button :type="issuesOnly ? 'danger' : 'default'" :plain="issuesOnly"
          :aria-pressed="issuesOnly" @click="issuesOnly = !issuesOnly">
          {{ issuesOnly ? '查看全部' : '待处理' }} · {{ issueCount }}
        </el-button>
        <el-select v-model="machineFilter" placeholder="全部机台" style="width: 145px">
          <el-option label="全部机台" value="ALL" />
          <el-option v-for="mc in machineList" :key="mc" :label="mc" :value="mc" />
        </el-select>
        <el-select v-model="statusFilter" style="width: 130px">
          <el-option label="全部状态" value="ALL" />
          <el-option label="待开始" value="PENDING" />
          <el-option label="进行中" value="PROCESSING" />
          <el-option label="已暂停" value="PAUSED" />
          <el-option label="已完成" value="COMPLETED" />
        </el-select>
      </div>
    </div>

    <div v-if="issuesOnly" class="ml-card table-section">
      <div class="chart-header">
        <span class="chart-title">排程异常与待办</span>
        <span class="chart-sub">点击模具编号调整派工，或前往报工页更新进度</span>
      </div>
      <el-table :data="filteredProcesses" size="small" max-height="310" empty-text="当前筛选范围内暂无待办">
        <el-table-column label="模具编号" width="140">
          <template #default="{ row }">
            <button class="code-link" @click="router.push('/mold/' + row.moldId)">{{ row.moldCode }}</button>
          </template>
        </el-table-column>
        <el-table-column label="工序" prop="name" min-width="155" />
        <el-table-column label="机台" prop="machineCode" width="115" />
        <el-table-column label="负责人" prop="operator" width="100" />
        <el-table-column label="待处理事项" min-width="210">
          <template #default="{ row }">
            <span class="overrun">{{ scheduleIssue(row, currentTime) }}</span>
          </template>
        </el-table-column>
        <el-table-column width="88" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" @click="router.push('/scan/' + row.moldId)">去报工</el-button>
          </template>
        </el-table-column>
      </el-table>
    </div>

    <!-- 现代 MES 交互式机台排期甘特看板 -->
    <div class="ml-card gantt-card" v-loading="loading">
      <div class="gantt-topbar">
        <div class="gantt-title-group">
          <span class="chart-title">机台排期甘特图</span>
          <div class="legend-pills">
            <span class="legend-pill pending"><i class="dot" />待排产</span>
            <span class="legend-pill processing"><i class="dot pulse" />加工中</span>
            <span class="legend-pill paused"><i class="dot" />异常/暂停</span>
            <span class="legend-pill completed"><i class="dot" />已完成</span>
          </div>
        </div>

        <div class="range-controls">
          <el-date-picker v-model="focusDate" type="date" size="small" placeholder="定位日期"
            style="width: 140px" value-format="YYYY-MM-DD" @change="focusDay" />
          <el-radio-group v-model="rangeMode" size="small">
            <el-radio-button label="all">排期总览</el-radio-button>
            <el-radio-button label="14d">近 14 天</el-radio-button>
            <el-radio-button v-if="planStart" label="plan">新排期</el-radio-button>
          </el-radio-group>
        </div>
      </div>

      <el-empty v-if="ganttRows.length === 0" description="当前时间范围内暂无排期，可在下方明细查看工序" />

      <div v-else class="gantt-scroll" ref="ganttScrollRef">
        <div class="gantt-board" :style="{ minWidth: `${AXIS_WIDTH + timelineWidth}px` }">
          <!-- 顶部日期刻度头 -->
          <div class="gantt-header-row">
            <div class="gantt-axis-cell header">机台 / 设备</div>
            <div class="gantt-days-wrap" :style="{ width: `${timelineWidth}px` }">
              <div
                v-for="day in timelineDays"
                :key="day.key"
                class="gantt-day-cell"
                :class="{ 'is-weekend': day.isWeekend, 'is-today': day.isToday }"
                :style="{ width: `${dayWidth}px` }">
                <span class="day-date">{{ day.label }}</span>
                <span class="day-week">{{ day.weekday }}</span>
              </div>
              <!-- 今日标识小胶囊 -->
              <div
                v-if="todayOffsetPx !== null"
                class="today-pill"
                :style="{ left: `${todayOffsetPx}px` }">
                今日
              </div>
            </div>
          </div>

          <!-- 机台行 -->
          <div class="gantt-body">
            <div
              v-for="(row, rIdx) in ganttRows"
              :key="row.machine"
              class="gantt-row"
              :class="{ 'is-zebra': rIdx % 2 === 1 }"
              :style="{ height: `${row.rowHeight}px` }">
              <!-- 左侧粘性机台轴 -->
              <div class="gantt-axis-cell body">
                <div class="axis-main">
                  <span class="axis-code">{{ row.machine }}</span>
                  <span v-if="row.pausedCount > 0" class="axis-alert">
                    {{ row.pausedCount }} 异常
                  </span>
                </div>
                <div class="axis-sub">
                  <span>{{ row.category }}</span>
                  <span>{{ row.taskCount }} 任务</span>
                </div>
              </div>

              <!-- 右侧时间轴网格 + 任务条 -->
              <div class="gantt-track" :style="{ width: `${timelineWidth}px` }">
                <div
                  v-for="day in timelineDays"
                  :key="day.key"
                  class="gantt-grid-col"
                  :class="{ 'is-weekend': day.isWeekend, 'is-today': day.isToday }"
                  :style="{ width: `${dayWidth}px` }" />

                <div
                  v-if="todayOffsetPx !== null"
                  class="today-line"
                  :style="{ left: `${todayOffsetPx}px` }" />

                <el-tooltip
                  v-for="bar in row.bars"
                  :key="bar.id"
                  placement="top"
                  :show-after="120"
                  effect="dark">
                  <template #content>
                    <div class="gantt-tooltip">
                      <div class="tt-title">
                        {{ bar.moldCode }} · {{ bar.name }}
                      </div>
                      <div class="tt-row">机台：{{ row.machine }} &nbsp;|&nbsp; 负责人：{{ bar.operator }}</div>
                      <div class="tt-row">状态：{{ bar.statusText }} &nbsp;|&nbsp; 工时：{{ bar.hoursLabel }}</div>
                      <div class="tt-row">排期：{{ bar.windowLabel }}</div>
                      <div v-if="bar.exceptionNote" class="tt-error">⚠ {{ bar.exceptionNote }}</div>
                      <div class="tt-hint">点击查看该模具完整档案</div>
                    </div>
                  </template>

                  <button
                    type="button"
                    class="gantt-bar"
                    :class="[`status-${bar.status.toLowerCase()}`, { 'is-compact': bar.width < 110 }]"
                    :style="{
                      left: `${bar.left}px`,
                      width: `${bar.width}px`,
                      top: `${bar.top}px`
                    }"
                    @click="router.push(`/mold/${bar.moldId}`)">
                    <span class="bar-icon">
                      <span v-if="bar.status === 'PROCESSING'" class="dot pulse" />
                      <span v-else-if="bar.status === 'PAUSED'">⚠</span>
                      <span v-else-if="bar.status === 'COMPLETED'">✓</span>
                      <span v-else class="dot" />
                    </span>
                    <span class="bar-mold">{{ bar.moldCode }}</span>
                    <span v-if="bar.width >= 115" class="bar-sep">·</span>
                    <span v-if="bar.width >= 115" class="bar-name">{{ bar.name }}</span>
                    <span v-if="bar.width >= 185 && bar.plannedHours" class="bar-hours">
                      {{ bar.plannedHours }}h
                    </span>
                  </button>
                </el-tooltip>
              </div>
            </div>
          </div>
        </div>
      </div>
    </div>

    <div class="bottom-grid">
      <!-- 工时对比图 -->
      <div class="ml-card chart-card">
        <div class="chart-header">
          <span class="chart-title">机台计划 vs 实际工时 (h)</span>
          <span class="chart-sub">实际超出计划时自动标红提示</span>
        </div>
        <div ref="hoursChartRef" class="hours-box"></div>
      </div>

      <!-- 机台负载表 -->
      <div class="ml-card chart-card">
        <div class="chart-header">
          <span class="chart-title">机台任务汇总</span>
          <span class="chart-sub">按机台维度统计在制与异常</span>
        </div>
        <el-table :data="machineSummaries" border stripe size="small" empty-text="暂无排程任务">
          <el-table-column label="机台" prop="machine" min-width="95" />
          <el-table-column label="任务数" prop="count" width="70" align="center" />
          <el-table-column label="计划(h)" prop="planned" width="80" align="center" />
          <el-table-column label="实际(h)" prop="actual" width="80" align="center">
            <template #default="{ row }">
              <span :class="{ overrun: row.planned > 0 && row.actual > row.planned }">
                {{ row.actual }}
              </span>
            </template>
          </el-table-column>
          <el-table-column label="异常/暂停" width="88" align="center">
            <template #default="{ row }">
              <el-tag v-if="row.paused > 0" type="danger" size="small">{{ row.paused }} 项</el-tag>
              <span v-else style="color: var(--ml-text-muted)">0</span>
            </template>
          </el-table-column>
        </el-table>
      </div>
    </div>

    <!-- 排程明细表 -->
    <div class="ml-card table-section">
      <div class="chart-header" style="margin-bottom: 12px">
        <span class="chart-title">工序排程明细（点击模具编号跳转详情）</span>
      </div>
      <el-table :data="filteredProcesses" border stripe size="small" empty-text="暂无排程数据">
        <el-table-column label="机台" prop="machineCode" width="95">
          <template #default="{ row }">
            <el-tag size="small" effect="light">{{ row.machineCode || '未分配' }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="模具编号" width="130">
          <template #default="{ row }">
            <button class="code-link" @click="router.push(`/mold/${row.moldId}`)">
              {{ row.moldCode || `#${row.moldId}` }}
            </button>
          </template>
        </el-table-column>
        <el-table-column label="工序名称" prop="name" min-width="150" />
        <el-table-column label="负责人" prop="operator" width="90" />
        <el-table-column label="计划时间窗" min-width="230">
          <template #default="{ row }">
            {{ formatTime(row.plannedStart) }} ~ {{ formatTime(plannedFinish(row)) }}
          </template>
        </el-table-column>
        <el-table-column label="工时 (实/计)" width="115" align="center">
          <template #default="{ row }">
            <span :class="{ overrun: row.plannedHours && (row.actualHours || 0) > row.plannedHours }">
              {{ row.actualHours ?? 0 }}h / {{ row.plannedHours ?? '-' }}h
            </span>
          </template>
        </el-table-column>
        <el-table-column label="状态" width="90" align="center">
          <template #default="{ row }">
            <ProcessStatusTag :status="row.status" />
          </template>
        </el-table-column>
        <el-table-column label="异常说明" prop="exceptionNote" min-width="150" show-overflow-tooltip />
      </el-table>
    </div>
  </div>
</template>

<script setup>
import { computed, nextTick, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import * as echarts from 'echarts'
import dayjs from 'dayjs'
import ProcessStatusTag from '../components/ProcessStatusTag.vue'
import SchedulePlanner from '../components/SchedulePlanner.vue'
import { useAuthStore } from '../stores/auth'
import { isMockMode, processApi } from '../api'
import { plannedFinish, scheduleIssue, workshopNow } from '../utils/schedule'
import { formatTime, getProcessStatusMeta, normalizeProcessStatus } from '../utils/format'

const router = useRouter()
const authStore = useAuthStore()
const currentTime = ref(workshopNow(isMockMode).valueOf())
const issuesOnly = ref(false)
const planStart = ref(null)
const focusDate = ref(null)
let clockTimer

const AXIS_WIDTH = 156
const LANE_HEIGHT = 36
const LANE_GAP = 8
const ROW_PADDING = 12
const DAY_MS = 24 * 3600 * 1000
const WEEKDAYS = ['日', '一', '二', '三', '四', '五', '六']

const loading = ref(false)
const processes = ref([])
const machineFilter = ref('ALL')
const statusFilter = ref('ALL')
const rangeMode = ref('all')

const ganttScrollRef = ref(null)
const hoursChartRef = ref(null)
let hoursChart = null

const dayWidth = computed(() => (rangeMode.value === '14d' ? 88 : 68))

const getMachineCategory = (code) => {
  if (code.startsWith('CNC')) return 'CNC 加工中心'
  if (code.startsWith('EDM')) return '电火花成型机'
  if (code.startsWith('WEDM')) return '慢走丝线切割'
  if (code.startsWith('GRIND')) return '精密平面磨床'
  if (code.startsWith('ASSY')) return '装配钳工组'
  if (code.startsWith('INJ')) return '试模注塑机'
  return '其他设备'
}

const machineList = computed(() => {
  const set = new Set(processes.value.map(p => p.machineCode || '未分配'))
  return Array.from(set).sort()
})

const matchingProcesses = computed(() => {
  return processes.value.filter(p => {
    const mc = p.machineCode || '未分配'
    const matchMc = !machineFilter.value || machineFilter.value === 'ALL' || mc === machineFilter.value
    const matchSt =
      statusFilter.value === 'ALL' || normalizeProcessStatus(p.status) === statusFilter.value
    return matchMc && matchSt
  })
})

const issues = computed(() => matchingProcesses.value.filter(p => scheduleIssue(p, currentTime.value)))
const issueCount = computed(() => issues.value.length)
const filteredProcesses = computed(() => issuesOnly.value ? issues.value : matchingProcesses.value)

const machineSummaries = computed(() => {
  const map = new Map()
  for (const p of filteredProcesses.value) {
    const mc = p.machineCode || '未分配'
    if (!map.has(mc)) {
      map.set(mc, { machine: mc, count: 0, planned: 0, actual: 0, paused: 0 })
    }
    const row = map.get(mc)
    row.count += 1
    row.planned += Number(p.plannedHours) || 0
    row.actual += Number(p.actualHours) || 0
    if (normalizeProcessStatus(p.status) === 'PAUSED') row.paused += 1
  }
  return Array.from(map.values())
    .map(r => ({
      ...r,
      planned: Math.round(r.planned * 10) / 10,
      actual: Math.round(r.actual * 10) / 10
    }))
    .sort((a, b) => a.machine.localeCompare(b.machine))
})

const timelineRange = computed(() => {
  const todayStart = dayjs(currentTime.value).startOf('day')
  if (rangeMode.value === 'plan' || rangeMode.value === 'focus') {
    const start = dayjs(rangeMode.value === 'plan' ? planStart.value : focusDate.value).startOf('day')
    return { startMs: start.valueOf(), endMs: start.add(13, 'day').valueOf() }
  }
  if (rangeMode.value === '14d') {
    const start = todayStart.subtract(7, 'day')
    const end = todayStart.add(6, 'day')
    return { startMs: start.valueOf(), endMs: end.valueOf() }
  }

  let minMs = todayStart.subtract(3, 'day').valueOf()
  let maxMs = todayStart.add(5, 'day').valueOf()
  for (const p of filteredProcesses.value) {
    const s = p.plannedStart
      ? dayjs(p.plannedStart).valueOf()
      : p.startTime
        ? dayjs(p.startTime).valueOf()
        : null
    const e = p.plannedEnd
      ? dayjs(p.plannedEnd).valueOf()
      : s !== null
        ? s + (Number(p.plannedHours) || 8) * 3600 * 1000
        : null
    if (s !== null && s < minMs) minMs = s
    if (e !== null && e > maxMs) maxMs = e
  }
  // 旧工单可能跨越数年，90 天视窗优先覆盖当前在制排程。
  const earliest = maxMs - minMs > 87 * DAY_MS ? Math.max(minMs, todayStart.subtract(45, 'day').valueOf()) : minMs
  const start = dayjs(earliest).startOf('day').subtract(1, 'day')
  const end = dayjs(maxMs).endOf('day').add(1, 'day')
  return { startMs: start.valueOf(), endMs: end.valueOf() }
})

const timelineDays = computed(() => {
  const days = []
  const todayStr = dayjs(currentTime.value).format('YYYY-MM-DD')
  let cursor = dayjs(timelineRange.value.startMs).startOf('day')
  const end = dayjs(timelineRange.value.endMs).startOf('day')
  while (cursor.valueOf() <= end.valueOf() && days.length < 90) {
    const iso = cursor.format('YYYY-MM-DD')
    const dow = cursor.day()
    days.push({
      key: iso,
      label: cursor.format('MM/DD'),
      weekday: `周${WEEKDAYS[dow]}`,
      isWeekend: dow === 0 || dow === 6,
      isToday: iso === todayStr
    })
    cursor = cursor.add(1, 'day')
  }
  return days
})

const timelineWidth = computed(() => timelineDays.value.length * dayWidth.value)

const todayOffsetPx = computed(() => {
  const nowMs = currentTime.value
  const startMs = timelineRange.value.startMs
  const endMs = timelineRange.value.startMs + timelineDays.value.length * DAY_MS
  if (nowMs < startMs || nowMs > endMs) return null
  return ((nowMs - startMs) / DAY_MS) * dayWidth.value
})

const ganttRows = computed(() => {
  const startMs = timelineRange.value.startMs
  const totalEndMs = startMs + timelineDays.value.length * DAY_MS
  const pxPerMs = dayWidth.value / DAY_MS

  const grouped = new Map()
  for (const p of filteredProcesses.value) {
    if (!p.plannedStart && !p.startTime) continue
    const mc = p.machineCode || '未分配'
    if (!grouped.has(mc)) grouped.set(mc, [])
    grouped.get(mc).push(p)
  }

  return Array.from(grouped.entries())
    .sort((a, b) => a[0].localeCompare(b[0]))
    .map(([machine, list]) => {
      const sorted = [...list].sort((a, b) => {
        const sa = dayjs(a.plannedStart || a.startTime || 0).valueOf()
        const sb = dayjs(b.plannedStart || b.startTime || 0).valueOf()
        return sa - sb
      })

      // 子泳道排布，避免同一机台重叠任务相互遮挡
      const laneEndPx = []
      const bars = []

      for (const p of sorted) {
        const rawStart = p.plannedStart
          ? dayjs(p.plannedStart).valueOf()
          : p.startTime
            ? dayjs(p.startTime).valueOf()
            : startMs
        const rawEnd = p.plannedEnd
          ? dayjs(p.plannedEnd).valueOf()
          : rawStart + (Number(p.plannedHours) || 8) * 3600 * 1000

        if (rawEnd <= startMs || rawStart >= totalEndMs) continue

        const clampedStart = Math.max(rawStart, startMs)
        const clampedEnd = Math.min(Math.max(rawEnd, rawStart + 4 * 3600 * 1000), totalEndMs)
        const left = (clampedStart - startMs) * pxPerMs
        const width = Math.max(38, (clampedEnd - clampedStart) * pxPerMs - 2)

        let lane = laneEndPx.findIndex(endPx => left >= endPx + 6)
        if (lane === -1) {
          lane = laneEndPx.length
          laneEndPx.push(0)
        }
        laneEndPx[lane] = left + width

        const status = normalizeProcessStatus(p.status)
        bars.push({
          id: p.id,
          moldId: p.moldId,
          moldCode: p.moldCode || `#${p.moldId}`,
          name: p.name,
          operator: p.operator || '未指派',
          status,
          statusText: getProcessStatusMeta(status).text,
          plannedHours: p.plannedHours,
          hoursLabel: `${p.actualHours ?? 0}h / ${p.plannedHours ?? '-'}h`,
          windowLabel: `${dayjs(rawStart).format('MM-DD HH:mm')} ~ ${dayjs(rawEnd).format('MM-DD HH:mm')}`,
          exceptionNote: p.exceptionNote || '',
          left,
          width,
          top: ROW_PADDING + lane * (LANE_HEIGHT + LANE_GAP)
        })
      }

      const laneCount = Math.max(1, laneEndPx.length)
      const rowHeight = ROW_PADDING * 2 + laneCount * LANE_HEIGHT + (laneCount - 1) * LANE_GAP
      const pausedCount = bars.filter(bar => bar.status === 'PAUSED').length

      return {
        machine,
        category: getMachineCategory(machine),
        taskCount: bars.length,
        pausedCount,
        rowHeight,
        bars
      }
    })
    .filter(row => row.bars.length)
})

const scrollToToday = () => {
  nextTick(() => {
    const el = ganttScrollRef.value
    if (el && ['plan', 'focus'].includes(rangeMode.value)) {
      el.scrollLeft = 0
      return
    }
    if (!el || todayOffsetPx.value === null) return
    const target = Math.max(0, todayOffsetPx.value - el.clientWidth * 0.45)
    el.scrollLeft = target
  })
}

const renderHoursChart = () => {
  if (!hoursChartRef.value) return
  if (!hoursChart) hoursChart = echarts.init(hoursChartRef.value)
  hoursChart.setOption({
    tooltip: {
      trigger: 'axis',
      axisPointer: { type: 'shadow' },
      backgroundColor: '#0f172a',
      borderColor: '#0f172a',
      textStyle: { color: '#f8fafc', fontSize: 12 }
    },
    legend: {
      bottom: 0,
      icon: 'roundRect',
      itemWidth: 12,
      itemHeight: 8,
      textStyle: { color: '#475569', fontSize: 12 }
    },
    grid: { left: 46, right: 16, top: 20, bottom: 38 },
    xAxis: {
      type: 'category',
      data: machineSummaries.value.map(m => m.machine),
      axisLabel: { color: '#334155', fontSize: 11, fontWeight: 500 },
      axisLine: { lineStyle: { color: '#e2e8f0' } },
      axisTick: { show: false }
    },
    yAxis: {
      type: 'value',
      axisLabel: { formatter: '{value}h', color: '#64748b', fontSize: 11 },
      splitLine: { lineStyle: { color: '#f1f5f9', type: 'dashed' } }
    },
    series: [
      {
        name: '计划工时',
        type: 'bar',
        barMaxWidth: 20,
        barGap: '20%',
        itemStyle: { color: '#cbd5e1', borderRadius: [4, 4, 0, 0] },
        data: machineSummaries.value.map(m => m.planned)
      },
      {
        name: '实际工时',
        type: 'bar',
        barMaxWidth: 20,
        data: machineSummaries.value.map(m => ({
          value: m.actual,
          itemStyle: {
            color: m.planned > 0 && m.actual > m.planned ? '#dc2626' : '#2563eb',
            borderRadius: [4, 4, 0, 0]
          }
        }))
      }
    ]
  })
}

const handleResize = () => {
  hoursChart?.resize()
}

const fetchSchedule = async () => {
  loading.value = true
  try {
    processes.value = (await processApi.getSchedule()) || []
    scrollToToday()
  } catch (error) {
    ElMessage.error(error.message || '加载排程失败')
  } finally {
    loading.value = false
  }
}

function focusDay(value) {
  rangeMode.value = value ? 'focus' : 'all'
  scrollToToday()
}

function showPlan(firstStart) {
  machineFilter.value = 'ALL'
  statusFilter.value = 'PENDING'
  issuesOnly.value = false
  planStart.value = firstStart
  rangeMode.value = 'plan'
  fetchSchedule()
}

onMounted(() => {
  clockTimer = window.setInterval(() => {
    currentTime.value = workshopNow(isMockMode).valueOf()
  }, 60000)
  fetchSchedule()
  window.addEventListener('resize', handleResize)
})

onBeforeUnmount(() => {
  window.clearInterval(clockTimer)
  window.removeEventListener('resize', handleResize)
  hoursChart?.dispose()
})

watch(filteredProcesses, () => {
  nextTick(() => renderHoursChart())
})

watch(rangeMode, mode => {
  if (mode !== 'focus') focusDate.value = null
  scrollToToday()
})
</script>

<style scoped>
.schedule-page {
  display: flex;
  flex-direction: column;
  gap: 20px;
}

.page-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  flex-wrap: wrap;
  gap: 12px;
}

.page-title {
  font-size: 22px;
  font-weight: 700;
  color: var(--ml-text-primary);
}

.page-desc {
  font-size: 13px;
  color: var(--ml-text-muted);
  margin-top: 2px;
}

.range-controls,
.head-actions {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 10px;
}

.gantt-card {
  overflow: hidden;
}

.gantt-topbar {
  padding: 16px 20px;
  border-bottom: 1px solid var(--ml-border);
  display: flex;
  align-items: center;
  justify-content: space-between;
  flex-wrap: wrap;
  gap: 12px;
}

.gantt-title-group {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 16px;
}

.legend-pills {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 8px;
}

.legend-pill {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  padding: 2px 10px;
  border-radius: 999px;
  font-size: 12px;
  font-weight: 500;
  border: 1px solid transparent;
}

.legend-pill .dot {
  width: 7px;
  height: 7px;
  border-radius: 50%;
  display: inline-block;
}

.legend-pill.pending { background: #eff6ff; color: #1d4ed8; border-color: #bfdbfe; }
.legend-pill.pending .dot { background: #2563eb; }
.legend-pill.processing { background: #fffbeb; color: #b45309; border-color: #fde68a; }
.legend-pill.processing .dot { background: #f59e0b; }
.legend-pill.paused { background: #fef2f2; color: #b91c1c; border-color: #fecaca; }
.legend-pill.paused .dot { background: #dc2626; }
.legend-pill.completed { background: #f0fdf4; color: #15803d; border-color: #bbf7d0; }
.legend-pill.completed .dot { background: #16a34a; }

.gantt-scroll {
  overflow-x: auto;
  position: relative;
  background: #ffffff;
}

.gantt-board {
  display: flex;
  flex-direction: column;
}

.gantt-header-row {
  display: flex;
  border-bottom: 1px solid var(--ml-border);
  background: #f8fafc;
  position: sticky;
  top: 0;
  z-index: 4;
}

.gantt-axis-cell {
  width: 156px;
  min-width: 156px;
  flex-shrink: 0;
  position: sticky;
  left: 0;
  z-index: 5;
  border-right: 1px solid var(--ml-border);
  box-shadow: 2px 0 6px -2px rgba(15, 23, 42, 0.05);
}

.gantt-axis-cell.header {
  padding: 14px 16px;
  background: #f8fafc;
  font-size: 12px;
  font-weight: 600;
  color: var(--ml-text-secondary);
  display: flex;
  align-items: center;
}

.gantt-axis-cell.body {
  padding: 10px 14px;
  background: #ffffff;
  display: flex;
  flex-direction: column;
  justify-content: center;
  gap: 4px;
}

.gantt-row.is-zebra .gantt-axis-cell.body {
  background: #f8fafc;
}

.axis-main {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 6px;
}

.axis-code {
  font-size: 14px;
  font-weight: 700;
  color: var(--ml-text-primary);
  font-variant-numeric: tabular-nums;
}

.axis-alert {
  font-size: 10px;
  font-weight: 600;
  color: #dc2626;
  background: #fee2e2;
  padding: 1px 6px;
  border-radius: 999px;
}

.axis-sub {
  display: flex;
  align-items: center;
  justify-content: space-between;
  font-size: 11px;
  color: var(--ml-text-muted);
}

.gantt-days-wrap {
  display: flex;
  position: relative;
}

.gantt-day-cell {
  flex-shrink: 0;
  padding: 8px 0;
  text-align: center;
  border-right: 1px solid #eef2f6;
  display: flex;
  flex-direction: column;
  gap: 2px;
}

.gantt-day-cell.is-weekend {
  background: #f1f5f9;
}

.gantt-day-cell.is-today {
  background: #eff6ff;
}

.day-date {
  font-size: 12px;
  font-weight: 600;
  color: var(--ml-text-primary);
  font-variant-numeric: tabular-nums;
}

.day-week {
  font-size: 10px;
  color: var(--ml-text-muted);
}

.today-pill {
  position: absolute;
  bottom: 2px;
  transform: translateX(-50%);
  background: #e11d48;
  color: #ffffff;
  font-size: 10px;
  font-weight: 700;
  line-height: 15px;
  padding: 0 6px;
  border-radius: 999px;
  z-index: 6;
  pointer-events: none;
}

.gantt-row {
  display: flex;
  border-bottom: 1px solid #eef2f6;
  position: relative;
}

.gantt-row:last-child {
  border-bottom: none;
}

.gantt-row.is-zebra .gantt-track {
  background: #fafbfc;
}

.gantt-track {
  display: flex;
  position: relative;
  background: #ffffff;
}

.gantt-grid-col {
  flex-shrink: 0;
  height: 100%;
  border-right: 1px solid #f1f5f9;
}

.gantt-grid-col.is-weekend {
  background: rgba(241, 245, 249, 0.65);
}

.gantt-grid-col.is-today {
  background: rgba(37, 99, 235, 0.045);
}

.today-line {
  position: absolute;
  top: 0;
  bottom: 0;
  width: 0;
  border-left: 2px dashed rgba(225, 29, 72, 0.72);
  z-index: 2;
  pointer-events: none;
}

.gantt-bar {
  position: absolute;
  height: 36px;
  border-radius: 8px;
  padding: 0 10px 0 9px;
  display: inline-flex;
  align-items: center;
  gap: 5px;
  font-size: 12px;
  cursor: pointer;
  overflow: hidden;
  white-space: nowrap;
  z-index: 3;
  text-align: left;
  transition: transform 0.14s ease, box-shadow 0.14s ease;
  box-shadow: 0 1px 2px rgba(15, 23, 42, 0.05);
}

.gantt-bar:hover {
  transform: translateY(-1px);
  box-shadow: 0 6px 16px rgba(15, 23, 42, 0.12);
  z-index: 4;
}

.gantt-bar.status-pending {
  background: #eff6ff;
  border: 1px solid #bfdbfe;
  border-left: 4px solid #2563eb;
  color: #1e3a8a;
}

.gantt-bar.status-processing {
  background: #fffbeb;
  border: 1px solid #fde68a;
  border-left: 4px solid #d97706;
  color: #78350f;
}

.gantt-bar.status-paused {
  background: #fef2f2;
  border: 1px solid #fecaca;
  border-left: 4px solid #dc2626;
  color: #991b1b;
}

.gantt-bar.status-completed {
  background: #f0fdf4;
  border: 1px solid #bbf7d0;
  border-left: 4px solid #16a34a;
  color: #14532d;
}

.bar-icon {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  font-size: 11px;
  font-weight: 700;
  flex-shrink: 0;
}

.bar-icon .dot {
  width: 7px;
  height: 7px;
  border-radius: 50%;
  background: currentColor;
}

.bar-mold {
  font-weight: 700;
  flex-shrink: 0;
  font-variant-numeric: tabular-nums;
}

.bar-sep {
  opacity: 0.45;
  flex-shrink: 0;
}

.bar-name {
  overflow: hidden;
  text-overflow: ellipsis;
  font-weight: 500;
  flex: 1;
}

.bar-hours {
  font-size: 11px;
  font-weight: 600;
  opacity: 0.78;
  margin-left: 4px;
  flex-shrink: 0;
  padding: 1px 5px;
  border-radius: 4px;
  background: rgba(255, 255, 255, 0.7);
}

.pulse {
  animation: ml-pulse 1.6s infinite ease-in-out;
}

@keyframes ml-pulse {
  0%, 100% { transform: scale(1); opacity: 1; }
  50% { transform: scale(1.35); opacity: 0.55; }
}

.gantt-tooltip {
  line-height: 1.65;
  font-size: 12px;
  max-width: 280px;
}

.tt-title {
  font-weight: 700;
  font-size: 13px;
  margin-bottom: 4px;
  color: #ffffff;
}

.tt-row {
  color: #e2e8f0;
}

.tt-error {
  margin-top: 4px;
  color: #fca5a5;
  font-weight: 600;
}

.tt-hint {
  margin-top: 6px;
  font-size: 11px;
  color: #93c5fd;
}

.chart-card,
.table-section {
  padding: 18px 20px;
}

.chart-header {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  flex-wrap: wrap;
  gap: 8px;
  margin-bottom: 10px;
}

.chart-title {
  font-size: 15px;
  font-weight: 600;
  color: var(--ml-text-primary);
}

.chart-sub {
  font-size: 12px;
  color: var(--ml-text-muted);
}

.hours-box {
  height: 240px;
  width: 100%;
}

.bottom-grid {
  display: grid;
  grid-template-columns: 1.2fr 1fr;
  gap: 16px;
}

@media (max-width: 960px) {
  .bottom-grid {
    grid-template-columns: 1fr;
  }
}

.code-link {
  background: none;
  border: none;
  padding: 0;
  color: var(--ml-accent);
  font-weight: 700;
  cursor: pointer;
}

.overrun {
  color: var(--ml-danger);
  font-weight: 600;
}
</style>
