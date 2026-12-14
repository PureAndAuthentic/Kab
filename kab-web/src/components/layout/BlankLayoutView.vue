<script setup lang="ts"></script>

<template>
  <div class="blank-layout">
    <router-view v-slot="{ Component }">
      <transition name="fade" mode="out-in">
        <component :is="Component" />
      </transition>
    </router-view>
  </div>
</template>

<style scoped lang="scss">
@use '@/styles/variables' as *;

.blank-layout {
  height: 100%;
  display: flex;
  align-items: center;
  justify-content: center;
  background: $kab-bg-primary;
}
</style>