<template>
  <div class="scan-page">
    <!-- 扫码枪 / 快捷选择条 -->
    <div class="ml-card scan-header">
      <div class="scan-title-row">
        <div>
          <h1 class="scan-title">车间移动报工终端</h1>
          <p class="scan-sub">支持扫码枪扫描工单条码或直接点选模具，大按钮极速报工</p>
        </div>
        <el-button v-if="activeMold" plain size="small" @click="router.push(`/mold/${activeMold.id}`)">
          PC 完整档案 →
        </el-button>
      </div>

      <div class="scan-input-row">
        <el-input
          ref="scanInputRef"
          v-model="scanCode"
          size="large"
          clearable
          placeholder="扫描或输入模具编号（如 MD-2026-001）后按回车"
          :prefix-icon="Search"
          @keyup.enter="handleScanLookup" />
        <el-button type="primary" size="large" @click="handleScanLookup">载入工单</el-button>
      </div>

      <div class="mold-chips">
        <span class="chips-label">在制工单：</span>
        <el-button
          v-for="m in molds"
          :key="m.id"
          size="small"
          :type="activeMold?.id === m.id ? 'primary' : 'default'"
          @click="selectMold(m)">
          {{ m.moldCode }}
        </el-button>
      </div>
    </div>

    <!-- 当前模具工单状态 -->
    <div v-if="activeMold" class="ml-card mold-banner" v-loading="loading">
      <div class="banner-top">
        <div>
          <div class="banner-code">
            {{ activeMold.moldCode }}
            <el-tag :type="getDeliveryRisk(activeMold).type" size="small" effect="dark">
              {{ getDeliveryRisk(activeMold).label }}
            </el-tag>
          </div>
          <div class="banner-sub">
            {{ activeMold.customerName || '未填客户' }} · {{ activeMold.productName || '未填产品' }}
          </div>
        </div>
        <div class="banner-actions">
          <el-button type="danger" plain size="small" @click="openTrialQuick">
            登记试模异常
          </el-button>
        </div>
      </div>
      <MoldProgress :percentage="activeMold.progress" style="margin-top: 12px" />
    </div>

    <!-- 触控工序卡片列表 -->
    <div v-if="activeMold" class="process-cards" v-loading="loading">
      <el-empty v-if="processes.length === 0" description="该模具暂无工序，请先在详情页派工" />

      <div v-for="p in processes" :key="p.id" class="ml-card proc-card">
        <div class="proc-head">
          <div>
            <div class="proc-name">{{ p.name }}</div>
            <div class="proc-meta">
              <el-tag size="small" type="info" effect="plain">{{ getModuleLabel(p.moduleType) }}</el-tag>
              <span v-if="p.machineCode">机台：<strong>{{ p.machineCode }}</strong></span>
              <span>担当：{{ p.operator || '未指派' }}</span>
              <span>工时：{{ p.actualHours ?? 0 }}h / {{ p.plannedHours ?? '-' }}h</span>
            </div>
          </div>
          <ProcessStatusTag :status="p.status" />
        </div>

        <div v-if="p.exceptionNote" class="proc-exception">
          ⚠ 异常/暂停原因：{{ p.exceptionNote }}
        </div>

        <div class="proc-buttons">
          <el-button
            v-if="normalizeProcessStatus(p.status) === 'PENDING'"
            type="primary"
            size="large"
            class="touch-btn"
            :loading="busyId === p.id"
            @click="doStart(p)">
            ▶ 开工报工
          </el-button>

          <template v-if="normalizeProcessStatus(p.status) === 'PROCESSING'">
            <el-button
              type="warning"
              size="large"
              class="touch-btn"
              :loading="busyId === p.id"
              @click="openPauseDialog(p)">
              ⏸ 暂停 / 报异常
            </el-button>
            <el-button
              type="success"
              size="large"
              class="touch-btn"
              :loading="busyId === p.id"
              @click="doComplete(p)">
              ✓ 完工报工
            </el-button>
          </template>

          <template v-if="normalizeProcessStatus(p.status) === 'PAUSED'">
            <el-button
              type="primary"
              size="large"
              class="touch-btn"
              :loading="busyId === p.id"
              @click="doResume(p)">
              ▶ 恢复开工
            </el-button>
            <el-button
              type="success"
              size="large"
              class="touch-btn"
              :loading="busyId === p.id"
              @click="doComplete(p)">
              ✓ 直接完工
            </el-button>
          </template>

          <div v-if="normalizeProcessStatus(p.status) === 'COMPLETED'" class="done-hint">
            已于 {{ formatTime(p.endTime) }} 完工
          </div>
        </div>
      </div>
    </div>

    <!-- 暂停/异常弹窗 -->
    <el-dialog v-model="pauseVisible" :title="`暂停与异常上报 · ${pauseTarget?.name || ''}`" width="440px">
      <div class="reason-chips">
        <el-button
          v-for="r in EXCEPTION_REASONS"
          :key="r"
          size="small"
          :type="pauseReason === r ? 'danger' : 'default'"
          @click="pauseReason = r">
          {{ r }}
        </el-button>
      </div>
      <el-input
        v-model="pauseReason"
        type="textarea"
        :rows="3"
        placeholder="可补充详细异常说明..."
        style="margin-top: 12px" />
      <template #footer>
        <el-button @click="pauseVisible = false">取消</el-button>
        <el-button type="danger" :loading="busyId === pauseTarget?.id" @click="confirmPause">
          确认暂停
        </el-button>
      </template>
    </el-dialog>

    <!-- 快捷登记试模异常弹窗 -->
    <el-dialog v-model="trialVisible" :title="`快捷试模异常 · ${activeMold?.moldCode || ''}`" width="460px">
      <el-form :model="trialForm" label-width="80px">
        <el-form-item label="轮次">
          <el-radio-group v-model="trialForm.trialRound">
            <el-radio-button label="T0" />
            <el-radio-button label="T1" />
            <el-radio-button label="T2" />
          </el-radio-group>
        </el-form-item>
        <el-form-item label="结论">
          <el-radio-group v-model="trialForm.result">
            <el-radio-button label="FAIL">不合格</el-radio-button>
            <el-radio-button label="CONDITIONAL">条件放行</el-radio-button>
            <el-radio-button label="PASS">合格</el-radio-button>
          </el-radio-group>
        </el-form-item>
        <el-form-item label="缺陷描述">
          <el-input v-model="trialForm.defectSummary" type="textarea" :rows="2" placeholder="描述试模缺陷..." />
        </el-form-item>
        <el-form-item label="拍照上传">
          <input type="file" accept="image/*" capture="environment" @change="handlePhoto" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="trialVisible = false">取消</el-button>
        <el-button type="primary" :loading="savingTrial" @click="submitQuickTrial">提交试模单</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { Search } from '@element-plus/icons-vue'
