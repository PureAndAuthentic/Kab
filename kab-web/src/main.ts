// Polyfill for crypto.randomUUID (not available in all browsers)
if (typeof crypto !== 'undefined' && !crypto.randomUUID) {
  crypto.randomUUID = (): `${string}-${string}-${string}-${string}-${string}` => {
    return 'xxxxxxxx-xxxx-4xxx-yxxx-xxxxxxxxxxxx'.replace(/[xy]/g, (c) => {
      const r = (Math.random() * 16) | 0
      const v = c === 'x' ? r : (r & 0x3) | 0x8
      return v.toString(16)
    }) as `${string}-${string}-${string}-${string}-${string}`
  }
}

import { createApp } from 'vue'
import { createPinia } from 'pinia'
import router from './router'
import App from './App.vue'
import ElementPlus from 'element-plus'
import * as ElementPlusIconsVue from '@element-plus/icons-vue'
import { useAuthStore } from '@/stores/auth'
import { useProjectStore } from '@/stores/project'

import '@/styles/global.scss'

const app = createApp(App)

// 注册 Element Plus 图标
for (const [key, component] of Object.entries(ElementPlusIconsVue)) {
  app.component(key, component)
}

const pinia = createPinia()
app.use(pinia)

// 启动异步初始化（authStore.initAuth 现在是 async）
;(async () => {

// 初始化认证状态（从 localStorage 恢复 token、用户、项目列表，必要时补全 projects）
const authStore = useAuthStore()
await authStore.initAuth()

// 同步项目列表到 projectStore（避免路由守卫中项目列表为空导致重定向）
const projectStore = useProjectStore()
projectStore.syncFromAuthStore()
// 恢复上次选择的项目上下文（从 localStorage 读取 kab_last_project，仅设置 currentProjectId，不调用 API）
projectStore.restoreLastProjectFromStorage()

app.use(router)
app.use(ElementPlus, {
  locale: undefined, // 后续可接入多语言
})

app.mount('#app')
})()