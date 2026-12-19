<template>
  <div class="ml-page detail-page" v-loading="loading">
    <!-- 顶部模具业务档案卡片 -->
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
              <el-tag v-if="mold" :type="deliveryRisk.type" size="small" effect="dark">
                {{ deliveryRisk.label }}
              </el-tag>
            </div>
            <div class="profile-row" v-if="mold">
              <span><strong>客户：</strong>{{ mold.customerName || '未填写' }}</span>
              <span><strong>产品：</strong>{{ mold.productName || '未填写' }}</span>
              <span><strong>类型/穴数：</strong>{{ mold.moldType || '-' }} · {{ mold.cavityCount || '-' }}</span>
              <span><strong>担当：</strong>{{ mold.manager || '-' }}</span>
            </div>
            <div class="meta-row" v-if="mold">
              <span>接单：{{ formatTime(mold.orderTime) }}</span>
              <span>投产：{{ formatTime(mold.startProductionTime, '未开始') }}</span>
              <span>计划交期：{{ formatDate(mold.dueDate, '未设') }}</span>
              <span>预算物料：{{ mold.budgetCost ? formatCurrency(mold.budgetCost) : '未设' }}</span>
              <span>已领料成本：<strong class="cost-highlight">{{ formatCurrency(moldCostSummary.totalCost) }}</strong></span>
            </div>
          </div>
        </div>

        <div class="header-actions" v-if="mold">
          <el-button :icon="Cellphone" plain @click="router.push(`/scan/${mold.id}`)">
            扫码报工
          </el-button>
          <el-button
            v-if="authStore.isAdmin && normalizeMoldStatus(mold.status) === 'PENDING'"
            type="primary"
            @click="handleStartMold">
            开始生产
          </el-button>
          <el-button
            v-if="authStore.isAdmin && normalizeMoldStatus(mold.status) === 'PROCESSING'"
            type="success"
            @click="handleCompleteMold">
            标记完工
          </el-button>
        </div>
      </div>

      <div class="progress-banner" v-if="mold">
        <div class="progress-label">
          <span>总体生产进度（共 {{ processes.length }} 道工序，已完成 {{ completedProcessCount }} 道，累计工时 {{ totalActualHours }}h / 计划 {{ totalPlannedHours }}h）</span>
          <span class="progress-num">{{ mold.progress }}%</span>
        </div>
        <MoldProgress :percentage="mold.progress" />
      </div>
    </div>

    <!-- 业务页签：工序 / 试模与修模闭环 / 领料与成本 / 图纸 -->
    <div class="ml-card section-card">
      <el-tabs v-model="mainTab">
        <!-- 1. 工序管理 -->
        <el-tab-pane name="processes">
          <template #label>
            工序进度 <span class="tab-badge">{{ completedProcessCount }}/{{ processes.length }}</span>
          </template>

          <div class="section-header">
            <div class="section-sub">六大工序模块支持机台派工、计划/实际工时、暂停异常上报并自动联动总进度</div>
            <el-button v-if="authStore.isAdmin" type="primary" :icon="Plus" @click="openAddProcess">新增工序</el-button>
          </div>

          <el-tabs v-model="activeModuleTab" type="card" class="module-tabs">
            <el-tab-pane name="ALL">
              <template #label>全部 ({{ completedProcessCount }}/{{ processes.length }})</template>
              <ProcessList :processes="processes" @updated="fetchData" @edit="openEditProcess" />
            </el-tab-pane>
            <el-tab-pane v-for="mod in MODULE_TYPES" :key="mod.type" :name="mod.type">
              <template #label>
                {{ mod.name }} ({{ getCompletedCountByModule(mod.type) }}/{{ getProcessesByModule(mod.type).length }})
              </template>
              <ProcessList
                :processes="getProcessesByModule(mod.type)"
                @updated="fetchData"
                @edit="openEditProcess" />
            </el-tab-pane>
          </el-tabs>
        </el-tab-pane>

        <!-- 2. T0/T1/T2 试模与修模闭环 -->
        <el-tab-pane name="trials">
          <template #label>
            试模与修模闭环 <span class="tab-badge">{{ openTrialCount }} 待处理</span>
          </template>

          <div class="section-header">
            <div class="section-sub">记录每次 T0/T1/T2 试模结论、缺陷图片、原因分析与修模整改验收状态</div>
            <el-button type="primary" :icon="Plus" @click="openAddTrial">登记试模记录</el-button>
          </div>

          <el-empty v-if="trials.length === 0" description="暂无试模记录" />

          <div v-else class="trial-list">
            <div v-for="tr in trials" :key="tr.id" class="trial-card">
              <div class="trial-card-head">
                <div class="trial-badges">
                  <el-tag size="small" type="primary" effect="dark">{{ tr.trialRound }}</el-tag>
                  <el-tag :type="getTrialResultMeta(tr.result).type" size="small" effect="light">
                    {{ getTrialResultMeta(tr.result).text }}
                  </el-tag>
                  <el-tag :type="getIssueStatusMeta(tr.issueStatus).type" size="small" effect="plain">
                    {{ getIssueStatusMeta(tr.issueStatus).text }}
                  </el-tag>
                  <span class="trial-meta-text">
                    机台：{{ tr.machineCode || '-' }} · 责任人：{{ tr.owner || '-' }} · {{ formatTime(tr.trialDate) }}
                  </span>
                </div>
                <div v-if="authStore.isAdmin" class="trial-actions">
                  <el-button
                    v-if="tr.issueStatus === 'OPEN'"
                    size="small"
                    type="warning"
                    plain
                    @click="changeTrialStatus(tr, 'IN_REPAIR')">
                    开始修模
                  </el-button>
                  <el-button
                    v-if="tr.issueStatus === 'IN_REPAIR'"
                    size="small"
                    type="primary"
                    plain
                    @click="changeTrialStatus(tr, 'VERIFIED')">
                    提交验收
                  </el-button>
                  <el-button
                    v-if="tr.issueStatus === 'VERIFIED'"
                    size="small"
                    type="success"
                    plain
                    @click="changeTrialStatus(tr, 'CLOSED')">
                    关闭闭环
                  </el-button>
                  <el-button size="small" link type="primary" @click="openEditTrial(tr)">编辑</el-button>
                  <el-button size="small" link type="danger" @click="deleteTrial(tr)">删除</el-button>
                </div>
              </div>

              <div class="trial-grid">
                <div>
                  <div class="trial-field-label">试模问题 / 现象</div>
                  <div class="trial-field-val">{{ tr.defectSummary || '-' }}</div>
                </div>
                <div>
                  <div class="trial-field-label">原因分析</div>
                  <div class="trial-field-val">{{ tr.rootCause || '-' }}</div>
                </div>
                <div>
                  <div class="trial-field-label">修模方案 / 整改措施</div>
                  <div class="trial-field-val">{{ tr.correctiveAction || '-' }}</div>
                </div>
              </div>

              <div v-if="tr.photoUrl" class="trial-photo">
                <el-image
                  :src="tr.photoUrl"
                  :preview-src-list="[tr.photoUrl]"
                  fit="cover"
                  style="width: 110px; height: 78px; border-radius: 6px; border: 1px solid var(--ml-border)" />
              </div>
            </div>
          </div>
        </el-tab-pane>

        <!-- 3. 按模领料与成本核算 -->
        <el-tab-pane name="materials">
          <template #label>
            领料与成本 <span class="tab-badge">{{ moldCostSummary.transactions.length }}</span>
          </template>

          <div class="cost-banner">
            <div class="cost-stat">
              <span class="cost-label">本模累计领料成本</span>
              <span class="cost-value">{{ formatCurrency(moldCostSummary.totalCost) }}</span>
            </div>
            <div class="cost-stat" v-if="mold?.budgetCost">
              <span class="cost-label">物料预算 / 占比</span>
              <span class="cost-value-sub">
                {{ formatCurrency(mold.budgetCost) }}
                （已用 {{ Math.round((moldCostSummary.totalCost / mold.budgetCost) * 100) }}%）
              </span>
            </div>
            <el-button type="primary" :icon="Plus" @click="openQuickOutbound">本模领料出库</el-button>
          </div>

          <el-table
            :data="moldCostSummary.transactions"
            border
            stripe
            empty-text="该模具暂无关联领料记录">
            <el-table-column label="时间" min-width="145">
              <template #default="{ row }">{{ formatTime(row.createdAt) }}</template>
            </el-table-column>
            <el-table-column label="物料编号" prop="materialCode" min-width="110" />
            <el-table-column label="物料名称" prop="materialName" min-width="135" />
            <el-table-column label="领用数量" min-width="95" align="center">
              <template #default="{ row }">{{ row.quantity }}</template>
            </el-table-column>
            <el-table-column label="单价" min-width="105" align="right">
              <template #default="{ row }">{{ formatCurrency(row.unitPrice) }}</template>
            </el-table-column>
            <el-table-column label="小计金额" min-width="115" align="right">
              <template #default="{ row }">
                <strong style="color: var(--ml-accent)">{{ formatCurrency(row.totalCost) }}</strong>
              </template>
            </el-table-column>
            <el-table-column label="用途备注" prop="remark" min-width="160" show-overflow-tooltip />
          </el-table>
        </el-tab-pane>

        <!-- 4. 设计图纸 -->
        <el-tab-pane name="blueprints">
          <template #label>
            设计图纸 <span class="tab-badge">{{ blueprints.length }}</span>
          </template>

          <div class="section-header">
            <div class="section-sub">点击图纸卡片可查看详情、版本号与源文件链接</div>
            <el-button v-if="authStore.isAdmin" type="primary" plain :icon="Plus" @click="openAddBlueprint">新增图纸</el-button>
          </div>

          <BlueprintList :blueprints="blueprints" @updated="fetchData" @edit="openEditBlueprint" />
        </el-tab-pane>
      </el-tabs>
    </div>

    <!-- 新增/编辑工序弹窗 -->
    <el-dialog
      v-model="processDialogVisible"
      :title="editingProcessId ? '编辑工序与派工' : '新增工序与派工'"
      width="540px"
      destroy-on-close>
      <el-form ref="processFormRef" :model="processForm" :rules="processRules" label-width="92px">
        <el-form-item label="工序名称" prop="name">
          <el-input v-model="processForm.name" placeholder="例如：型腔 CNC 精加工、电火花" />
        </el-form-item>
        <el-row :gutter="12">
          <el-col :span="12">
            <el-form-item label="所属模块" prop="moduleType">
              <el-select v-model="processForm.moduleType" style="width: 100%">
                <el-option v-for="mod in MODULE_TYPES" :key="mod.type" :label="mod.name" :value="mod.type" />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="加工机台">
              <el-select v-model="processForm.machineCode" clearable filterable allow-create placeholder="选择或输入机台" style="width: 100%">
                <el-option v-for="mc in MACHINE_OPTIONS" :key="mc" :label="mc" :value="mc" />
              </el-select>
            </el-form-item>
          </el-col>
        </el-row>
        <el-row :gutter="12">
          <el-col :span="12">
            <el-form-item label="负责人">
              <el-input v-model="processForm.operator" placeholder="操作员姓名" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="计划工时(h)">
              <el-input-number v-model="processForm.plannedHours" :min="0.5" :max="500" :step="1" style="width: 100%" />
            </el-form-item>
          </el-col>
        </el-row>
        <el-row :gutter="12">
          <el-col :span="12">
            <el-form-item label="计划开始">
              <el-date-picker
                v-model="processForm.plannedStart"
                type="datetime"
                value-format="YYYY-MM-DDTHH:mm:ss"
                style="width: 100%" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="计划完成">
              <el-date-picker
                v-model="processForm.plannedEnd"
                placeholder="留空按计划工时推算"
                type="datetime"
                value-format="YYYY-MM-DDTHH:mm:ss"
                style="width: 100%" />
            </el-form-item>
          </el-col>
        </el-row>
        <el-alert v-if="scheduleError" type="error" :title="scheduleError" show-icon :closable="false" />
        <el-form-item v-if="editingProcessId" label="当前状态">
          <el-select v-model="processForm.status" style="width: 100%">
            <el-option label="未开始" value="PENDING" />
            <el-option label="进行中" value="PROCESSING" />
            <el-option label="已暂停" value="PAUSED" />
            <el-option label="已完成" value="COMPLETED" />
          </el-select>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="processDialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="savingProcess" @click="submitProcess">保存</el-button>
      </template>
    </el-dialog>

    <!-- 试模与修模记录弹窗 -->
    <el-dialog
      v-model="trialDialogVisible"
      :title="editingTrialId ? '编辑试模记录' : '登记试模与修模单'"
      width="560px"
      destroy-on-close>
      <el-form ref="trialFormRef" :model="trialForm" :rules="trialRules" label-width="92px">
        <el-row :gutter="12">
          <el-col :span="12">
            <el-form-item label="试模轮次" prop="trialRound">
              <el-select v-model="trialForm.trialRound" filterable allow-create style="width: 100%">
                <el-option label="T0 首试" value="T0" />
                <el-option label="T1 复试" value="T1" />
                <el-option label="T2 终试" value="T2" />
                <el-option label="T3 量产验证" value="T3" />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="试模结论" prop="result">
              <el-select v-model="trialForm.result" style="width: 100%">
                <el-option label="试模合格 (PASS)" value="PASS" />
                <el-option label="条件放行" value="CONDITIONAL" />
                <el-option label="不合格/需修模" value="FAIL" />
              </el-select>
            </el-form-item>
          </el-col>
        </el-row>
        <el-row :gutter="12">
          <el-col :span="12">
            <el-form-item label="试模机台">
              <el-input v-model="trialForm.machineCode" placeholder="INJ-01" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="整改责任人">
              <el-input v-model="trialForm.owner" placeholder="负责人姓名" />
            </el-form-item>
          </el-col>
        </el-row>
        <el-form-item label="缺陷现象">
          <el-input v-model="trialForm.defectSummary" type="textarea" :rows="2" placeholder="如：分型面跑披锋、缩水、拉白..." />
        </el-form-item>
        <el-form-item label="原因分析">
          <el-input v-model="trialForm.rootCause" type="textarea" :rows="2" placeholder="分析结构/工艺原因" />
        </el-form-item>
        <el-form-item label="修模方案">
          <el-input v-model="trialForm.correctiveAction" type="textarea" :rows="2" placeholder="具体补焊/放电/加排气等方案" />
        </el-form-item>
        <el-form-item label="现场图片">
          <input type="file" accept="image/*" @change="handleTrialPhotoUpload" />
          <div v-if="trialForm.photoUrl" style="margin-top: 8px">
            <img :src="trialForm.photoUrl" alt="预览" style="max-height: 90px; border-radius: 6px; border: 1px solid #e2e8f0" />
          </div>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="trialDialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="savingTrial" @click="submitTrial">保存</el-button>
      </template>
    </el-dialog>

    <!-- 本模快速领料弹窗 -->
    <el-dialog v-model="outboundDialogVisible" :title="`本模领料出库 · ${mold?.moldCode || ''}`" width="460px" destroy-on-close>
      <el-form :model="outboundForm" label-width="90px">
        <el-form-item label="选择物料" required>
          <el-select v-model="outboundForm.materialId" filterable placeholder="请选择需领用的物料" style="width: 100%">
            <el-option
              v-for="mat in allMaterials"
              :key="mat.id"
              :label="`${mat.code} · ${mat.name} (库存 ${mat.currentStock} ${mat.unit} · ${formatCurrency(mat.unitPrice)})`"
              :value="mat.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="领用数量" required>
          <el-input-number v-model="outboundForm.quantity" :min="1" :max="10000" />
        </el-form-item>
        <el-form-item label="用途说明">
          <el-input v-model="outboundForm.remark" placeholder="例如：型腔补料、装配标准件" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="outboundDialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="savingOutbound" @click="submitQuickOutbound">确认领料</el-button>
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
import { useAuthStore } from '../stores/auth'
import { computed, onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { ArrowLeft, Cellphone, Plus } from '@element-plus/icons-vue'
import dayjs from 'dayjs'
import MoldProgress from '../components/MoldProgress.vue'
import ProcessList from '../components/ProcessList.vue'
import BlueprintList from '../components/BlueprintList.vue'
import { blueprintApi, materialApi, moldApi, processApi, trialApi } from '../api'
import {
  MACHINE_OPTIONS,
  MODULE_TYPES,
  formatCurrency,
  formatDate,
  formatTime,
  getDeliveryRisk,
  getIssueStatusMeta,
  getMoldStatusMeta,
  getPriorityMeta,
  getTrialResultMeta,
  normalizeModuleType,
  normalizeMoldStatus,
  normalizeProcessStatus
} from '../utils/format'

const authStore = useAuthStore()

const route = useRoute()
const router = useRouter()

const loading = ref(false)
const mainTab = ref('processes')
const activeModuleTab = ref('ALL')

const mold = ref(null)
const processes = ref([])
const blueprints = ref([])
const trials = ref([])
const allMaterials = ref([])
const moldCostSummary = ref({ totalCost: 0, transactions: [] })

const deliveryRisk = computed(() => getDeliveryRisk(mold.value))
const completedProcessCount = computed(
  () => processes.value.filter(p => normalizeProcessStatus(p.status) === 'COMPLETED').length
)
const openTrialCount = computed(
  () => trials.value.filter(t => t.issueStatus !== 'CLOSED').length
)
const totalPlannedHours = computed(() =>
  Math.round(processes.value.reduce((s, p) => s + (Number(p.plannedHours) || 0), 0) * 10) / 10
)
const totalActualHours = computed(() =>
  Math.round(processes.value.reduce((s, p) => s + (Number(p.actualHours) || 0), 0) * 10) / 10
)

const getProcessesByModule = (moduleType) =>
  processes.value.filter(p => normalizeModuleType(p.moduleType) === moduleType)

const getCompletedCountByModule = (moduleType) =>
  getProcessesByModule(moduleType).filter(p => normalizeProcessStatus(p.status) === 'COMPLETED').length

const fetchData = async () => {
  const id = route.params.id
  loading.value = true
  try {
    const [moldRes, processesRes, blueprintsRes, trialsRes, costRes, matRes] = await Promise.all([
      moldApi.getById(id),
      processApi.getByMoldId(id),
      blueprintApi.getByMoldId(id),
      trialApi.getByMoldId(id),
      materialApi.getMoldCost(id),
      materialApi.getList()
    ])
    mold.value = moldRes ? { ...moldRes, status: normalizeMoldStatus(moldRes.status) } : null
    processes.value = (processesRes || []).map(p => ({
      ...p,
      moduleType: normalizeModuleType(p.moduleType),
      status: normalizeProcessStatus(p.status)
    }))
    blueprints.value = blueprintsRes || []
    trials.value = trialsRes || []
    moldCostSummary.value = costRes || { totalCost: 0, transactions: [] }
    allMaterials.value = matRes || []
  } catch (error) {
    ElMessage.error(error.message || '获取模具详情失败')
  } finally {
    loading.value = false
  }
}

onMounted(fetchData)

const goBack = () => router.push('/')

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

// Process CRUD
const processDialogVisible = ref(false)
const editingProcessId = ref(null)
const savingProcess = ref(false)
const scheduleError = ref('')
const processFormRef = ref(null)
const processForm = ref({
  name: '',
  moduleType: 'FRAME',
  machineCode: 'CNC-01',
  operator: '',
  plannedHours: 8,
  plannedStart: dayjs().format('YYYY-MM-DDTHH:mm:ss'),
  plannedEnd: dayjs().add(2, 'day').format('YYYY-MM-DDTHH:mm:ss'),
  status: 'PENDING'
})
const processRules = {
  name: [{ required: true, message: '请输入工序名称', trigger: 'blur' }],
  moduleType: [{ required: true, message: '请选择所属模块', trigger: 'change' }]
}

const openAddProcess = () => {
  editingProcessId.value = null
  processForm.value = {
    name: '',
    moduleType: activeModuleTab.value !== 'ALL' ? activeModuleTab.value : 'FRAME',
    machineCode: 'CNC-01',
    operator: '',
    plannedHours: 8,
    plannedStart: dayjs().format('YYYY-MM-DDTHH:mm:ss'),
    plannedEnd: dayjs().add(2, 'day').format('YYYY-MM-DDTHH:mm:ss'),
    status: 'PENDING'
  }
  scheduleError.value = ''
  processDialogVisible.value = true
}

const openEditProcess = (row) => {
  editingProcessId.value = row.id
  processForm.value = {
    name: row.name,
    moduleType: normalizeModuleType(row.moduleType),
    machineCode: row.machineCode || '',
    operator: row.operator || '',
    plannedHours: row.plannedHours ?? 8,
    plannedStart: row.plannedStart ? dayjs(row.plannedStart).format('YYYY-MM-DDTHH:mm:ss') : null,
    plannedEnd: row.plannedEnd ? dayjs(row.plannedEnd).format('YYYY-MM-DDTHH:mm:ss') : null,
    status: normalizeProcessStatus(row.status)
  }
  scheduleError.value = ''
  processDialogVisible.value = true
}

const submitProcess = async () => {
  if (!processFormRef.value) return
  try {
    await processFormRef.value.validate()
  } catch {
    return
  }

  scheduleError.value = ''
  savingProcess.value = true
  try {
    const payload = {
      moldId: Number(route.params.id),
      name: processForm.value.name,
      moduleType: processForm.value.moduleType,
      machineCode: processForm.value.machineCode?.trim().toUpperCase() || '',
      operator: processForm.value.operator,
      plannedHours: processForm.value.plannedHours,
      plannedStart: processForm.value.plannedStart || null,
      plannedEnd: processForm.value.plannedEnd || null,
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
    scheduleError.value = error.message || '保存工序失败'
  } finally {
    savingProcess.value = false
  }
}

// Trial CRUD
const trialDialogVisible = ref(false)
const editingTrialId = ref(null)
const savingTrial = ref(false)
const trialFormRef = ref(null)
const trialForm = ref({
  trialRound: 'T0',
  result: 'FAIL',
  machineCode: 'INJ-01',
  owner: '',
  defectSummary: '',
  rootCause: '',
  correctiveAction: '',
  photoUrl: ''
})
const trialRules = {
  trialRound: [{ required: true, message: '请选择试模轮次', trigger: 'change' }],
  result: [{ required: true, message: '请选择试模结论', trigger: 'change' }]
}

const openAddTrial = () => {
  editingTrialId.value = null
  trialForm.value = {
    trialRound: `T${trials.value.length}`,
    result: 'FAIL',
    machineCode: 'INJ-01',
    owner: mold.value?.manager || '',
    defectSummary: '',
    rootCause: '',
    correctiveAction: '',
    photoUrl: ''
  }
  trialDialogVisible.value = true
}

const openEditTrial = (tr) => {
  editingTrialId.value = tr.id
  trialForm.value = {
    trialRound: tr.trialRound,
    result: tr.result,
    machineCode: tr.machineCode || 'INJ-01',
    owner: tr.owner || '',
    defectSummary: tr.defectSummary || '',
    rootCause: tr.rootCause || '',
    correctiveAction: tr.correctiveAction || '',
    photoUrl: tr.photoUrl || ''
  }
  trialDialogVisible.value = true
}

const handleTrialPhotoUpload = (e) => {
  const file = e.target.files?.[0]
  if (!file) return
  if (file.size > 2 * 1024 * 1024) {
    ElMessage.warning('图片大小请控制在 2MB 以内')
    return
  }
  const reader = new FileReader()
  reader.onload = () => {
    trialForm.value.photoUrl = reader.result
  }
  reader.readAsDataURL(file)
}

const submitTrial = async () => {
  if (!trialFormRef.value) return
  try {
    await trialFormRef.value.validate()
  } catch {
    return
  }

  savingTrial.value = true
  try {
    const payload = {
      moldId: Number(route.params.id),
      ...trialForm.value
    }
    if (editingTrialId.value) {
      await trialApi.update(editingTrialId.value, payload)
      ElMessage.success('试模记录已更新')
    } else {
      await trialApi.create(payload)
      ElMessage.success('试模记录已登记')
    }
    trialDialogVisible.value = false
    await fetchData()
  } catch (error) {
    ElMessage.error(error.message || '保存试模记录失败')
  } finally {
    savingTrial.value = false
  }
}

const changeTrialStatus = async (tr, nextStatus) => {
  try {
    await trialApi.updateStatus(tr.id, nextStatus)
    ElMessage.success('整改状态已推进')
    await fetchData()
  } catch (error) {
    ElMessage.error(error.message || '操作失败')
  }
}

const deleteTrial = async (tr) => {
  try {
    await ElMessageBox.confirm(`确定删除 ${tr.trialRound} 试模记录吗？`, '删除确认', {
      type: 'warning',
      confirmButtonText: '确认删除',
      cancelButtonText: '取消'
    })
    await trialApi.delete(tr.id)
    ElMessage.success('已删除')
    await fetchData()
  } catch (error) {
    if (error !== 'cancel') ElMessage.error(error.message || '删除失败')
  }
}

// Quick Outbound for this mold
const outboundDialogVisible = ref(false)
const savingOutbound = ref(false)
const outboundForm = ref({ materialId: null, quantity: 1, remark: '' })

const openQuickOutbound = () => {
  outboundForm.value = {
    materialId: allMaterials.value[0]?.id || null,
    quantity: 1,
    remark: `${mold.value?.moldCode || ''} 车间领料`
  }
  outboundDialogVisible.value = true
}

const submitQuickOutbound = async () => {
  if (!outboundForm.value.materialId) {
    ElMessage.warning('请选择物料')
    return
  }
  savingOutbound.value = true
  try {
    await materialApi.outStock(outboundForm.value.materialId, {
      quantity: outboundForm.value.quantity,
      remark: outboundForm.value.remark,
      moldId: Number(route.params.id)
    })
    ElMessage.success('领料成功，已计入本模物料成本')
    outboundDialogVisible.value = false
    await fetchData()
  } catch (error) {
    ElMessage.error(error.message || '领料失败')
  } finally {
    savingOutbound.value = false
  }
}

// Blueprint CRUD
const blueprintDialogVisible = ref(false)
const editingBlueprintId = ref(null)
const savingBlueprint = ref(false)
const blueprintFormRef = ref(null)
const blueprintForm = ref({ name: '', version: 'V1.0', url: '' })
const blueprintRules = {
  name: [{ required: true, message: '请输入图纸名称', trigger: 'blur' }],
  version: [{ required: true, message: '请输入版本号', trigger: 'blur' }]
}

const openAddBlueprint = () => {
  editingBlueprintId.value = null
  blueprintForm.value = { name: '', version: 'V1.0', url: '' }
  blueprintDialogVisible.value = true
}

const openEditBlueprint = (bp) => {
  editingBlueprintId.value = bp.id
  blueprintForm.value = { name: bp.name, version: bp.version, url: bp.url || '' }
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
    const payload = { moldId: Number(route.params.id), ...blueprintForm.value }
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
  gap: 8px;
}

.code-row {
  display: flex;
  align-items: center;
  gap: 8px;
  flex-wrap: wrap;
}

.mold-code {
  font-size: 22px;
  font-weight: 700;
  color: var(--ml-text-primary);
}

.profile-row {
  display: flex;
  flex-wrap: wrap;
  gap: 16px;
  font-size: 13px;
  color: var(--ml-text-primary);
}

.meta-row {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 16px;
  font-size: 12px;
  color: var(--ml-text-muted);
}

.cost-highlight {
  color: var(--ml-accent);
  font-size: 14px;
}

.header-actions {
  display: flex;
  align-items: center;
  gap: 10px;
  flex-wrap: wrap;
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
  flex-wrap: wrap;
  gap: 8px;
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

.section-sub {
  font-size: 13px;
  color: var(--ml-text-muted);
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

.trial-list {
  display: flex;
  flex-direction: column;
  gap: 14px;
}

.trial-card {
  border: 1px solid var(--ml-border);
  border-radius: 10px;
  padding: 16px;
  background: #ffffff;
}

.trial-card-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  flex-wrap: wrap;
  gap: 10px;
  padding-bottom: 12px;
  border-bottom: 1px solid var(--ml-border);
}

.trial-badges {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 8px;
}

.trial-meta-text {
  font-size: 12px;
  color: var(--ml-text-muted);
}

.trial-actions {
  display: flex;
  align-items: center;
  gap: 6px;
  flex-wrap: wrap;
}

.trial-grid {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 14px;
  margin-top: 12px;
}

@media (max-width: 768px) {
  .trial-grid {
    grid-template-columns: 1fr;
  }
}

.trial-field-label {
  font-size: 12px;
  font-weight: 600;
  color: var(--ml-text-muted);
  margin-bottom: 4px;
}

.trial-field-val {
  font-size: 13px;
  color: var(--ml-text-primary);
  line-height: 1.5;
}

.trial-photo {
  margin-top: 12px;
}

.cost-banner {
  display: flex;
  align-items: center;
  justify-content: space-between;
  flex-wrap: wrap;
  gap: 16px;
  padding: 14px 18px;
  background: var(--ml-bg-muted);
  border-radius: 10px;
  margin-bottom: 16px;
}

.cost-stat {
  display: flex;
  align-items: baseline;
  gap: 10px;
}

.cost-label {
  font-size: 13px;
  color: var(--ml-text-secondary);
}

.cost-value {
  font-size: 22px;
  font-weight: 700;
  color: var(--ml-accent);
}

.cost-value-sub {
  font-size: 14px;
  font-weight: 600;
  color: var(--ml-text-primary);
}
</style>