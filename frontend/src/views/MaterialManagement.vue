<template>
  <div class="ml-page material-page">
    <!-- 顶部标题与操作 -->
    <div class="page-head">
      <div>
        <h1 class="page-title">物料库存管理</h1>
        <p class="page-desc">实时监控安全库存预警，记录每笔入库与领料出库明细</p>
      </div>
      <div class="head-actions">
        <el-button :icon="Tickets" @click="openAllTransactions">出入库流水</el-button>
        <el-button :icon="Download" @click="handleExport">导出 CSV</el-button>
        <el-button type="primary" :icon="Plus" @click="openCreateMaterial">新增物料</el-button>
      </div>
    </div>

    <!-- KPI 卡片 -->
    <div class="ml-kpi-grid kpi-3">
      <div class="ml-kpi-card">
        <div>
          <div class="ml-kpi-label">物料种类</div>
          <div class="ml-kpi-value">{{ stats.totalMaterials }}</div>
          <div class="ml-kpi-sub">在库管理 SKU</div>
        </div>
        <div class="ml-kpi-icon blue">
          <el-icon :size="22"><Goods /></el-icon>
        </div>
      </div>

      <div class="ml-kpi-card">
        <div>
          <div class="ml-kpi-label">库存预警</div>
          <div class="ml-kpi-value" style="color: var(--ml-danger)">{{ stats.lowStockCount }}</div>
          <div class="ml-kpi-sub">低于安全库存需补货</div>
        </div>
        <div class="ml-kpi-icon red">
          <el-icon :size="22"><Warning /></el-icon>
        </div>
      </div>

      <div class="ml-kpi-card">
        <div>
          <div class="ml-kpi-label">库存正常</div>
          <div class="ml-kpi-value" style="color: var(--ml-success)">{{ stats.normalStockCount }}</div>
          <div class="ml-kpi-sub">满足当前排产需求</div>
        </div>
        <div class="ml-kpi-icon green">
          <el-icon :size="22"><CircleCheck /></el-icon>
        </div>
      </div>
    </div>

    <!-- 物料列表 -->
    <div class="ml-card table-section">
      <div class="ml-toolbar">
        <div class="ml-toolbar-left">
          <el-input
            v-model="searchKeyword"
            placeholder="搜索物料编号或名称..."
            clearable
            :prefix-icon="Search"
            style="width: 240px"
            @input="handleSearchChange" />
          <el-select v-model="stockFilter" style="width: 150px">
            <el-option label="全部库存状态" value="ALL" />
            <el-option label="库存不足" value="LOW" />
            <el-option label="库存偏低" value="WARNING" />
            <el-option label="库存充足" value="NORMAL" />
          </el-select>
        </div>
        <div class="ml-toolbar-right">
          <span class="result-count">共 {{ filteredMaterials.length }} 种物料</span>
        </div>
      </div>

      <el-table
        v-loading="loading"
        :data="filteredMaterials"
        border
        stripe
        style="width: 100%"
        empty-text="暂无匹配的物料数据">
        <el-table-column label="物料编号" prop="code" min-width="110" />
        <el-table-column label="物料名称" prop="name" min-width="130">
          <template #default="{ row }">
            <span class="mat-name">{{ row.name }}</span>
          </template>
        </el-table-column>
        <el-table-column label="规格型号" prop="specification" min-width="170" />
        <el-table-column label="单位" prop="unit" min-width="75" align="center" />

        <el-table-column label="当前库存" min-width="110" align="center">
          <template #default="{ row }">
            <span
              class="stock-num"
              :class="{ 'is-low': row.currentStock < row.safetyStock }">
              {{ row.currentStock }}
            </span>
          </template>
        </el-table-column>

        <el-table-column label="安全库存" prop="safetyStock" min-width="100" align="center" />

        <el-table-column label="状态" min-width="105" align="center">
          <template #default="{ row }">
            <el-tag :type="getStockStatusMeta(row).type" size="small" effect="light">
              {{ getStockStatusMeta(row).text }}
            </el-tag>
          </template>
        </el-table-column>

        <el-table-column label="操作" min-width="280" fixed="right">
          <template #default="{ row }">
            <div class="row-actions">
              <el-button size="small" type="success" plain @click="openStockDialog(row, 'in')">
                入库
              </el-button>
              <el-button size="small" type="warning" plain @click="openStockDialog(row, 'out')">
                出库
              </el-button>
              <el-button size="small" link type="primary" @click="openMaterialTransactions(row)">
                流水
              </el-button>
              <el-button size="small" link type="primary" @click="openEditMaterial(row)">
                编辑
              </el-button>
              <el-button size="small" link type="danger" @click="handleDeleteMaterial(row)">
                删除
              </el-button>
            </div>
          </template>
        </el-table-column>
      </el-table>
    </div>

    <!-- 入库/出库对话框 -->
    <el-dialog
      :title="txType === 'in' ? '物料入库登记' : '物料出库登记'"
      v-model="txDialogVisible"
      width="460px"
      destroy-on-close>
      <el-form :model="txForm" label-width="92px">
        <el-form-item label="物料名称">
          <strong>{{ currentMaterial?.name }}（{{ currentMaterial?.code }}）</strong>
        </el-form-item>
        <el-form-item label="当前库存">
          <span class="current-stock-hint">
            {{ currentMaterial?.currentStock }} {{ currentMaterial?.unit }}
          </span>
        </el-form-item>
        <el-form-item :label="txType === 'in' ? '入库数量' : '出库数量'" required>
          <el-input-number
            v-model="txForm.quantity"
            :min="1"
            :max="txType === 'out' ? Math.max(1, currentMaterial?.currentStock || 1) : 100000" />
        </el-form-item>
        <el-form-item label="备注说明">
          <el-input
            v-model="txForm.remark"
            type="textarea"
            :rows="3"
            placeholder="例如：采购补货、MD-2026-001 领料" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="txDialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="txSubmitting" @click="submitTransaction">
          确认{{ txType === 'in' ? '入库' : '出库' }}
        </el-button>
      </template>
    </el-dialog>

    <!-- 新增/编辑物料对话框 -->
    <el-dialog
      :title="editingMaterialId ? '编辑物料信息' : '新增物料'"
      v-model="matDialogVisible"
      width="480px"
      destroy-on-close>
      <el-form ref="matFormRef" :model="matForm" :rules="matRules" label-width="92px">
        <el-form-item label="物料编号" prop="code">
          <el-input v-model="matForm.code" placeholder="例如：MAT-009" />
        </el-form-item>
        <el-form-item label="物料名称" prop="name">
          <el-input v-model="matForm.name" placeholder="例如：H13热作模具钢" />
        </el-form-item>
        <el-form-item label="规格型号">
          <el-input v-model="matForm.specification" placeholder="例如：200×300×50mm" />
        </el-form-item>
        <el-form-item label="计量单位" prop="unit">
          <el-input v-model="matForm.unit" placeholder="块 / 个 / 根 / 桶" />
        </el-form-item>
        <el-form-item v-if="!editingMaterialId" label="初始库存">
          <el-input-number v-model="matForm.currentStock" :min="0" :max="100000" />
        </el-form-item>
        <el-form-item label="安全库存" prop="safetyStock">
          <el-input-number v-model="matForm.safetyStock" :min="0" :max="100000" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="matDialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="matSubmitting" @click="submitMaterial">保存</el-button>
      </template>
    </el-dialog>

    <!-- 出入库流水抽屉 -->
    <el-drawer
      v-model="drawerVisible"
      :title="drawerTitle"
      size="620px">
      <el-table
        v-loading="drawerLoading"
        :data="transactions"
        border
        stripe
        size="small"
        empty-text="暂无出入库流水记录">
        <el-table-column label="时间" min-width="135">
          <template #default="{ row }">{{ formatTime(row.createdAt) }}</template>
        </el-table-column>
        <el-table-column label="物料" min-width="130">
          <template #default="{ row }">
            <div>{{ row.materialName }}</div>
            <div class="tx-code">{{ row.materialCode }}</div>
          </template>
        </el-table-column>
        <el-table-column label="类型" width="75" align="center">
          <template #default="{ row }">
            <el-tag :type="row.type === 'IN' ? 'success' : 'warning'" size="small">
              {{ row.type === 'IN' ? '入库' : '出库' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="数量" width="75" align="center">
          <template #default="{ row }">
            <strong :style="{ color: row.type === 'IN' ? '#16a34a' : '#d97706' }">
              {{ row.type === 'IN' ? '+' : '-' }}{{ row.quantity }}
            </strong>
          </template>
        </el-table-column>
        <el-table-column label="库存变化" width="105" align="center">
          <template #default="{ row }">{{ row.beforeStock }} → {{ row.afterStock }}</template>
        </el-table-column>
        <el-table-column label="备注" prop="remark" min-width="120" show-overflow-tooltip />
      </el-table>
    </el-drawer>
  </div>
</template>

<script setup>
import { computed, onMounted, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import {
  CircleCheck,
  Download,
  Goods,
  Plus,
  Search,
  Tickets,
  Warning
} from '@element-plus/icons-vue'
import dayjs from 'dayjs'
import { materialApi } from '../api'
import { exportToCsv, formatTime } from '../utils/format'

const loading = ref(false)
const materials = ref([])
const stats = ref({
  totalMaterials: 0,
  lowStockCount: 0,
  normalStockCount: 0
})

const searchKeyword = ref('')
const stockFilter = ref('ALL')

// Stock in/out dialog
const txDialogVisible = ref(false)
const txType = ref('in')
const txSubmitting = ref(false)
const currentMaterial = ref(null)
const txForm = ref({ quantity: 1, remark: '' })

// Create/Edit material dialog
const matDialogVisible = ref(false)
const editingMaterialId = ref(null)
const matSubmitting = ref(false)
const matFormRef = ref(null)
const matForm = ref({
  code: '',
  name: '',
  specification: '',
  unit: '个',
  currentStock: 0,
  safetyStock: 10
})
const matRules = {
  code: [{ required: true, message: '请输入物料编号', trigger: 'blur' }],
  name: [{ required: true, message: '请输入物料名称', trigger: 'blur' }],
  unit: [{ required: true, message: '请输入计量单位', trigger: 'blur' }]
}

// Transaction drawer
const drawerVisible = ref(false)
const drawerLoading = ref(false)
const drawerTitle = ref('出入库流水')
const transactions = ref([])

const getStockLevel = (m) => {
  if (m.currentStock < m.safetyStock) return 'LOW'
  if (m.currentStock < m.safetyStock * 2) return 'WARNING'
  return 'NORMAL'
}

const getStockStatusMeta = (m) => {
  const lv = getStockLevel(m)
  if (lv === 'LOW') return { text: '库存不足', type: 'danger' }
  if (lv === 'WARNING') return { text: '库存偏低', type: 'warning' }
  return { text: '库存充足', type: 'success' }
}

const filteredMaterials = computed(() => {
  return materials.value.filter(m => {
    if (stockFilter.value === 'ALL') return true
    return getStockLevel(m) === stockFilter.value
  })
})

const fetchData = async () => {
  loading.value = true
  try {
    const kw = searchKeyword.value.trim()
    const [listRes, statsRes] = await Promise.all([
      kw ? materialApi.search(kw) : materialApi.getList(),
      materialApi.getStatistics()
    ])
    materials.value = listRes || []
    stats.value = {
      totalMaterials: statsRes?.totalMaterials || 0,
      lowStockCount: statsRes?.lowStockCount || 0,
      normalStockCount: statsRes?.normalStockCount || 0
    }
  } catch (error) {
    ElMessage.error(error.message || '加载物料数据失败')
  } finally {
    loading.value = false
  }
}

let searchTimer = null
const handleSearchChange = () => {
  clearTimeout(searchTimer)
  searchTimer = setTimeout(fetchData, 220)
}

onMounted(fetchData)

const openStockDialog = (material, type) => {
  currentMaterial.value = material
  txType.value = type
  txForm.value = { quantity: 1, remark: '' }
  txDialogVisible.value = true
}

const submitTransaction = async () => {
  txSubmitting.value = true
  try {
    const data = {
      quantity: txForm.value.quantity,
      remark: txForm.value.remark
    }
    if (txType.value === 'in') {
      await materialApi.inStock(currentMaterial.value.id, data)
      ElMessage.success('入库成功')
    } else {
      await materialApi.outStock(currentMaterial.value.id, data)
      ElMessage.success('出库成功')
    }
    txDialogVisible.value = false
    await fetchData()
  } catch (error) {
    ElMessage.error(error.message || '操作失败')
  } finally {
    txSubmitting.value = false
  }
}

const openCreateMaterial = () => {
  editingMaterialId.value = null
  matForm.value = {
    code: `MAT-${String(materials.value.length + 1).padStart(3, '0')}`,
    name: '',
    specification: '',
    unit: '个',
    currentStock: 0,
    safetyStock: 10
  }
  matDialogVisible.value = true
}

const openEditMaterial = (row) => {
  editingMaterialId.value = row.id
  matForm.value = {
    code: row.code,
    name: row.name,
    specification: row.specification || '',
    unit: row.unit || '个',
    currentStock: row.currentStock,
    safetyStock: row.safetyStock
  }
  matDialogVisible.value = true
}

const submitMaterial = async () => {
  if (!matFormRef.value) return
  try {
    await matFormRef.value.validate()
  } catch {
    return
  }

  matSubmitting.value = true
  try {
    if (editingMaterialId.value) {
      await materialApi.update(editingMaterialId.value, matForm.value)
      ElMessage.success('物料信息已更新')
    } else {
      await materialApi.create(matForm.value)
      ElMessage.success('物料新增成功')
    }
    matDialogVisible.value = false
    await fetchData()
  } catch (error) {
    ElMessage.error(error.message || '保存失败')
  } finally {
    matSubmitting.value = false
  }
}

const handleDeleteMaterial = async (row) => {
  try {
    await ElMessageBox.confirm(`确定删除物料「${row.name} (${row.code})」吗？`, '删除确认', {
      type: 'warning',
      confirmButtonText: '确认删除',
      cancelButtonText: '取消'
    })
    await materialApi.delete(row.id)
    ElMessage.success('物料已删除')
    await fetchData()
  } catch (error) {
    if (error !== 'cancel') {
      ElMessage.error(error.message || '删除失败')
    }
  }
}

const openAllTransactions = async () => {
  drawerTitle.value = '最近出入库流水（最新 50 条）'
  drawerVisible.value = true
  drawerLoading.value = true
  try {
    transactions.value = (await materialApi.getRecentTransactions()) || []
  } catch (error) {
    ElMessage.error(error.message || '加载流水失败')
  } finally {
    drawerLoading.value = false
  }
}

const openMaterialTransactions = async (row) => {
  drawerTitle.value = `出入库流水 · ${row.name} (${row.code})`
  drawerVisible.value = true
  drawerLoading.value = true
  try {
    transactions.value = (await materialApi.getTransactions(row.id)) || []
  } catch (error) {
    ElMessage.error(error.message || '加载流水失败')
  } finally {
    drawerLoading.value = false
  }
}

const handleExport = () => {
  if (!filteredMaterials.value.length) {
    ElMessage.warning('当前没有可导出的记录')
    return
  }
  exportToCsv(
    `物料库存清单_${dayjs().format('YYYYMMDD_HHmm')}.csv`,
    ['物料编号', '物料名称', '规格型号', '单位', '当前库存', '安全库存', '库存状态'],
    filteredMaterials.value.map(m => [
      m.code,
      m.name,
      m.specification || '',
      m.unit || '',
      m.currentStock,
      m.safetyStock,
      getStockStatusMeta(m).text
    ])
  )
  ElMessage.success('CSV 库存清单已导出')
}
</script>

<style scoped>
.material-page {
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

.kpi-3 {
  grid-template-columns: repeat(3, minmax(0, 1fr));
}

@media (max-width: 768px) {
  .kpi-3 {
    grid-template-columns: 1fr;
  }
}

.table-section {
  padding: 20px;
}

.result-count {
  font-size: 13px;
  color: var(--ml-text-muted);
}

.mat-name {
  font-weight: 600;
  color: var(--ml-text-primary);
}

.stock-num {
  font-size: 16px;
  font-weight: 700;
  color: var(--ml-text-primary);
  font-variant-numeric: tabular-nums;
}

.stock-num.is-low {
  color: var(--ml-danger);
}

.row-actions {
  display: flex;
  align-items: center;
  gap: 6px;
}

.current-stock-hint {
  font-size: 15px;
  font-weight: 600;
  color: var(--ml-accent);
}

.tx-code {
  font-size: 11px;
  color: var(--ml-text-muted);
}
</style>