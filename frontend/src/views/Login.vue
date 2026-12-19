<template>
  <div class="login-page">
    <div class="login-card">
      <div class="login-brand">
        <div class="brand-badge">
          <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2">
            <path d="M12 2L2 7L12 12L22 7L12 2Z" stroke-linecap="round" stroke-linejoin="round" />
            <path d="M2 17L12 22L22 17" stroke-linecap="round" stroke-linejoin="round" />
            <path d="M2 12L12 17L22 12" stroke-linecap="round" stroke-linejoin="round" />
          </svg>
        </div>
        <div>
          <h1 class="brand-name">模具精益生产管理系统</h1>
          <p class="brand-tag">MOLD LEAN MES · 生产看板与物料追溯</p>
        </div>
      </div>

      <el-tabs v-model="mode" stretch class="auth-tabs">
        <el-tab-pane label="账号登录" name="login">
          <el-form
            ref="loginFormRef"
            :model="loginForm"
            :rules="loginRules"
            label-position="top"
            @keyup.enter="handleLogin">
            <el-form-item label="用户名" prop="username">
              <el-input
                v-model="loginForm.username"
                placeholder="请输入用户名（如 admin / operator）"
                :prefix-icon="User"
                size="large" />
            </el-form-item>
            <el-form-item label="密码" prop="password">
              <el-input
                v-model="loginForm.password"
                type="password"
                show-password
                placeholder="请输入密码"
                :prefix-icon="Lock"
                size="large" />
            </el-form-item>
            <el-button
              type="primary"
              size="large"
              class="submit-btn"
              :loading="loading"
              @click="handleLogin">
              登 录
            </el-button>
          </el-form>

          <div v-if="isMockMode" class="quick-demo">
            <div class="quick-label">快捷体验账号</div>
            <div class="quick-actions">
              <el-button size="small" plain @click="quickLogin('admin', 'admin123')">
                管理员一键登录 (admin)
              </el-button>
              <el-button size="small" plain @click="quickLogin('operator', 'operator123')">
                操作员一键登录 (operator)
              </el-button>
            </div>
          </div>
        </el-tab-pane>

        <el-tab-pane label="注册新账号" name="register">
          <el-form
            ref="registerFormRef"
            :model="registerForm"
            :rules="registerRules"
            label-position="top"
            @keyup.enter="handleRegister">
            <el-form-item label="用户名" prop="username">
              <el-input
                v-model="registerForm.username"
                placeholder="3-50个字符"
                :prefix-icon="User"
                size="large" />
            </el-form-item>
            <el-form-item label="姓名 / 工位名称" prop="fullName">
              <el-input
                v-model="registerForm.fullName"
                placeholder="例如：李工（选填）"
                size="large" />
            </el-form-item>
            <el-form-item label="密码" prop="password">
              <el-input
                v-model="registerForm.password"
                type="password"
                show-password
                placeholder="至少 6 位"
                :prefix-icon="Lock"
                size="large" />
            </el-form-item>
            <el-button
              type="primary"
              size="large"
              class="submit-btn"
              :loading="loading"
              @click="handleRegister">
              注册并进入系统
            </el-button>
          </el-form>
        </el-tab-pane>
      </el-tabs>

      <div class="login-footer">
        <el-tag v-if="isMockMode" type="warning" size="small" effect="light">
          当前为纯前端演示模式（本地持久化）
        </el-tag>
        <el-tag v-else type="success" size="small" effect="light">
          已启用 JWT 安全鉴权
        </el-tag>
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { Lock, User } from '@element-plus/icons-vue'
import { isMockMode } from '../api'
import { useAuthStore } from '../stores/auth'

const route = useRoute()
const router = useRouter()
const authStore = useAuthStore()

const mode = ref('login')
const loading = ref(false)
const loginFormRef = ref(null)
const registerFormRef = ref(null)

const loginForm = ref({
  username: '',
  password: ''
})

const registerForm = ref({
  username: '',
  fullName: '',
  password: ''
})

const loginRules = {
  username: [{ required: true, message: '请输入用户名', trigger: 'blur' }],
  password: [{ required: true, message: '请输入密码', trigger: 'blur' }]
}

const registerRules = {
  username: [
    { required: true, message: '请输入用户名', trigger: 'blur' },
    { min: 3, max: 50, message: '用户名长度需在 3-50 个字符之间', trigger: 'blur' }
  ],
  password: [
    { required: true, message: '请输入密码', trigger: 'blur' },
    { min: 6, message: '密码长度至少 6 位', trigger: 'blur' }
  ]
}

const redirectAfterAuth = () => {
  const target = typeof route.query.redirect === 'string' && route.query.redirect.startsWith('/')
    ? route.query.redirect
    : '/'
  router.replace(target)
}

const handleLogin = async () => {
  if (!loginFormRef.value) return
  try {
    await loginFormRef.value.validate()
  } catch {
    return
  }

  loading.value = true
  try {
    await authStore.login(loginForm.value)
    ElMessage.success('登录成功')
    redirectAfterAuth()
  } catch (error) {
    ElMessage.error(error.message || '登录失败')
  } finally {
    loading.value = false
  }
}

const quickLogin = async (username, password) => {
  loginForm.value.username = username
  loginForm.value.password = password
  loading.value = true
  try {
    await authStore.login({ username, password })
    ElMessage.success(`欢迎回来，${authStore.displayName}`)
    redirectAfterAuth()
  } catch (error) {
    ElMessage.error(error.message || '登录失败')
  } finally {
    loading.value = false
  }
}

const handleRegister = async () => {
  if (!registerFormRef.value) return
  try {
    await registerFormRef.value.validate()
  } catch {
    return
  }

  loading.value = true
  try {
    await authStore.register(registerForm.value)
    ElMessage.success('注册成功，已自动登录')
    redirectAfterAuth()
  } catch (error) {
    ElMessage.error(error.message || '注册失败')
  } finally {
    loading.value = false
  }
}
</script>

<style scoped>
.login-page {
  min-height: 100vh;
  display: flex;
  align-items: center;
  justify-content: center;
  padding: 24px;
  background: radial-gradient(circle at top right, #dbeafe 0%, #f8fafc 48%, #f1f5f9 100%);
}

.login-card {
  width: 100%;
  max-width: 440px;
  background: #ffffff;
  border: 1px solid var(--ml-border);
  border-radius: 16px;
  padding: 32px;
  box-shadow: 0 12px 32px rgba(15, 23, 42, 0.08);
}

.login-brand {
  display: flex;
  align-items: center;
  gap: 14px;
  margin-bottom: 24px;
}

.brand-badge {
  width: 44px;
  height: 44px;
  border-radius: 12px;
  background: var(--ml-accent);
  color: #ffffff;
  display: flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
}

.brand-badge svg {
  width: 22px;
  height: 22px;
}

.brand-name {
  font-size: 20px;
  font-weight: 700;
  color: var(--ml-text-primary);
  line-height: 1.25;
}

.brand-tag {
  font-size: 11px;
  font-weight: 600;
  color: var(--ml-text-muted);
  letter-spacing: 0.05em;
  margin-top: 2px;
}

.submit-btn {
  width: 100%;
  margin-top: 6px;
  font-weight: 600;
}

.quick-demo {
  margin-top: 20px;
  padding-top: 16px;
  border-top: 1px dashed var(--ml-border);
}

.quick-label {
  font-size: 12px;
  color: var(--ml-text-muted);
  margin-bottom: 10px;
  text-align: center;
}

.quick-actions {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
  justify-content: center;
}

.login-footer {
  margin-top: 20px;
  display: flex;
  justify-content: center;
}
</style>
