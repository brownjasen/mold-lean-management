<script setup>
import { computed } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { ArrowDown, RefreshRight, SwitchButton, UserFilled } from '@element-plus/icons-vue'
import { isMockMode, resetMockData } from './api'
import { useAuthStore } from './stores/auth'

const route = useRoute()
const router = useRouter()
const authStore = useAuthStore()

const isLoginPage = computed(() => route.name === 'login')

const activeMenu = computed(() => {
  if (route.path.startsWith('/material')) return '/material'
  if (route.path.startsWith('/schedule')) return '/schedule'
  if (route.path.startsWith('/scan')) return '/scan'
  return '/'
})

const handleResetDemo = async () => {
  try {
    await ElMessageBox.confirm(
      '确定将演示数据恢复为初始状态吗？当前浏览器本地修改将被清空。',
      '重置演示数据',
      { type: 'warning', confirmButtonText: '确认重置', cancelButtonText: '取消' }
    )
    resetMockData()
    ElMessage.success('演示数据已重置')
    window.location.reload()
  } catch {
    // cancelled
  }
}

const handleLogout = () => {
  authStore.logout()
  ElMessage.success('已退出登录')
  router.replace({ name: 'login' })
}
</script>

<template>
  <div class="app-shell">
    <header v-if="!isLoginPage" class="app-header">
      <div class="header-inner">
        <div class="header-left">
          <router-link to="/" class="brand">
            <div class="brand-mark">
              <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2">
                <path d="M12 2L2 7L12 12L22 7L12 2Z" stroke-linecap="round" stroke-linejoin="round" />
                <path d="M2 17L12 22L22 17" stroke-linecap="round" stroke-linejoin="round" />
                <path d="M2 12L12 17L22 12" stroke-linecap="round" stroke-linejoin="round" />
              </svg>
            </div>
            <div class="brand-text">
              <span class="brand-title">模具精益生产系统</span>
              <span class="brand-sub">MOLD LEAN MES</span>
            </div>
          </router-link>

          <nav class="nav-links">
            <router-link to="/" class="nav-link" :class="{ active: activeMenu === '/' }">
              生产总览
            </router-link>
            <router-link to="/schedule" class="nav-link" :class="{ active: activeMenu === '/schedule' }">
              机台排程
            </router-link>
            <router-link to="/scan" class="nav-link" :class="{ active: activeMenu === '/scan' }">
              扫码报工
            </router-link>
            <router-link to="/material" class="nav-link" :class="{ active: activeMenu === '/material' }">
              物料管理
            </router-link>
          </nav>
        </div>

        <div class="header-right">
          <el-tag v-if="isMockMode" type="warning" effect="light" round class="mode-tag">
            演示模式
          </el-tag>
          <el-tag v-else type="success" effect="light" round class="mode-tag">
            API 模式
          </el-tag>

          <el-button
            v-if="isMockMode && authStore.isAdmin"
            size="small"
            plain
            :icon="RefreshRight"
            @click="handleResetDemo">
            重置演示数据
          </el-button>

          <el-dropdown v-if="authStore.isAuthenticated" trigger="click">
            <button class="user-trigger">
              <el-icon><UserFilled /></el-icon>
              <span>{{ authStore.displayName }}</span>
              <el-tag size="small" :type="authStore.isAdmin ? 'danger' : 'info'" effect="plain">
                {{ authStore.isAdmin ? '管理员' : '操作员' }}
              </el-tag>
              <el-icon class="arrow-icon"><ArrowDown /></el-icon>
            </button>
            <template #dropdown>
              <el-dropdown-menu>
                <el-dropdown-item disabled>
                  账号：{{ authStore.user?.username }}
                </el-dropdown-item>
                <el-dropdown-item divided :icon="SwitchButton" @click="handleLogout">
                  退出登录
                </el-dropdown-item>
              </el-dropdown-menu>
            </template>
          </el-dropdown>
        </div>
      </div>
    </header>

    <main :class="isLoginPage ? 'login-main' : 'app-main'">
      <router-view />
    </main>
  </div>
</template>

<style scoped>
.app-shell {
  min-height: 100vh;
  display: flex;
  flex-direction: column;
  background: var(--ml-bg-canvas);
}

.app-header {
  position: sticky;
  top: 0;
  z-index: 50;
  background: rgba(255, 255, 255, 0.94);
  backdrop-filter: blur(8px);
  border-bottom: 1px solid var(--ml-border);
  height: 60px;
}

.header-inner {
  max-width: 1440px;
  margin: 0 auto;
  padding: 0 24px;
  height: 100%;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
}

.header-left {
  display: flex;
  align-items: center;
  gap: 32px;
}

.brand {
  display: flex;
  align-items: center;
  gap: 10px;
  text-decoration: none;
}

.brand-mark {
  width: 34px;
  height: 34px;
  border-radius: 9px;
  background: var(--ml-accent);
  color: #ffffff;
  display: flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
}

.brand-mark svg {
  width: 18px;
  height: 18px;
}

.brand-text {
  display: flex;
  flex-direction: column;
  line-height: 1.15;
}

.brand-title {
  font-size: 16px;
  font-weight: 700;
  color: var(--ml-text-primary);
  letter-spacing: -0.01em;
}

.brand-sub {
  font-size: 10px;
  font-weight: 600;
  color: var(--ml-text-muted);
  letter-spacing: 0.08em;
}

.nav-links {
  display: flex;
  align-items: center;
  gap: 6px;
}

.nav-link {
  text-decoration: none;
  font-size: 14px;
  font-weight: 500;
  color: var(--ml-text-secondary);
  padding: 7px 14px;
  border-radius: 8px;
  transition: color 0.15s, background-color 0.15s;
}

.nav-link:hover {
  color: var(--ml-accent);
  background: var(--ml-bg-muted);
}

.nav-link.active {
  color: var(--ml-accent);
  background: var(--ml-accent-soft);
  font-weight: 600;
}

.header-right {
  display: flex;
  align-items: center;
  gap: 10px;
}

.user-trigger {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  padding: 5px 10px;
  border: 1px solid var(--ml-border);
  border-radius: 8px;
  background: #ffffff;
  color: var(--ml-text-primary);
  font-size: 13px;
  font-weight: 500;
  cursor: pointer;
  transition: border-color 0.15s;
}

.user-trigger:hover {
  border-color: var(--ml-accent);
}

.arrow-icon {
  font-size: 12px;
  color: var(--ml-text-muted);
}

.app-main {
  flex: 1;
  padding: 24px;
}

.login-main {
  flex: 1;
}

@media (max-width: 768px) {
  .header-inner {
    padding: 0 14px;
  }
  .brand-sub,
  .mode-tag {
    display: none;
  }
  .app-main {
    padding: 16px 12px;
  }
}
</style>
