<script setup lang="ts">
import { useRouter } from 'vue-router'

const router = useRouter()

function goHome() {
  router.push('/dashboard')
}

function goBack() {
  router.back()
}
</script>

<template>
  <div class="not-found">
    <div class="not-found-content">
      <div class="error-code">404</div>
      <h1>页面未找到</h1>
      <p>抱歉，您访问的页面不存在或已被移动。</p>
      <div class="actions">
        <el-button type="primary" @click="goHome">
          <el-icon><House /></el-icon>
          返回首页
        </el-button>
        <el-button @click="goBack">
          <el-icon><Back /></el-icon>
          返回上一页
        </el-button>
      </div>
    </div>
  </div>
</template>

<style scoped lang="scss">
@use '@/styles/variables' as *;

.not-found {
  height: 100%;
  display: flex;
  align-items: center;
  justify-content: center;
  background: $kab-bg-primary;
}

.not-found-content {
  text-align: center;
  padding: $kab-space-2xl;

  .error-code {
    font-size: 120px;
    font-weight: 800;
    color: $kab-primary;
    line-height: 1;
    margin-bottom: $kab-space-md;
    text-shadow: $kab-shadow-glow;
  }

  h1 {
    font-size: 28px;
    font-weight: 600;
    color: $kab-text-primary;
    margin: 0 0 $kab-space-sm;
  }

  p {
    font-size: 16px;
    color: $kab-text-secondary;
    margin: 0 0 $kab-space-xl;
  }

  .actions {
    display: flex;
    gap: $kab-space-md;
    justify-content: center;
  }
}
</style>