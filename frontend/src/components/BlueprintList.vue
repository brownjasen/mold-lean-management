<template>
  <div class="blueprint-list">
    <el-empty v-if="blueprints.length === 0" description="暂无图纸记录，可点击右上方新增图纸" />

    <div v-else class="blueprint-grid">
      <div
        v-for="bp in blueprints"
        :key="bp.id"
        class="bp-card"
        @click="openPreview(bp)">
        <div class="bp-card-top">
          <div class="bp-icon">
            <el-icon :size="26"><Document /></el-icon>
          </div>
          <el-tag size="small" type="primary" effect="light">{{ bp.version }}</el-tag>
        </div>

        <div class="bp-body">
          <div class="bp-name" :title="bp.name">{{ bp.name }}</div>
          <div class="bp-meta">更新于 {{ formatTime(bp.updatedAt || bp.createdAt) }}</div>
        </div>

        <div class="bp-footer" @click.stop>
          <el-button size="small" link type="primary" @click="openPreview(bp)">预览</el-button>
          <el-button v-if="authStore.isAdmin" size="small" link type="primary" @click="emit('edit', bp)">编辑</el-button>
          <el-button v-if="authStore.isAdmin" size="small" link type="danger" @click="handleDelete(bp)">删除</el-button>
        </div>
      </div>
    </div>

    <!-- 图纸预览弹窗 -->
    <el-dialog v-model="previewVisible" :title="`图纸详情 · ${activeBlueprint?.name || ''}`" width="540px">
      <el-descriptions :column="1" border v-if="activeBlueprint">
        <el-descriptions-item label="图纸名称">{{ activeBlueprint.name }}</el-descriptions-item>
        <el-descriptions-item label="版本号">
          <el-tag size="small">{{ activeBlueprint.version }}</el-tag>
        </el-descriptions-item>
        <el-descriptions-item label="创建时间">{{ formatTime(activeBlueprint.createdAt) }}</el-descriptions-item>
        <el-descriptions-item label="文件地址">
          <span class="bp-url">{{ activeBlueprint.url || '暂未关联文件链接' }}</span>
        </el-descriptions-item>
      </el-descriptions>

      <div class="preview-hint" v-if="activeBlueprint?.url">
        支持 PDF、CAD 共享链接或对象存储 URL。点击下方按钮可尝试在新标签页打开或下载。
      </div>

      <template #footer>
        <el-button @click="previewVisible = false">关闭</el-button>
        <el-button
          v-if="activeBlueprint?.url"
          type="primary"
          @click="openExternalUrl(activeBlueprint.url)">
          打开图纸文件
        </el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { useAuthStore } from '../stores/auth'
import { ref } from 'vue'
import { Document } from '@element-plus/icons-vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { blueprintApi } from '../api'
import { formatTime } from '../utils/format'

const authStore = useAuthStore()

defineProps({
  blueprints: {
    type: Array,
    default: () => []
  }
})

const emit = defineEmits(['updated', 'edit'])

const previewVisible = ref(false)
const activeBlueprint = ref(null)

const openPreview = (bp) => {
  activeBlueprint.value = bp
  previewVisible.value = true
}

const openExternalUrl = (url) => {
  if (!/^https?:\/\//i.test(url) && !url.startsWith('/')) {
    ElMessage.warning('图纸链接格式无效')
    return
  }
  window.open(url, '_blank', 'noopener,noreferrer')
}

const handleDelete = async (bp) => {
  try {
    await ElMessageBox.confirm(`确定删除图纸「${bp.name} (${bp.version})」吗？`, '删除确认', {
      type: 'warning',
      confirmButtonText: '确认删除',
      cancelButtonText: '取消'
    })
    await blueprintApi.delete(bp.id)
    ElMessage.success('图纸已删除')
    emit('updated')
  } catch (error) {
    if (error !== 'cancel') {
      ElMessage.error(error.message || '删除失败')
    }
  }
}
</script>

<style scoped>
.blueprint-grid {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(230px, 1fr));
  gap: 16px;
}

.bp-card {
  background: var(--ml-bg-surface);
  border: 1px solid var(--ml-border);
  border-radius: 10px;
  padding: 16px;
  cursor: pointer;
  display: flex;
  flex-direction: column;
  gap: 12px;
  transition: border-color 0.2s, box-shadow 0.2s, transform 0.2s;
}

.bp-card:hover {
  border-color: var(--ml-accent);
  box-shadow: var(--ml-shadow-md);
  transform: translateY(-2px);
}

.bp-card-top {
  display: flex;
  align-items: center;
  justify-content: space-between;
}

.bp-icon {
  width: 44px;
  height: 44px;
  border-radius: 10px;
  background: var(--ml-accent-soft);
  color: var(--ml-accent);
  display: flex;
  align-items: center;
  justify-content: center;
}

.bp-name {
  font-size: 15px;
  font-weight: 600;
  color: var(--ml-text-primary);
  margin-bottom: 4px;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.bp-meta {
  font-size: 12px;
  color: var(--ml-text-muted);
}

.bp-footer {
  display: flex;
  align-items: center;
  justify-content: flex-end;
  gap: 8px;
  padding-top: 10px;
  border-top: 1px solid var(--ml-border);
}

.bp-url {
  word-break: break-all;
  color: var(--ml-text-secondary);
  font-size: 13px;
}

.preview-hint {
  margin-top: 12px;
  font-size: 12px;
  color: var(--ml-text-muted);
}
</style>
