<template>
  <div class="ml-page schedule-page">
    <div class="page-head">
      <div>
        <h1 class="page-title">机台排程与工时负荷</h1>
        <p class="page-desc">直观查看 CNC / EDM / 线切割 / 试模机台的排期甘特图、预计与实际工时偏差及卡点异常</p>
      </div>
      <div class="head-actions">
        <el-select v-model="machineFilter" clearable placeholder="全部机台" style="width: 150px">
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

    <!-- ECharts 排期甘特图 -->
    <div class="ml-card chart-card" v-loading="loading">
      <div class="chart-header">
        <div>
          <span class="chart-title">机台排期甘特图</span>
          <span class="chart-sub" style="margin-left: 10px">
            ● 蓝:待开始 &nbsp; ● 橙:加工中 &nbsp; ● 红:已暂停/异常 &nbsp; ● 绿:已完成
          </span>
        </div>
      </div>
      <div ref="ganttChartRef" class="gantt-box"></div>
    </div>

    <div class="bottom-grid">
      <!-- 工时对比图 -->
      <div class="ml-card chart-card">
        <div class="chart-header">
          <span class="chart-title">机台计划 vs 实际工时 (h)</span>
          <span class="chart-sub">识别工时超支设备</span>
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
          <el-table-column label="机台" prop="machine" min-width="90" />
          <el-table-column label="任务数" prop="count" width="75" align="center" />
          <el-table-column label="计划(h)" prop="planned" width="85" align="center" />
          <el-table-column label="实际(h)" prop="actual" width="85" align="center" />
          <el-table-column label="异常/暂停" width="90" align="center">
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
            {{ formatTime(row.plannedStart) }} ~ {{ formatTime(row.plannedEnd) }}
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
import { processApi } from '../api'
import { formatTime, normalizeProcessStatus } from '../utils/format'

const router = useRouter()

const loading = ref(false)
const processes = ref([])
const machineFilter = ref('ALL')
const statusFilter = ref('ALL')

const ganttChartRef = ref(null)
const hoursChartRef = ref(null)
let ganttChart = null
let hoursChart = null

const machineList = computed(() => {
  const set = new Set(processes.value.map(p => p.machineCode || '未分配'))
  return Array.from(set).sort()
})

const filteredProcesses = computed(() => {
  return processes.value.filter(p => {
    const mc = p.machineCode || '未分配'
    const matchMc = !machineFilter.value || machineFilter.value === 'ALL' || mc === machineFilter.value
    const matchSt =
      statusFilter.value === 'ALL' || normalizeProcessStatus(p.status) === statusFilter.value
    return matchMc && matchSt
  })
})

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

const STATUS_COLORS = {
  PENDING: '#3b82f6',
  PROCESSING: '#f59e0b',
  PAUSED: '#dc2626',
  COMPLETED: '#16a34a'
}

