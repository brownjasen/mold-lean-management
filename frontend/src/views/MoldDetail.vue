<template>
  <div class="ml-page detail-page" v-loading="loading">
    <!-- 顶部导航与模具概况 -->
    <div class="ml-card header-card">
      <div class="header-top">
        <div class="header-title-wrap">
          <el-button :icon="ArrowLeft" plain @click="goBack">返回总览</el-button>
          <div class="title-block">
            <div class="code-row">
              <h1 class="mold-code">{{ mold?.moldCode || '加载中...' }}</h1>
              <el-tag v-if="mold" :type="getPriorityMeta(mold.priority).type" size="small" effect="light">
                {{ getPriorityMeta(mold.priority).label }}
              </el-tag>
              <el-tag v-if="mold" :type="getMoldStatusMeta(mold.status).type" size="small" effect="light">
                {{ getMoldStatusMeta(mold.status).text }}
              </el-tag>
            </div>
            <div class="meta-row" v-if="mold">
              <span>接单：{{ formatTime(mold.orderTime) }}</span>
              <span>投产：{{ formatTime(mold.startProductionTime, '未开始') }}</span>
              <span>完工：{{ formatTime(mold.completionTime, '进行中') }}</span>
            </div>
          </div>
        </div>

        <div class="header-actions" v-if="mold">
          <el-button
            v-if="normalizeMoldStatus(mold.status) === 'PENDING'"
            type="primary"
            @click="handleStartMold">
            开始生产
          </el-button>
          <el-button
            v-if="normalizeMoldStatus(mold.status) === 'PROCESSING'"
            type="success"
            @click="handleCompleteMold">
            标记完工
          </el-button>
        </div>
      </div>

      <div class="progress-banner" v-if="mold">
        <div class="progress-label">
          <span>总体生产进度（共 {{ processes.length }} 道工序，已完成 {{ completedProcessCount }} 道）</span>
          <span class="progress-num">{{ mold.progress }}%</span>
        </div>
        <MoldProgress :percentage="mold.progress" />
      </div>
    </div>

    <!-- 工序管理 -->
    <div class="ml-card section-card">
      <div class="section-header">
        <div>
          <h2 class="section-title">工序进度管理</h2>
          <p class="section-sub">六大工序模块实时联动模具总进度，支持状态流转与负责人指派</p>
        </div>
        <el-button type="primary" :icon="Plus" @click="openAddProcess">新增工序</el-button>
      </div>

      <el-tabs v-model="activeTab" class="module-tabs">
        <el-tab-pane name="ALL">
          <template #label>
            全部工序
            <span class="tab-badge">{{ completedProcessCount }}/{{ processes.length }}</span>
          </template>
          <ProcessList :processes="processes" @updated="fetchData" @edit="openEditProcess" />
        </el-tab-pane>

        <el-tab-pane v-for="mod in MODULE_TYPES" :key="mod.type" :name="mod.type">
          <template #label>
            {{ mod.name }}
            <span class="tab-badge">
              {{ getCompletedCountByModule(mod.type) }}/{{ getProcessesByModule(mod.type).length }}
            </span>
          </template>
          <ProcessList
            :processes="getProcessesByModule(mod.type)"
            @updated="fetchData"
            @edit="openEditProcess" />
        </el-tab-pane>
      </el-tabs>
    </div>

    <!-- 图纸管理 -->
    <div class="ml-card section-card">
      <div class="section-header">
        <div>
          <h2 class="section-title">设计图纸管理</h2>
          <p class="section-sub">点击图纸卡片可查看详情、版本号与源文件链接</p>
        </div>
        <el-button type="primary" plain :icon="Plus" @click="openAddBlueprint">新增图纸</el-button>
      </div>

      <BlueprintList :blueprints="blueprints" @updated="fetchData" @edit="openEditBlueprint" />
    </div>

    <!-- 新增/编辑工序弹窗 -->
    <el-dialog
      v-model="processDialogVisible"
      :title="editingProcessId ? '编辑工序' : '新增工序'"
      width="460px"
      destroy-on-close>
      <el-form ref="processFormRef" :model="processForm" :rules="processRules" label-width="90px">
        <el-form-item label="工序名称" prop="name">
          <el-input v-model="processForm.name" placeholder="例如：粗加工、热处理、首次试模" />
        </el-form-item>
        <el-form-item label="所属模块" prop="moduleType">
          <el-select v-model="processForm.moduleType" style="width: 100%">
            <el-option
              v-for="mod in MODULE_TYPES"
              :key="mod.type"
              :label="mod.name"
              :value="mod.type" />
          </el-select>
        </el-form-item>
        <el-form-item label="负责人">
          <el-input v-model="processForm.operator" placeholder="请输入操作负责人姓名" />
        </el-form-item>
        <el-form-item v-if="editingProcessId" label="当前状态">
          <el-select v-model="processForm.status" style="width: 100%">
            <el-option label="未开始" value="PENDING" />
            <el-option label="进行中" value="PROCESSING" />
            <el-option label="已完成" value="COMPLETED" />
          </el-select>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="processDialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="savingProcess" @click="submitProcess">保存</el-button>
      </template>
    </el-dialog>

    <!-- 新增/编辑图纸弹窗 -->
    <el-dialog
      v-model="blueprintDialogVisible"
      :title="editingBlueprintId ? '编辑图纸' : '新增图纸'"
      width="480px"
      destroy-on-close>
      <el-form ref="blueprintFormRef" :model="blueprintForm" :rules="blueprintRules" label-width="90px">
        <el-form-item label="图纸名称" prop="name">
          <el-input v-model="blueprintForm.name" placeholder="例如：模具总装图" />
        </el-form-item>
        <el-form-item label="版本号" prop="version">
          <el-input v-model="blueprintForm.version" placeholder="例如：V1.0" />
        </el-form-item>
        <el-form-item label="文件链接">
          <el-input v-model="blueprintForm.url" placeholder="https://... 或 /uploads/..." />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="blueprintDialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="savingBlueprint" @click="submitBlueprint">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { computed, onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { ArrowLeft, Plus } from '@element-plus/icons-vue'