import MoldProgress from '../components/MoldProgress.vue'
import ProcessStatusTag from '../components/ProcessStatusTag.vue'
import { moldApi, processApi, trialApi } from '../api'
import {
  EXCEPTION_REASONS,
  formatTime,
  getDeliveryRisk,
  getModuleLabel,
  normalizeProcessStatus
} from '../utils/format'

const route = useRoute()
const router = useRouter()

const loading = ref(false)
const busyId = ref(null)
const scanCode = ref('')
const scanInputRef = ref(null)

const molds = ref([])
const activeMold = ref(null)
const processes = ref([])

const pauseVisible = ref(false)
const pauseTarget = ref(null)
const pauseReason = ref('缺料等待')

const trialVisible = ref(false)
const savingTrial = ref(false)
const trialForm = ref({
  trialRound: 'T0',
  result: 'FAIL',
  defectSummary: '',
  photoUrl: ''
})

const loadMoldProcesses = async (moldObj) => {
  if (!moldObj) return
  loading.value = true
  try {
    const [freshMold, procList] = await Promise.all([
      moldApi.getById(moldObj.id),
      processApi.getByMoldId(moldObj.id)
    ])
    activeMold.value = freshMold
    scanCode.value = freshMold.moldCode
    processes.value = procList || []
  } catch (error) {
    ElMessage.error(error.message || '加载工序失败')
  } finally {
    loading.value = false
  }
}

const init = async () => {
  try {
    molds.value = (await moldApi.getList()) || []
    const paramId = route.params.moldId ? Number(route.params.moldId) : null
    const target =
      (paramId && molds.value.find(m => m.id === paramId)) ||
      molds.value.find(m => m.status === 'PROCESSING') ||
      molds.value[0]
    if (target) {
      await loadMoldProcesses(target)
    }
  } catch (error) {
    ElMessage.error(error.message || '加载工单列表失败')
  }
}

onMounted(init)

const selectMold = (m) => {
  router.replace(`/scan/${m.id}`)
  loadMoldProcesses(m)
}

const handleScanLookup = () => {
  const kw = scanCode.value.trim().toLowerCase()
  if (!kw) return
  const found = molds.value.find(m => (m.moldCode || '').toLowerCase() === kw || (m.moldCode || '').toLowerCase().includes(kw))
  if (!found) {
    ElMessage.warning(`未找到模具编号「${scanCode.value}」`)
    return
  }
  selectMold(found)
}

