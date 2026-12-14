<script setup lang="ts">
import { ref, reactive } from 'vue'
import { useRouter, useRoute } from 'vue-router'
import { ElMessage } from 'element-plus'
import { useAuthStore } from '@/stores/auth'

const router = useRouter()
const route = useRoute()
const authStore = useAuthStore()

const loginForm = reactive({
  username: '',
  password: '',
  rememberMe: false,
})

const loading = ref(false)
const passwordVisible = ref(false)

const redirect = (route.query.redirect as string) || '/dashboard'

async function handleLogin() {
  loading.value = true
  try {
    await authStore.login(loginForm)
    ElMessage.success('登录成功')
    router.push(redirect)
  } catch (error: unknown) {
    const err = error as { code?: number; message?: string }
    ElMessage.error(err.message || '登录失败，请检查用户名和密码')
  } finally {
    loading.value = false
  }
}

function handleKeyUp(event: KeyboardEvent) {
  if (event.key === 'Enter') {
    handleLogin()
  }
}
</script>

<template>
  <div class="login-container">
    <div class="login-card">
      <div class="login-header">
        <div class="logo">
          <el-icon class="logo-icon"><Monitor /></el-icon>
          <span>Kab</span>
        </div>
        <h1>具身智能数据标注平台</h1>
        <p class="subtitle">登录以继续</p>
      </div>

      <el-form :model="loginForm" @keyup.enter="handleKeyUp" @submit.prevent="handleLogin" class="login-form">
        <el-form-item>
          <el-input
            v-model="loginForm.username"
            placeholder="用户名"
            prefix-icon="User"
            clearable
            @keyup.enter="handleKeyUp"
          />
        </el-form-item>

        <el-form-item>
          <el-input
            v-model="loginForm.password"
            :type="passwordVisible ? 'text' : 'password'"
            placeholder="密码"
            prefix-icon="Lock"
            :suffix-icon="passwordVisible ? 'View' : 'Hide'"
            @click:suffix="passwordVisible = !passwordVisible"
            @keyup.enter="handleKeyUp"
          />
        </el-form-item>

        <el-form-item>
          <el-checkbox v-model="loginForm.rememberMe">记住我</el-checkbox>
        </el-form-item>

        <el-form-item>
          <el-button
            type="primary"
            :loading="loading"
            block
            size="large"
            native-type="submit"
          >
            登录
          </el-button>
        </el-form-item>
      </el-form>

      <div class="login-footer">
        <p>默认账号: admin / Kab@2026</p>
        <p class="version">v0.1.0-dev</p>
      </div>
    </div>

    <div class="login-bg">
      <div class="bg-shape shape-1"></div>
      <div class="bg-shape shape-2"></div>
      <div class="bg-shape shape-3"></div>
    </div>
  </div>
</template>

<style scoped lang="scss">
@use '@/styles/variables' as *;

.login-container {
  position: relative;
  width: 100%;
  height: 100%;
  display: flex;
  align-items: center;
  justify-content: center;
  overflow: hidden;
}

.login-card {
  position: relative;
  z-index: 1;
  width: 100%;
  max-width: 400px;
  padding: $kab-space-xl;
  background: $kab-bg-secondary;
  border: 1px solid $kab-border-color;
  border-radius: $kab-radius-lg;
  box-shadow: $kab-shadow-lg;

  .login-header {
    text-align: center;
    margin-bottom: $kab-space-xl;

    .logo {
      display: inline-flex;
      align-items: center;
      gap: $kab-space-sm;
      color: $kab-primary;
      font-size: 24px;
      font-weight: 700;
      margin-bottom: $kab-space-md;

      .logo-icon {
        font-size: 28px;
      }
    }

    h1 {
      font-size: 20px;
      font-weight: 600;
      color: $kab-text-primary;
      margin: 0 0 $kab-space-xs;
    }

    .subtitle {
      color: $kab-text-muted;
      font-size: 14px;
      margin: 0;
    }
  }

  .login-form {
    margin-bottom: $kab-space-lg;

    :deep(.el-form-item) {
      margin-bottom: $kab-space-md;
    }

    :deep(.el-input) {
      :deep(.el-input__inner) {
        background: $kab-bg-primary;
        border-color: $kab-border-color;
        color: $kab-text-primary;

        &:hover {
          border-color: $kab-border-light;
        }

        &:focus {
          border-color: $kab-primary;
          box-shadow: 0 0 0 2px color-mix(in srgb, $kab-primary 20%, transparent);
        }
      }
    }
  }

  .login-footer {
    text-align: center;
    padding-top: $kab-space-md;
    border-top: 1px solid $kab-border-color;

    p {
      margin: $kab-space-xs 0;
      font-size: 12px;
      color: $kab-text-muted;
    }

    .version {
      color: $kab-text-disabled;
    }
  }
}

.login-bg {
  position: absolute;
  inset: 0;
  overflow: hidden;
  pointer-events: none;

  .bg-shape {
    position: absolute;
    border-radius: 50%;
    background: linear-gradient(135deg, color-mix(in srgb, $kab-primary 20%, transparent), transparent);
    animation: float 20s ease-in-out infinite;
  }

  .shape-1 {
    width: 300px;
    height: 300px;
    top: -100px;
    right: -100px;
    animation-delay: 0s;
  }

  .shape-2 {
    width: 200px;
    height: 200px;
    bottom: -50px;
    left: -50px;
    animation-delay: -7s;
  }

  .shape-3 {
    width: 150px;
    height: 150px;
    top: 50%;
    left: 50%;
    transform: translate(-50%, -50%);
    animation-delay: -14s;
  }
}

@keyframes float {
  0%, 100% {
    transform: translate(0, 0) scale(1);
    opacity: 0.3;
  }
  25% {
    transform: translate(30px, -30px) scale(1.05);
    opacity: 0.5;
  }
  50% {
    transform: translate(-20px, 20px) scale(0.95);
    opacity: 0.4;
  }
  75% {
    transform: translate(-30px, -20px) scale(1.02);
    opacity: 0.5;
  }
}
</style>