import MoldProgress from '../components/MoldProgress.vue'
import ProcessList from '../components/ProcessList.vue'
import BlueprintList from '../components/BlueprintList.vue'
import { blueprintApi, moldApi, processApi } from '../api'
import {
  MODULE_TYPES,
  formatTime,
  getMoldStatusMeta,
  getPriorityMeta,
  normalizeModuleType,
  normalizeMoldStatus,
  normalizeProcessStatus
} from '../utils/format'

const route = useRoute()
const router = useRouter()

const loading = ref(false)
const mold = ref(null)
const processes = ref([])
const blueprints = ref([])
const activeTab = ref('ALL')

// Process dialog
const processDialogVisible = ref(false)
const editingProcessId = ref(null)
const savingProcess = ref(false)
const processFormRef = ref(null)
const processForm = ref({
  name: '',
  moduleType: 'FRAME',
  operator: '',
  status: 'PENDING'
})
const processRules = {
  name: [{ required: true, message: '请输入工序名称', trigger: 'blur' }],
  moduleType: [{ required: true, message: '请选择所属模块', trigger: 'change' }]
}

// Blueprint dialog
const blueprintDialogVisible = ref(false)
const editingBlueprintId = ref(null)
const savingBlueprint = ref(false)
const blueprintFormRef = ref(null)
const blueprintForm = ref({
  name: '',
  version: 'V1.0',
  url: ''
})
const blueprintRules = {
  name: [{ required: true, message: '请输入图纸名称', trigger: 'blur' }],
  version: [{ required: true, message: '请输入版本号', trigger: 'blur' }]
}

const completedProcessCount = computed(
  () => processes.value.filter(p => normalizeProcessStatus(p.status) === 'COMPLETED').length
)

const getProcessesByModule = (moduleType) =>
  processes.value.filter(p => normalizeModuleType(p.moduleType) === moduleType)

const getCompletedCountByModule = (moduleType) =>
  getProcessesByModule(moduleType).filter(p => normalizeProcessStatus(p.status) === 'COMPLETED').length

const fetchData = async () => {
  const id = route.params.id
  loading.value = true
  try {
    const [moldRes, processesRes, blueprintsRes] = await Promise.all([
      moldApi.getById(id),
      processApi.getByMoldId(id),
      blueprintApi.getByMoldId(id)
    ])
    mold.value = moldRes
      ? { ...moldRes, status: normalizeMoldStatus(moldRes.status) }
      : null
    processes.value = (processesRes || []).map(p => ({
      ...p,
      moduleType: normalizeModuleType(p.moduleType),
      status: normalizeProcessStatus(p.status)
    }))
    blueprints.value = blueprintsRes || []
  } catch (error) {
    ElMessage.error(error.message || '获取模具详情失败')
  } finally {
    loading.value = false
  }
}

onMounted(fetchData)

const goBack = () => {
  router.push('/')
}

const handleStartMold = async () => {
  try {
    await moldApi.start(mold.value.id)
    ElMessage.success('已开始生产')
    await fetchData()
  } catch (error) {
    ElMessage.error(error.message || '操作失败')
  }
}

const handleCompleteMold = async () => {
  try {
    await ElMessageBox.confirm('确定将此模具标记为已完工吗？进度将设为 100%。', '完工确认', {
      type: 'info',
      confirmButtonText: '确认完工',
      cancelButtonText: '取消'
    })
    await moldApi.complete(mold.value.id)
    ElMessage.success('模具已标记完工')
    await fetchData()
  } catch (error) {
    if (error !== 'cancel') {
      ElMessage.error(error.message || '操作失败')
    }
  }
}