const doStart = async (p) => {
  busyId.value = p.id
  try {
    await processApi.start(p.id)
    ElMessage.success(`「${p.name}」开工成功`)
    await loadMoldProcesses(activeMold.value)
  } catch (error) {
    ElMessage.error(error.message || '操作失败')
  } finally {
    busyId.value = null
  }
}

const openPauseDialog = (p) => {
  pauseTarget.value = p
  pauseReason.value = '缺料等待'
  pauseVisible.value = true
}

const confirmPause = async () => {
  if (!pauseTarget.value) return
  busyId.value = pauseTarget.value.id
  try {
    await processApi.pause(pauseTarget.value.id, pauseReason.value)
    ElMessage.warning('已暂停并上报异常')
    pauseVisible.value = false
    await loadMoldProcesses(activeMold.value)
  } catch (error) {
    ElMessage.error(error.message || '暂停失败')
  } finally {
    busyId.value = null
  }
}

const doResume = async (p) => {
  busyId.value = p.id
  try {
    await processApi.resume(p.id)
    ElMessage.success(`「${p.name}」已恢复开工`)
    await loadMoldProcesses(activeMold.value)
  } catch (error) {
    ElMessage.error(error.message || '恢复失败')
  } finally {
    busyId.value = null
  }
}

const doComplete = async (p) => {
  busyId.value = p.id
  try {
    await processApi.complete(p.id)
    ElMessage.success(`「${p.name}」已完工`)
    await loadMoldProcesses(activeMold.value)
  } catch (error) {
    ElMessage.error(error.message || '完工失败')
  } finally {
    busyId.value = null
  }
}

const openTrialQuick = () => {
  trialForm.value = { trialRound: 'T0', result: 'FAIL', defectSummary: '', photoUrl: '' }
  trialVisible.value = true
}

const handlePhoto = (e) => {
  const file = e.target.files?.[0]
  if (!file) return
  const reader = new FileReader()
  reader.onload = () => {
    trialForm.value.photoUrl = reader.result
  }
  reader.readAsDataURL(file)
}

const submitQuickTrial = async () => {
  if (!activeMold.value) return
  savingTrial.value = true
  try {
    await trialApi.create({
      moldId: activeMold.value.id,
      ...trialForm.value
    })
    ElMessage.success('试模记录已提交，详情页可查看闭环')
    trialVisible.value = false
  } catch (error) {
    ElMessage.error(error.message || '提交失败')
  } finally {
    savingTrial.value = false
  }
}
</script>

<style scoped>
.scan-page {
  max-width: 760px;
  margin: 0 auto;
  display: flex;
  flex-direction: column;
  gap: 16px;
}

.scan-header,
.mold-banner,
.proc-card {
  padding: 18px 20px;
}

.scan-title-row {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 12px;
}

.scan-title {
  font-size: 20px;
  font-weight: 700;
  color: var(--ml-text-primary);
}

.scan-sub {
  font-size: 12px;
  color: var(--ml-text-muted);
  margin-top: 2px;
}

.scan-input-row {
  display: flex;
  gap: 10px;
  margin-top: 14px;
}

.mold-chips {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 8px;
  margin-top: 12px;
}

.chips-label {
  font-size: 12px;
  color: var(--ml-text-muted);
}

.banner-top {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 12px;
}

.banner-code {
  display: flex;
  align-items: center;
  gap: 8px;
  font-size: 18px;
  font-weight: 700;
  color: var(--ml-text-primary);
}

.banner-sub {
  font-size: 13px;
  color: var(--ml-text-secondary);
  margin-top: 4px;
}

.process-cards {
  display: flex;
  flex-direction: column;
  gap: 12px;
}

.proc-head {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 12px;
}

.proc-name {
  font-size: 16px;
  font-weight: 700;
  color: var(--ml-text-primary);
}

.proc-meta {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 10px;
  margin-top: 6px;
  font-size: 12px;
  color: var(--ml-text-secondary);
}

.proc-exception {
  margin-top: 10px;
  padding: 8px 10px;
  border-radius: 6px;
  background: #fef2f2;
  color: var(--ml-danger);
  font-size: 13px;
}

.proc-buttons {
  display: flex;
  gap: 10px;
  margin-top: 14px;
  flex-wrap: wrap;
}

.touch-btn {
  flex: 1;
  min-width: 135px;
  height: 44px;
  font-size: 15px;
  font-weight: 600;
}

.done-hint {
  font-size: 13px;
  color: var(--ml-success);
  font-weight: 500;
}

.reason-chips {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
}
</style>
