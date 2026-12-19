<template>
  <div class="process-list">
    <el-table :data="processes" stripe border style="width: 100%" empty-text="暂无工序，请点击上方按钮添加">
      <el-table-column label="工序名称" min-width="165">
        <template #default="{ row }">
          <div class="process-name">{{ row.name }}</div>
          <div v-if="row.exceptionNote" class="exception-note">
            ⚠ {{ row.exceptionNote }}
          </div>
        </template>
      </el-table-column>

      <el-table-column label="所属模块" min-width="95" align="center">
        <template #default="{ row }">
          <el-tag size="small" type="info" effect="plain">
            {{ getModuleLabel(row.moduleType) }}
          </el-tag>
        </template>
      </el-table-column>

      <el-table-column label="机台 / 负责人" min-width="135">
        <template #default="{ row }">
          <div class="machine-cell">
            <el-tag v-if="row.machineCode" size="small" effect="light">{{ row.machineCode }}</el-tag>
            <span class="operator-name">{{ row.operator || '未指派' }}</span>
          </div>
        </template>
      </el-table-column>

      <el-table-column label="工时 (实/计)" min-width="120" align="center">
        <template #default="{ row }">
          <span
            class="hours-text"
            :class="{ overrun: row.plannedHours && (row.actualHours || 0) > row.plannedHours }">
            {{ row.actualHours ?? 0 }}h / {{ row.plannedHours ?? '-' }}h
          </span>
        </template>
      </el-table-column>

      <el-table-column label="状态" min-width="95" align="center">
        <template #default="{ row }">
          <ProcessStatusTag :status="row.status" />
        </template>
      </el-table-column>

      <el-table-column label="开始 / 结束" min-width="160">
        <template #default="{ row }">
          <div class="time-text">起：{{ formatTime(row.startTime) }}</div>
          <div class="time-text">止：{{ formatTime(row.endTime) }}</div>
        </template>
      </el-table-column>

      <el-table-column label="操作" min-width="245" fixed="right">
        <template #default="{ row }">
          <div class="row-actions">
            <el-button
              v-if="normalizeProcessStatus(row.status) === 'PENDING'"
              size="small"
              type="primary"
              plain
              :loading="busyId === row.id"
              @click="handleStart(row)">
              开工
            </el-button>
            <el-button
              v-if="normalizeProcessStatus(row.status) === 'PROCESSING'"
              size="small"
              type="warning"
              plain
              :loading="busyId === row.id"
              @click="handlePause(row)">
              暂停
            </el-button>
            <el-button
              v-if="normalizeProcessStatus(row.status) === 'PAUSED'"
              size="small"
              type="primary"
              plain
              :loading="busyId === row.id"
              @click="handleResume(row)">
              恢复
            </el-button>
            <el-button
              v-if="normalizeProcessStatus(row.status) === 'PROCESSING' || normalizeProcessStatus(row.status) === 'PAUSED'"
              size="small"
              type="success"
              plain
              :loading="busyId === row.id"
              @click="handleComplete(row)">
              完工
            </el-button>
            <el-button v-if="authStore.isAdmin" size="small" link type="primary" @click="emit('edit', row)">
              编辑
            </el-button>
            <el-button v-if="authStore.isAdmin" size="small" link type="danger" @click="handleDelete(row)">
              删除
            </el-button>
          </div>
        </template>
      </el-table-column>
    </el-table>
  </div>
</template>

<script setup>
import { useAuthStore } from '../stores/auth'
import { ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import ProcessStatusTag from './ProcessStatusTag.vue'
import { processApi } from '../api'
import {
  formatTime,
  getModuleLabel,
  normalizeProcessStatus
} from '../utils/format'

const authStore = useAuthStore()

defineProps({
  processes: {
    type: Array,
    default: () => []
  }
})

const emit = defineEmits(['updated', 'edit'])
const busyId = ref(null)

const handleStart = async (row) => {
  busyId.value = row.id
  try {
    await processApi.start(row.id)
    ElMessage.success(`工序「${row.name}」已开工`)
    emit('updated')
  } catch (error) {
    ElMessage.error(error.message || '开工失败')
  } finally {
    busyId.value = null
  }
}

const handlePause = async (row) => {
  try {
    const { value } = await ElMessageBox.prompt(
      '请输入暂停或异常原因（如：缺料等待、设备故障、刀具异常）',
      `暂停工序 · ${row.name}`,
      {
        confirmButtonText: '确认暂停',
        cancelButtonText: '取消',
        inputPlaceholder: '缺料等待 / 设备故障...'
      }
    )
    busyId.value = row.id
    await processApi.pause(row.id, value || '暂停待料/异常')
    ElMessage.warning(`工序「${row.name}」已暂停`)
    emit('updated')
  } catch (error) {
    if (error !== 'cancel') {
      ElMessage.error(error.message || '暂停失败')
    }
  } finally {
    busyId.value = null
  }
}

const handleResume = async (row) => {
  busyId.value = row.id
  try {
    await processApi.resume(row.id)
    ElMessage.success(`工序「${row.name}」已恢复加工`)
    emit('updated')
  } catch (error) {
    ElMessage.error(error.message || '恢复失败')
  } finally {
    busyId.value = null
  }
}

const handleComplete = async (row) => {
  busyId.value = row.id
  try {
    await processApi.complete(row.id)
    ElMessage.success(`工序「${row.name}」已完工`)
    emit('updated')
  } catch (error) {
    ElMessage.error(error.message || '完工失败')
  } finally {
    busyId.value = null
  }
}

const handleDelete = async (row) => {
  try {
    await ElMessageBox.confirm(`确定删除工序「${row.name}」吗？`, '删除确认', {
      type: 'warning',
      confirmButtonText: '确认删除',
      cancelButtonText: '取消'
    })
    await processApi.delete(row.id)
    ElMessage.success('工序已删除')
    emit('updated')
  } catch (error) {
    if (error !== 'cancel') {
      ElMessage.error(error.message || '删除失败')
    }
  }
}
</script>

<style scoped>
.process-name {
  font-weight: 600;
  color: var(--ml-text-primary);
}

.exception-note {
  margin-top: 4px;
  font-size: 12px;
  color: var(--ml-danger);
  background: #fef2f2;
  padding: 2px 6px;
  border-radius: 4px;
  display: inline-block;
}

.machine-cell {
  display: flex;
  align-items: center;
  gap: 6px;
  flex-wrap: wrap;
}

.operator-name {
  font-size: 13px;
  color: var(--ml-text-secondary);
}

.hours-text {
  font-size: 13px;
  font-variant-numeric: tabular-nums;
  color: var(--ml-text-secondary);
}

.hours-text.overrun {
  color: var(--ml-danger);
  font-weight: 600;
}

.time-text {
  font-size: 12px;
  color: var(--ml-text-muted);
  font-variant-numeric: tabular-nums;
}

.row-actions {
  display: flex;
  align-items: center;
  gap: 6px;
  flex-wrap: wrap;
}
</style>
