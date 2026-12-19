<template>
  <div class="process-list">
    <el-table :data="processes" stripe border style="width: 100%" empty-text="暂无工序，请点击上方按钮添加">
      <el-table-column label="工序名称" prop="name" min-width="150">
        <template #default="{ row }">
          <span class="process-name">{{ row.name }}</span>
        </template>
      </el-table-column>

      <el-table-column label="所属模块" min-width="110" align="center">
        <template #default="{ row }">
          <el-tag size="small" type="info" effect="plain">
            {{ getModuleLabel(row.moduleType) }}
          </el-tag>
        </template>
      </el-table-column>

      <el-table-column label="负责人" min-width="110" align="center">
        <template #default="{ row }">
          <span>{{ row.operator || '未指派' }}</span>
        </template>
      </el-table-column>

      <el-table-column label="状态" min-width="100" align="center">
        <template #default="{ row }">
          <ProcessStatusTag :status="row.status" />
        </template>
      </el-table-column>

      <el-table-column label="开始时间" min-width="145">
        <template #default="{ row }">
          <span class="time-text">{{ formatTime(row.startTime) }}</span>
        </template>
      </el-table-column>

      <el-table-column label="完成时间" min-width="145">
        <template #default="{ row }">
          <span class="time-text">{{ formatTime(row.endTime) }}</span>
        </template>
      </el-table-column>

      <el-table-column label="耗时" min-width="100" align="center">
        <template #default="{ row }">
          <span class="duration-text">{{ formatDuration(row.startTime, row.endTime) }}</span>
        </template>
      </el-table-column>

      <el-table-column label="操作" min-width="200" fixed="right">
        <template #default="{ row }">
          <div class="row-actions">
            <el-button
              v-if="normalizeProcessStatus(row.status) === 'PENDING'"
              size="small"
              type="primary"
              plain
              :loading="busyId === row.id"
              @click="handleStart(row)">
              开始
            </el-button>
            <el-button
              v-if="normalizeProcessStatus(row.status) === 'PROCESSING'"
              size="small"
              type="success"
              plain
              :loading="busyId === row.id"
              @click="handleComplete(row)">
              完成
            </el-button>
            <el-button size="small" link type="primary" @click="emit('edit', row)">
              编辑
            </el-button>
            <el-button size="small" link type="danger" @click="handleDelete(row)">
              删除
            </el-button>
          </div>
        </template>
      </el-table-column>
    </el-table>
  </div>
</template>

<script setup>
import { ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import ProcessStatusTag from './ProcessStatusTag.vue'
import { processApi } from '../api'
import {
  formatDuration,
  formatTime,
  getModuleLabel,
  normalizeProcessStatus
} from '../utils/format'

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
    ElMessage.success(`工序「${row.name}」已开始`)
    emit('updated')
  } catch (error) {
    ElMessage.error(error.message || '开始工序失败')
  } finally {
    busyId.value = null
  }
}

const handleComplete = async (row) => {
  busyId.value = row.id
  try {
    await processApi.complete(row.id)
    ElMessage.success(`工序「${row.name}」已完成`)
    emit('updated')
  } catch (error) {
    ElMessage.error(error.message || '完成工序失败')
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

.time-text,
.duration-text {
  font-size: 13px;
  color: var(--ml-text-secondary);
  font-variant-numeric: tabular-nums;
}

.row-actions {
  display: flex;
  align-items: center;
  gap: 6px;
}
</style>
