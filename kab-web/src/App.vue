<script setup lang="ts">
import { useAuthStore } from '@/stores/auth'
import { useProjectStore } from '@/stores/project'

const authStore = useAuthStore()
const projectStore = useProjectStore()

// 初始化认证状态
authStore.initAuth()
projectStore.initProject()
</script>

<template>
  <router-view v-slot="{ Component }">
    <transition name="fade" mode="out-in">
      <component :is="Component" />
    </transition>
  </router-view>
</template>

<style scoped></style>