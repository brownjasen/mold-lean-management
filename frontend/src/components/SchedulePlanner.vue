<template>
  <el-button type="primary" :icon="Calendar" @click="open">智能排产</el-button>
  <el-dialog v-model="visible" title="智能排产预览" width="min(980px, 96vw)" top="6vh"
    append-to-body destroy-on-close :close-on-click-modal="false" :show-close="!saving"
    :close-on-press-escape="!saving">
    <div class="controls">
      <label>排产范围
        <el-select v-model="moldId" filterable style="width: 180px" :disabled="saving">
          <el-option label="全部待开工模具" :value="0" />
          <el-option v-for="mold in candidates" :key="mold.id" :label="mold.moldCode" :value="mold.id" />
        </el-select>
      </label>
      <label>最早开工{{ isMockMode ? '' : '（北京时间）' }}
        <el-date-picker v-model="startAt" type="datetime" format="YYYY-MM-DD HH:mm"
          value-format="YYYY-MM-DDTHH:mm:ss" :clearable="false" :disabled="saving" />
      </label>
      <el-button :icon="Refresh" :loading="loading" :disabled="saving" @click="reload">刷新预览</el-button>
    </div>
    <p class="rule">按交期先后、优先级安排待开工工序，包含已有排期。同一模具按建档顺序串行，按连续工时计算，缺少工时按 8 小时估算。</p>
    <el-alert v-if="error" :title="error" type="error" show-icon :closable="false" />
    <div v-loading="loading" class="results">
      <div class="summary">
        <strong>拟排 {{ plan.rows.length }} 道工序</strong>
        <span v-if="lateCount" class="late">{{ lateCount }} 套模具预计超期</span>
        <span v-if="plan.skipped.length">{{ plan.skipped.length }} 套模具需处理</span>
      </div>
      <el-table v-if="plan.rows.length" :data="plan.rows" row-key="task.id" max-height="40vh" stripe>
        <el-table-column label="模具 / 工序" min-width="165">
          <template #default="{ row }">
            <strong>{{ row.mold.moldCode }}</strong>
            <div class="detail">{{ row.task.name }}</div>
          </template>
        </el-table-column>
        <el-table-column label="机台 / 工时" min-width="115">
          <template #default="{ row }">
            {{ row.change.machineCode }}
            <div class="detail">{{ row.task.plannedHours == null ? '估算 8' : row.task.plannedHours }} h</div>
          </template>
        </el-table-column>
        <el-table-column label="原排期" min-width="150">
          <template #default="{ row }">
            {{ formatTime(row.task.plannedStart, '未排期') }}
            <div v-if="row.task.plannedStart" class="detail">至 {{ formatTime(plannedFinish(row.task)) }}</div>
          </template>
        </el-table-column>
        <el-table-column label="建议排期" min-width="163">
          <template #default="{ row }">
            <strong class="proposed">{{ formatTime(row.change.start) }}</strong>
            <div class="detail">至 {{ formatTime(row.change.end) }}</div>
          </template>
        </el-table-column>
        <el-table-column label="交期" width="156">
          <template #default="{ row }">
            <span :class="{ late: row.late }">{{ formatTime(row.mold.dueDate, '未设交期') }}</span>
            <div v-if="row.late" class="late">预计超期</div>
          </template>
        </el-table-column>
      </el-table>
      <el-empty v-else-if="!loading && !error" :image-size="64" description="暂无可自动排产的工序" />
      <div class="skipped" v-if="plan.skipped.length">
        <div v-for="{ mold, reason } in plan.skipped" :key="mold.id">
          <router-link :to="'/mold/' + mold.id">{{ mold.moldCode }}</router-link>
          {{ reason }}
        </div>
      </div>
    </div>
    <template #footer>
      <el-button :disabled="saving" @click="visible = false">取消</el-button>
      <el-button type="primary" :loading="saving" :disabled="loading || !!error || !plan.rows.length"
        @click="apply">确认应用排程</el-button>
    </template>
  </el-dialog>
</template>

<script setup>
import { computed, ref } from 'vue'
import { Calendar, Refresh } from '@element-plus/icons-vue'
import { ElMessage } from 'element-plus'
import { isMockMode, moldApi, processApi } from '../api'
import { formatTime, normalizeProcessStatus } from '../utils/format'
import { planSchedule, plannedFinish, workshopNow } from '../utils/schedule'

const emit = defineEmits(['applied'])
const visible = ref(false)
const loading = ref(false)
const saving = ref(false)
const error = ref('')
const tasks = ref([])
const molds = ref([])
const moldId = ref(0)
const startAt = ref('')
const now = () => workshopNow(isMockMode)
const candidates = computed(() => {
  const ids = new Set(tasks.value.filter(t => normalizeProcessStatus(t.status) === 'PENDING').map(t => t.moldId))
  return molds.value.filter(m => ids.has(m.id))
})
const plan = computed(() => planSchedule(tasks.value, molds.value, startAt.value, moldId.value || null, now().valueOf()))
const lateCount = computed(() => new Set(plan.value.rows.filter(row => row.late).map(row => row.mold.id)).size)

function open() {
  moldId.value = 0
  tasks.value = []
  startAt.value = ''
  visible.value = true
  reload()
}

async function reload() {
  if (loading.value) return
  if (!startAt.value || now().isAfter(startAt.value)) {
    startAt.value = now().add(1, 'hour').startOf('hour').format('YYYY-MM-DDTHH:mm:ss')
  }
  loading.value = true
  error.value = ''
  try {
    const [schedule, orders] = await Promise.all([processApi.getSchedule(), moldApi.getList()])
    tasks.value = schedule
    molds.value = orders
    if (moldId.value && !candidates.value.some(m => m.id === moldId.value)) {
      moldId.value = 0
      error.value = '所选模具已无待开工工序，请重新选择范围并刷新预览'
    }
  } catch (err) {
    error.value = err.message || '读取排程失败，请重试'
  } finally {
    loading.value = false
  }
}

async function apply() {
  if (saving.value || loading.value || error.value || !plan.value.rows.length) return
  if (!startAt.value || now().isAfter(startAt.value)) {
    error.value = '排产起点已过，请选择未来时间并刷新预览'
    return
  }
  saving.value = true
  try {
    const changes = plan.value.rows.map(row => row.change)
    await processApi.applySchedule(changes, startAt.value, moldId.value || null)
    visible.value = false
    ElMessage.success('已更新 ' + changes.length + ' 道工序的排程')
    emit('applied', changes.map(change => change.start).sort()[0])
  } catch (err) {
    error.value = err.message || '保存失败，请刷新预览'
  } finally {
    saving.value = false
  }
}
</script>

<style scoped>
.controls, .summary, label { display: flex; align-items: center; flex-wrap: wrap; gap: 10px; }
.controls, .summary { gap: 18px; }
.rule, .detail { color: var(--ml-text-muted); font-size: 13px; }
.rule { line-height: 1.7; margin: 14px 0; }
.results { min-height: 120px; }
.summary { padding: 12px 0; color: var(--ml-text-primary); }
.proposed, .skipped a { color: #1d4ed8; }
.late { color: #b91c1c; }
.skipped { background: #fffbeb; color: #92400e; border-radius: 8px; padding: 10px 14px; margin-top: 14px; line-height: 1.9; max-height: 140px; overflow: auto; }
.skipped a { margin-right: 10px; }
</style>
