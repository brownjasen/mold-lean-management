<template>
  <div class="ml-page dashboard-page">
    <!-- 顶部标题与操作 -->
    <div class="page-head">
      <div>
        <h1 class="page-title">生产总览看板</h1>
        <p class="page-desc">实时监控模具订单交期风险、工序进度与车间在制状态</p>
      </div>
      <div class="head-actions">
        <el-button :icon="Cellphone" @click="router.push('/scan')">扫码报工</el-button>
        <el-button :icon="Download" @click="handleExport">导出 CSV</el-button>
        <el-button v-if="authStore.isAdmin" type="primary" :icon="Plus" @click="openCreateDialog">新建模具</el-button>
      </div>
    </div>

    <!-- KPI 卡片 -->
    <div class="ml-kpi-grid kpi-5">
      <div class="ml-kpi-card">
        <div>
          <div class="ml-kpi-label">模具总数</div>
          <div class="ml-kpi-value">{{ stats.totalMolds }}</div>
          <div class="ml-kpi-sub">平均进度 {{ averageProgress }}%</div>
        </div>
        <div class="ml-kpi-icon blue">
          <el-icon :size="22"><Box /></el-icon>
        </div>
      </div>

      <div class="ml-kpi-card">
        <div>
          <div class="ml-kpi-label">生产中</div>
          <div class="ml-kpi-value">{{ stats.processingMolds }}</div>
          <div class="ml-kpi-sub">正在车间加工</div>
        </div>
        <div class="ml-kpi-icon amber">
          <el-icon :size="22"><Loading /></el-icon>
        </div>
      </div>

      <div class="ml-kpi-card">
        <div>
          <div class="ml-kpi-label">交期预警</div>
          <div class="ml-kpi-value" :style="{ color: alertCount > 0 ? 'var(--ml-danger)' : 'var(--ml-text-primary)' }">
            {{ alertCount }}
          </div>
          <div class="ml-kpi-sub">逾期或 3 天内到期</div>
        </div>
        <div class="ml-kpi-icon red">
          <el-icon :size="22"><Warning /></el-icon>
        </div>
      </div>

      <div class="ml-kpi-card">
        <div>
          <div class="ml-kpi-label">已完成</div>
          <div class="ml-kpi-value">{{ stats.completedMolds }}</div>
          <div class="ml-kpi-sub">完成率 {{ completionRate }}%</div>
        </div>
        <div class="ml-kpi-icon green">
          <el-icon :size="22"><CircleCheck /></el-icon>
        </div>
      </div>

      <div class="ml-kpi-card">
        <div>
          <div class="ml-kpi-label">待排产</div>
          <div class="ml-kpi-value">{{ stats.pendingMolds }}</div>
          <div class="ml-kpi-sub">等待开工指令</div>
        </div>
        <div class="ml-kpi-icon slate">
          <el-icon :size="22"><Clock /></el-icon>
        </div>
      </div>
    </div>

    <!-- ECharts 可视化图表 -->
    <div class="charts-grid">
      <div class="ml-card chart-card">
        <div class="chart-header">
          <span class="chart-title">模具状态分布</span>
          <span class="chart-sub">按当前生命周期阶段统计</span>
        </div>
        <div ref="statusChartRef" class="chart-box"></div>
      </div>

      <div class="ml-card chart-card">
        <div class="chart-header">
          <span class="chart-title">各模具生产进度对比</span>
          <span class="chart-sub">按优先级排序显示完成度</span>
        </div>
        <div ref="progressChartRef" class="chart-box"></div>
      </div>
    </div>

    <!-- 模具列表卡片 -->
    <div class="ml-card table-section">
      <div class="ml-toolbar">
        <div class="ml-toolbar-left">
          <el-input
            v-model="searchKeyword"
            placeholder="搜索编号 / 客户 / 产品..."
            clearable
            :prefix-icon="Search"
            style="width: 240px" />
          <el-select v-model="statusFilter" placeholder="状态筛选" style="width: 130px">
            <el-option label="全部状态" value="ALL" />
            <el-option label="待开始" value="PENDING" />
            <el-option label="生产中" value="PROCESSING" />
            <el-option label="已完成" value="COMPLETED" />
          </el-select>
          <el-select v-model="sortBy" placeholder="排序方式" style="width: 155px">
            <el-option label="按交期紧急度" value="dueAsc" />
            <el-option label="按接单时间倒序" value="orderDesc" />
            <el-option label="按优先级高→低" value="priorityAsc" />
            <el-option label="按进度高→低" value="progressDesc" />
          </el-select>
          <el-checkbox v-model="onlyAlerts" border>仅看逾期/临期</el-checkbox>
        </div>
        <div class="ml-toolbar-right">
          <span class="result-count">共 {{ filteredMolds.length }} 套模具</span>
        </div>
      </div>

      <el-table
        v-loading="loading"
        :data="filteredMolds"
        stripe
        border
        style="width: 100%"
        empty-text="暂无符合条件的模具订单">
        <el-table-column label="模具 / 客户与产品" min-width="230">
          <template #default="{ row }">
            <div class="mold-cell-head">
              <button class="code-link" @click="goToDetail(row.id)">{{ row.moldCode }}</button>
              <el-tag :type="getPriorityMeta(row.priority).type" size="small" effect="light">
                {{ getPriorityMeta(row.priority).label }}
              </el-tag>
            </div>
            <div class="mold-sub">
              {{ row.customerName || '未填客户' }} · {{ row.productName || '未填产品' }}
            </div>
          </template>
        </el-table-column>

        <el-table-column label="类型 / 模穴" min-width="125">
          <template #default="{ row }">
            <div class="type-text">{{ row.moldType || '-' }}</div>
            <div class="mold-sub">{{ row.cavityCount || '-' }} · 担当: {{ row.manager || '-' }}</div>
          </template>
        </el-table-column>

        <el-table-column label="计划交期与预警" min-width="165">
          <template #default="{ row }">
            <div class="time-cell">{{ formatDate(row.dueDate) }}</div>
            <el-tag
              :type="getDeliveryRisk(row).type"
              size="small"
              effect="light"
              style="margin-top: 4px">
              {{ getDeliveryRisk(row).label }}
            </el-tag>
          </template>
        </el-table-column>

        <el-table-column label="生产进度" min-width="170">
          <template #default="{ row }">
            <MoldProgress :percentage="row.progress" />
          </template>
        </el-table-column>

        <el-table-column label="状态" min-width="95" align="center">
          <template #default="{ row }">
            <el-tag :type="getMoldStatusMeta(row.status).type" size="small" effect="light">
              {{ getMoldStatusMeta(row.status).text }}
            </el-tag>
          </template>
        </el-table-column>

        <el-table-column label="操作" min-width="255" fixed="right">
          <template #default="{ row }">
            <div class="row-actions">
              <el-button size="small" type="primary" plain @click="goToDetail(row.id)">
                详情
              </el-button>
              <el-button size="small" plain @click="router.push(`/scan/${row.id}`)">
                报工
              </el-button>
              <el-button v-if="authStore.isAdmin" size="small" link type="primary" @click="openEditDialog(row)">
                编辑
              </el-button>
              <el-button v-if="authStore.isAdmin" size="small" link type="danger" @click="handleDeleteMold(row)">
                删除
              </el-button>
            </div>
          </template>
        </el-table-column>
      </el-table>
    </div>

    <!-- 新建/编辑模具弹窗 -->
    <el-dialog
      v-model="dialogVisible"
      :title="isEditing ? '编辑模具档案' : '新建模具订单'"
      width="560px"
      destroy-on-close>
      <el-form
        ref="formRef"
        :model="moldForm"
        :rules="formRules"
        label-width="96px">
        <el-row :gutter="14">
          <el-col :span="12">
            <el-form-item label="模具编号" prop="moldCode">
              <el-input v-model="moldForm.moldCode" placeholder="MD-2026-006" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="优先级" prop="priority">
              <el-select v-model="moldForm.priority" style="width: 100%">
                <el-option :value="1" label="P1 · 紧急" />
                <el-option :value="2" label="P2 · 高" />
                <el-option :value="3" label="P3 · 中" />
                <el-option :value="4" label="P4 · 低" />
                <el-option :value="5" label="P5 · 常规" />
              </el-select>
            </el-form-item>
          </el-col>
        </el-row>

        <el-row :gutter="14">
          <el-col :span="12">
            <el-form-item label="客户名称">
              <el-input v-model="moldForm.customerName" placeholder="例如：比亚迪零部件" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="产品名称">
              <el-input v-model="moldForm.productName" placeholder="例如：电池盒上盖" />
            </el-form-item>
          </el-col>
        </el-row>

        <el-row :gutter="14">
          <el-col :span="12">
            <el-form-item label="模具类型">
              <el-select v-model="moldForm.moldType" style="width: 100%">
                <el-option v-for="t in MOLD_TYPES" :key="t" :label="t" :value="t" />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="模穴数">
              <el-input v-model="moldForm.cavityCount" placeholder="例如：1出2" />
            </el-form-item>
          </el-col>
        </el-row>

        <el-row :gutter="14">
          <el-col :span="12">
            <el-form-item label="项目担当">
              <el-input v-model="moldForm.manager" placeholder="例如：陈工" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="物料预算(¥)">
              <el-input-number v-model="moldForm.budgetCost" :min="0" :step="500" style="width: 100%" />
            </el-form-item>
          </el-col>
        </el-row>

        <el-row :gutter="14">
          <el-col :span="12">
            <el-form-item label="接单时间">
              <el-date-picker
                v-model="moldForm.orderTime"
                type="datetime"
                value-format="YYYY-MM-DDTHH:mm:ss"
                placeholder="选择接单时间"
                style="width: 100%" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="计划交期">
              <el-date-picker
                v-model="moldForm.dueDate"
                type="datetime"
                value-format="YYYY-MM-DDTHH:mm:ss"
                placeholder="选择计划交期"
                style="width: 100%" />
            </el-form-item>
          </el-col>
        </el-row>
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="submitting" @click="submitMoldForm">
          {{ isEditing ? '保存修改' : '确认创建' }}
        </el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { useAuthStore } from '../stores/auth'