const openAddProcess = () => {
  editingProcessId.value = null
  processForm.value = {
    name: '',
    moduleType: activeTab.value !== 'ALL' ? activeTab.value : 'FRAME',
    operator: '',
    status: 'PENDING'
  }
  processDialogVisible.value = true
}

const openEditProcess = (row) => {
  editingProcessId.value = row.id
  processForm.value = {
    name: row.name,
    moduleType: normalizeModuleType(row.moduleType),
    operator: row.operator || '',
    status: normalizeProcessStatus(row.status)
  }
  processDialogVisible.value = true
}

const submitProcess = async () => {
  if (!processFormRef.value) return
  try {
    await processFormRef.value.validate()
  } catch {
    return
  }

  savingProcess.value = true
  try {
    const payload = {
      moldId: Number(route.params.id),
      name: processForm.value.name,
      moduleType: processForm.value.moduleType,
      operator: processForm.value.operator,
      status: editingProcessId.value ? processForm.value.status : undefined
    }
    if (editingProcessId.value) {
      await processApi.update(editingProcessId.value, payload)
      ElMessage.success('工序已更新')
    } else {
      await processApi.create(payload)
      ElMessage.success('工序已添加')
    }
    processDialogVisible.value = false
    await fetchData()
  } catch (error) {
    ElMessage.error(error.message || '保存工序失败')
  } finally {
    savingProcess.value = false
  }
}

const openAddBlueprint = () => {
  editingBlueprintId.value = null
  blueprintForm.value = {
    name: '',
    version: 'V1.0',
    url: ''
  }
  blueprintDialogVisible.value = true
}

const openEditBlueprint = (bp) => {
  editingBlueprintId.value = bp.id
  blueprintForm.value = {
    name: bp.name,
    version: bp.version,
    url: bp.url || ''
  }
  blueprintDialogVisible.value = true
}

const submitBlueprint = async () => {
  if (!blueprintFormRef.value) return
  try {
    await blueprintFormRef.value.validate()
  } catch {
    return
  }

  savingBlueprint.value = true
  try {
    const payload = {
      moldId: Number(route.params.id),
      name: blueprintForm.value.name,
      version: blueprintForm.value.version,
      url: blueprintForm.value.url
    }
    if (editingBlueprintId.value) {
      await blueprintApi.update(editingBlueprintId.value, payload)
      ElMessage.success('图纸已更新')
    } else {
      await blueprintApi.create(payload)
      ElMessage.success('图纸已添加')
    }
    blueprintDialogVisible.value = false
    await fetchData()
  } catch (error) {
    ElMessage.error(error.message || '保存图纸失败')
  } finally {
    savingBlueprint.value = false
  }
}
</script>

<style scoped>
.detail-page {
  display: flex;
  flex-direction: column;
  gap: 20px;
}

.header-card,
.section-card {
  padding: 20px 24px;
}

.header-top {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  flex-wrap: wrap;
  gap: 16px;
}

.header-title-wrap {
  display: flex;
  align-items: flex-start;
  gap: 16px;
  flex-wrap: wrap;
}

.title-block {
  display: flex;
  flex-direction: column;
  gap: 6px;
}

.code-row {
  display: flex;
  align-items: center;
  gap: 10px;
  flex-wrap: wrap;
}

.mold-code {
  font-size: 22px;
  font-weight: 700;
  color: var(--ml-text-primary);
}

.meta-row {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 18px;
  font-size: 13px;
  color: var(--ml-text-muted);
}

.header-actions {
  display: flex;
  align-items: center;
  gap: 10px;
}

.progress-banner {
  margin-top: 18px;
  padding-top: 16px;
  border-top: 1px solid var(--ml-border);
}

.progress-label {
  display: flex;
  align-items: center;
  justify-content: space-between;
  font-size: 13px;
  color: var(--ml-text-secondary);
  margin-bottom: 8px;
}

.progress-num {
  font-weight: 700;
  color: var(--ml-text-primary);
}

.section-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  flex-wrap: wrap;
  gap: 12px;
  margin-bottom: 14px;
}

.section-title {
  font-size: 17px;
  font-weight: 600;
  color: var(--ml-text-primary);
}

.section-sub {
  font-size: 12px;
  color: var(--ml-text-muted);
  margin-top: 2px;
}

.tab-badge {
  display: inline-block;
  margin-left: 6px;
  padding: 0 6px;
  font-size: 11px;
  line-height: 18px;
  border-radius: 99px;
  background: var(--ml-bg-muted);
  color: var(--ml-text-secondary);
}
</style>