const renderCharts = () => {
  if (ganttChartRef.value) {
    if (!ganttChart) ganttChart = echarts.init(ganttChartRef.value)
    const machines = machineSummaries.value.map(m => m.machine)
    const nowMs = Date.now()
    const items = filteredProcesses.value.map(p => {
      const mc = p.machineCode || '未分配'
      const yIndex = machines.indexOf(mc)
      const startMs = p.plannedStart
        ? dayjs(p.plannedStart).valueOf()
        : p.startTime
          ? dayjs(p.startTime).valueOf()
          : nowMs
      const endMs = p.plannedEnd
        ? dayjs(p.plannedEnd).valueOf()
        : startMs + ((Number(p.plannedHours) || 8) * 3600 * 1000)
      const status = normalizeProcessStatus(p.status)
      return {
        name: `${p.moldCode || ''} ${p.name}`,
        value: [yIndex, startMs, Math.max(endMs, startMs + 3600 * 1000)],
        status,
        operator: p.operator || '-',
        hours: `${p.actualHours ?? 0}h / ${p.plannedHours ?? '-'}h`,
        itemStyle: { color: STATUS_COLORS[status] || '#64748b' }
      }
    })

    ganttChart.setOption({
      tooltip: {
        formatter: (params) => {
          const d = params.data
          return [
            `<strong>${d.name}</strong>`,
            `负责人：${d.operator}`,
            `计划：${dayjs(d.value[1]).format('MM-DD HH:mm')} ~ ${dayjs(d.value[2]).format('MM-DD HH:mm')}`,
            `工时：${d.hours}`
          ].join('<br/>')
        }
      },
      grid: { left: 85, right: 24, top: 20, bottom: 32 },
      xAxis: {
        type: 'time',
        axisLabel: {
          color: '#64748b',
          formatter: (val) => dayjs(val).format('MM-DD')
        },
        splitLine: { lineStyle: { color: '#f1f5f9' } }
      },
      yAxis: {
        type: 'category',
        data: machines,
        axisLabel: { color: '#0f172a', fontWeight: 600 }
      },
      series: [
        {
          type: 'custom',
          renderItem: (params, api) => {
            const catIdx = api.value(0)
            const start = api.coord([api.value(1), catIdx])
            const end = api.coord([api.value(2), catIdx])
            const height = Math.min(22, api.size([0, 1])[1] * 0.58)
            const rectShape = echarts.graphic.clipRectByRect(
              {
                x: start[0],
                y: start[1] - height / 2,
                width: Math.max(8, end[0] - start[0]),
                height
              },
              {
                x: params.coordSys.x,
                y: params.coordSys.y,
                width: params.coordSys.width,
                height: params.coordSys.height
              }
            )
            return rectShape && {
              type: 'rect',
              shape: { ...rectShape, r: 4 },
              style: api.style()
            }
          },
          encode: { x: [1, 2], y: 0 },
          data: items
        }
      ]
    })
  }

  if (hoursChartRef.value) {
    if (!hoursChart) hoursChart = echarts.init(hoursChartRef.value)
    hoursChart.setOption({
      tooltip: { trigger: 'axis', axisPointer: { type: 'shadow' } },
      legend: { bottom: 0 },
      grid: { left: 45, right: 16, top: 18, bottom: 36 },
      xAxis: {
        type: 'category',
        data: machineSummaries.value.map(m => m.machine),
        axisLabel: { color: '#334155', fontSize: 11 }
      },
      yAxis: {
        type: 'value',
        axisLabel: { formatter: '{value}h', color: '#64748b', fontSize: 11 },
        splitLine: { lineStyle: { color: '#f1f5f9' } }
      },
      series: [
        {
          name: '计划工时',
          type: 'bar',
          barMaxWidth: 20,
          itemStyle: { color: '#93c5fd', borderRadius: [4, 4, 0, 0] },
          data: machineSummaries.value.map(m => m.planned)
        },
        {
          name: '实际工时',
          type: 'bar',
          barMaxWidth: 20,
          itemStyle: { color: '#2563eb', borderRadius: [4, 4, 0, 0] },
          data: machineSummaries.value.map(m => m.actual)
        }
      ]
    })
  }
}

const handleResize = () => {
  ganttChart?.resize()
  hoursChart?.resize()
}

const fetchSchedule = async () => {
  loading.value = true
  try {
    processes.value = (await processApi.getSchedule()) || []
    await nextTick()
    renderCharts()
  } catch (error) {
    ElMessage.error(error.message || '加载排程失败')
  } finally {
    loading.value = false
  }
}

onMounted(() => {
  fetchSchedule()
  window.addEventListener('resize', handleResize)
})

onBeforeUnmount(() => {
  window.removeEventListener('resize', handleResize)
  ganttChart?.dispose()
  hoursChart?.dispose()
})

watch([machineFilter, statusFilter], () => {
  nextTick(() => renderCharts())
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

.head-actions {
  display: flex;
  align-items: center;
  gap: 10px;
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

.gantt-box {
  height: 300px;
  width: 100%;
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