import { computed, nextTick, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import {
  Box,
  Cellphone,
  CircleCheck,
  Clock,
  Download,
  Loading,
  Plus,
  Search,
  Warning
} from '@element-plus/icons-vue'
import * as echarts from 'echarts'
import dayjs from 'dayjs'
import MoldProgress from '../components/MoldProgress.vue'
import { moldApi } from '../api'
import {
  MOLD_TYPES,
  exportToCsv,
  formatDate,
  formatTime,
  getDeliveryRisk,
  getMoldStatusMeta,
  getPriorityMeta,
  normalizeMoldStatus
} from '../utils/format'

const authStore = useAuthStore()

const router = useRouter()

const loading = ref(false)
const moldList = ref([])
const stats = ref({
  totalMolds: 0,
  processingMolds: 0,
  completedMolds: 0,
  pendingMolds: 0
})

const searchKeyword = ref('')
const statusFilter = ref('ALL')
const sortBy = ref('dueAsc')
const onlyAlerts = ref(false)

const statusChartRef = ref(null)
const progressChartRef = ref(null)
let statusChart = null
let progressChart = null

const dialogVisible = ref(false)
const isEditing = ref(false)
const submitting = ref(false)
const editingId = ref(null)
const formRef = ref(null)
const moldForm = ref({
  moldCode: '',
  customerName: '',
  productName: '',
  moldType: '注塑模',
  cavityCount: '1出2',
  manager: '',
  budgetCost: 20000,
  priority: 2,
  orderTime: dayjs().format('YYYY-MM-DDTHH:mm:ss'),
  dueDate: dayjs().add(15, 'day').format('YYYY-MM-DDTHH:mm:ss')
})
const formRules = {
  moldCode: [{ required: true, message: '请输入模具编号', trigger: 'blur' }],
  priority: [{ required: true, message: '请选择优先级', trigger: 'change' }]
}

const averageProgress = computed(() => {
  if (!moldList.value.length) return 0
  const sum = moldList.value.reduce((acc, m) => acc + (Number(m.progress) || 0), 0)
  return Math.round(sum / moldList.value.length)
})

const completionRate = computed(() => {
  if (!stats.value.totalMolds) return 0
  return Math.round((stats.value.completedMolds * 100) / stats.value.totalMolds)
})

const alertCount = computed(() => moldList.value.filter(m => getDeliveryRisk(m).isAlert).length)

const filteredMolds = computed(() => {
  const kw = searchKeyword.value.trim().toLowerCase()
  const list = moldList.value.filter(m => {
    const matchKw =
      !kw ||
      (m.moldCode || '').toLowerCase().includes(kw) ||
      (m.customerName || '').toLowerCase().includes(kw) ||
      (m.productName || '').toLowerCase().includes(kw)
    const matchStatus =
      statusFilter.value === 'ALL' || normalizeMoldStatus(m.status) === statusFilter.value
    const matchAlert = !onlyAlerts.value || getDeliveryRisk(m).isAlert
    return matchKw && matchStatus && matchAlert
  })

  return [...list].sort((a, b) => {
    if (sortBy.value === 'priorityAsc') {
      return (a.priority || 99) - (b.priority || 99)
    }
    if (sortBy.value === 'progressDesc') {
      return (b.progress || 0) - (a.progress || 0)
    }
    if (sortBy.value === 'dueAsc') {
      const aDone = normalizeMoldStatus(a.status) === 'COMPLETED' ? 1 : 0
      const bDone = normalizeMoldStatus(b.status) === 'COMPLETED' ? 1 : 0
      if (aDone !== bDone) return aDone - bDone
      const da = a.dueDate ? dayjs(a.dueDate).valueOf() : Number.MAX_SAFE_INTEGER
      const db = b.dueDate ? dayjs(b.dueDate).valueOf() : Number.MAX_SAFE_INTEGER
      return da - db
    }
    return dayjs(b.orderTime || 0).valueOf() - dayjs(a.orderTime || 0).valueOf()
  })
})

const renderCharts = () => {
  if (statusChartRef.value) {
    if (!statusChart) {
      statusChart = echarts.init(statusChartRef.value)
    }
    statusChart.setOption({
      tooltip: { trigger: 'item', formatter: '{b}: {c} 套 ({d}%)' },
      legend: { bottom: 0, itemWidth: 10, itemHeight: 10 },
      color: ['#94a3b8', '#d97706', '#16a34a'],
      series: [
        {
          name: '模具状态',
          type: 'pie',
          radius: ['50%', '72%'],
          center: ['50%', '44%'],
          avoidLabelOverlap: true,
          itemStyle: { borderRadius: 6, borderColor: '#fff', borderWidth: 2 },
          label: { show: false },
          data: [
            { value: stats.value.pendingMolds, name: '待排产' },
            { value: stats.value.processingMolds, name: '生产中' },
            { value: stats.value.completedMolds, name: '已完成' }
          ]
        }
      ]
    })
  }

  if (progressChartRef.value) {
    if (!progressChart) {
      progressChart = echarts.init(progressChartRef.value)
    }
    const topMolds = [...moldList.value]
      .sort((a, b) => (a.priority || 99) - (b.priority || 99))
      .slice(0, 8)
      .reverse()

    progressChart.setOption({
      tooltip: { trigger: 'axis', axisPointer: { type: 'shadow' } },
      grid: { left: 105, right: 32, top: 14, bottom: 24 },
      xAxis: {
        type: 'value',
        min: 0,
        max: 100,
        axisLabel: { formatter: '{value}%', color: '#64748b', fontSize: 11 },
        splitLine: { lineStyle: { color: '#f1f5f9' } }
      },
      yAxis: {
        type: 'category',
        data: topMolds.map(m => m.moldCode),
        axisLabel: { color: '#334155', fontSize: 12 },
        axisLine: { lineStyle: { color: '#e2e8f0' } }
      },
      series: [
        {
          name: '进度',
          type: 'bar',
          barWidth: 16,
          data: topMolds.map(m => ({
            value: m.progress || 0,
            itemStyle: {
              borderRadius: [0, 6, 6, 0],
              color: getDeliveryRisk(m).level === 'OVERDUE'
                ? '#dc2626'
                : m.progress >= 100
                  ? '#16a34a'
                  : '#2563eb'
            }
          })),
          label: { show: true, position: 'right', formatter: '{c}%', fontSize: 11, color: '#475569' }
        }
      ]
    })
  }
}

const handleResize = () => {
  statusChart?.resize()
  progressChart?.resize()
}

const fetchData = async () => {
  loading.value = true
  try {
    const [listRes, statsRes] = await Promise.all([
      moldApi.getList(),
      moldApi.getStatistics()
    ])
    moldList.value = (listRes || []).map(m => ({
      ...m,
      status: normalizeMoldStatus(m.status)
    }))
    stats.value = {
      totalMolds: statsRes?.totalMolds || 0,
      processingMolds: statsRes?.processingMolds || 0,
      completedMolds: statsRes?.completedMolds || 0,
      pendingMolds: statsRes?.pendingMolds || 0
    }
    await nextTick()
    renderCharts()
  } catch (error) {
    ElMessage.error(error.message || '加载模具数据失败')
  } finally {
    loading.value = false
  }
}

onMounted(() => {
  fetchData()
  window.addEventListener('resize', handleResize)
})

onBeforeUnmount(() => {
  window.removeEventListener('resize', handleResize)
  statusChart?.dispose()
  progressChart?.dispose()
})

watch(moldList, () => {
  nextTick(() => renderCharts())
})

const goToDetail = (id) => {
  router.push({ name: 'moldDetail', params: { id } })
}

const openCreateDialog = () => {
  isEditing.value = false
  editingId.value = null
  moldForm.value = {
    moldCode: `MD-${dayjs().format('YYYY')}-${String(moldList.value.length + 1).padStart(3, '0')}`,
    customerName: '',
    productName: '',
    moldType: '注塑模',
    cavityCount: '1出2',
    manager: '',
    budgetCost: 20000,
    priority: 2,
    orderTime: dayjs().format('YYYY-MM-DDTHH:mm:ss'),
    dueDate: dayjs().add(15, 'day').format('YYYY-MM-DDTHH:mm:ss')
  }
  dialogVisible.value = true
}

const openEditDialog = (row) => {
  isEditing.value = true
  editingId.value = row.id
  moldForm.value = {
    moldCode: row.moldCode,
    customerName: row.customerName || '',
    productName: row.productName || '',
    moldType: row.moldType || '注塑模',
    cavityCount: row.cavityCount || '1出1',
    manager: row.manager || '',
    budgetCost: row.budgetCost ?? 0,
    priority: row.priority || 2,
    orderTime: row.orderTime ? dayjs(row.orderTime).format('YYYY-MM-DDTHH:mm:ss') : dayjs().format('YYYY-MM-DDTHH:mm:ss'),
    dueDate: row.dueDate ? dayjs(row.dueDate).format('YYYY-MM-DDTHH:mm:ss') : null
  }
  dialogVisible.value = true
}

const submitMoldForm = async () => {
  if (!formRef.value) return
  try {
    await formRef.value.validate()
  } catch {
    return
  }

  submitting.value = true
  try {
    if (isEditing.value) {
      await moldApi.update(editingId.value, moldForm.value)
      ElMessage.success('模具档案已更新')
    } else {
      await moldApi.create(moldForm.value)
      ElMessage.success('模具创建成功')
    }
    dialogVisible.value = false
    await fetchData()
  } catch (error) {
    ElMessage.error(error.message || '保存失败')
  } finally {
    submitting.value = false
  }
}

const handleDeleteMold = async (row) => {
  try {
    await ElMessageBox.confirm(
      `确定删除模具「${row.moldCode}」及其关联的工序、图纸和试模记录吗？`,
      '删除确认',
      { type: 'warning', confirmButtonText: '确认删除', cancelButtonText: '取消' }
    )
    await moldApi.delete(row.id)
    ElMessage.success('模具已删除')
    await fetchData()
  } catch (error) {
    if (error !== 'cancel') {
      ElMessage.error(error.message || '删除失败')
    }
  }
}

const handleExport = () => {
  if (!filteredMolds.value.length) {
    ElMessage.warning('当前没有可导出的记录')
    return
  }
  exportToCsv(
    `模具生产台账_${dayjs().format('YYYYMMDD_HHmm')}.csv`,
    ['模具编号', '客户', '产品', '模具类型', '模穴', '担当', '优先级', '状态', '进度(%)', '计划交期', '交期预警', '接单时间'],
    filteredMolds.value.map(m => [
      m.moldCode,
      m.customerName || '',
      m.productName || '',
      m.moldType || '',
      m.cavityCount || '',
      m.manager || '',
      getPriorityMeta(m.priority).label,
      getMoldStatusMeta(m.status).text,
      m.progress ?? 0,
      formatDate(m.dueDate),
      getDeliveryRisk(m).label,
      formatTime(m.orderTime)
    ])
  )
  ElMessage.success('CSV 台账已导出')
}
</script>

<style scoped>
.dashboard-page {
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
  flex-wrap: wrap;
}

.kpi-5 {
  grid-template-columns: repeat(5, minmax(0, 1fr));
}

@media (max-width: 1200px) {
  .kpi-5 {
    grid-template-columns: repeat(3, minmax(0, 1fr));
  }
}

@media (max-width: 640px) {
  .kpi-5 {
    grid-template-columns: 1fr;
  }
}

.charts-grid {
  display: grid;
  grid-template-columns: 1fr 1.6fr;
  gap: 16px;
}

.chart-card {
  padding: 18px 20px;
}

.chart-header {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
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

.chart-box {
  height: 230px;
  width: 100%;
}

.table-section {
  padding: 20px;
}

.result-count {
  font-size: 13px;
  color: var(--ml-text-muted);
}

.mold-cell-head {
  display: flex;
  align-items: center;
  gap: 8px;
  flex-wrap: wrap;
}

.code-link {
  background: none;
  border: none;
  padding: 0;
  color: var(--ml-accent);
  font-weight: 700;
  font-size: 14px;
  cursor: pointer;
}

.code-link:hover {
  text-decoration: underline;
}

.mold-sub {
  font-size: 12px;
  color: var(--ml-text-muted);
  margin-top: 3px;
}

.type-text {
  font-size: 13px;
  font-weight: 500;
  color: var(--ml-text-primary);
}

.time-cell {
  font-size: 13px;
  color: var(--ml-text-secondary);
  font-variant-numeric: tabular-nums;
}

.row-actions {
  display: flex;
  align-items: center;
  gap: 6px;
  flex-wrap: wrap;
}

@media (max-width: 960px) {
  .charts-grid {
    grid-template-columns: 1fr;
  }
}
</style>