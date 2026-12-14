<script setup lang="ts">
import { ref, reactive, onMounted, watch } from 'vue'
import { useAuthStore } from '@/stores/auth'
import { ElMessage } from 'element-plus'
import { User, Lock, Monitor, Bell, Setting, Warning } from '@element-plus/icons-vue'

const authStore = useAuthStore()

const activeTab = ref<'profile' | 'security' | 'appearance' | 'notifications' | 'system'>('profile')

// 个人资料
const profileForm = reactive({
  displayName: authStore.user?.displayName || '',
  email: authStore.user?.email || '',
  phone: '',
  department: '',
  bio: '',
})

async function saveProfile() {
  // TODO: 调用更新资料 API
  ElMessage.success('个人资料已保存')
}

// 安全设置
const securityForm = reactive({
  currentPassword: '',
  newPassword: '',
  confirmPassword: '',
  twoFactorEnabled: false,
})

async function changePassword() {
  if (securityForm.newPassword !== securityForm.confirmPassword) {
    ElMessage.error('两次输入的密码不一致')
    return
  }
  if (securityForm.newPassword.length < 8) {
    ElMessage.error('密码长度至少 8 位')
    return
  }
  // TODO: 调用修改密码 API
  ElMessage.success('密码已修改，请重新登录')
  securityForm.currentPassword = ''
  securityForm.newPassword = ''
  securityForm.confirmPassword = ''
}

// 外观设置
const appearanceForm = reactive({
  theme: 'dark' as 'dark' | 'light' | 'auto',
  sidebarCollapsed: false,
  compactMode: false,
  language: 'zh-CN',
})

function applyTheme() {
  const html = document.documentElement
  if (appearanceForm.theme === 'dark') html.classList.add('dark')
  else if (appearanceForm.theme === 'light') html.classList.remove('dark')
  else html.classList.toggle('dark', window.matchMedia('(prefers-color-scheme: dark)').matches)
}

function applySidebarCollapsed() {
  // 由 LayoutView 控制，这里仅保存偏好
  localStorage.setItem('kab_sidebar_collapsed', String(appearanceForm.sidebarCollapsed))
}

// 通知设置
const notificationForm = reactive({
  emailEnabled: true,
  browserEnabled: true,
  taskAssigned: true,
  taskCompleted: true,
  reviewRequested: true,
  reviewCompleted: true,
  exportReady: true,
  experimentFinished: true,
})

async function saveNotifications() {
  ElMessage.success('通知设置已保存')
}

// 系统设置（仅管理员）
const systemForm = reactive({
  maxFileSize: 1024, // MB
  allowedFormats: 'zip,tar,pcd,ply,las,jpg,png,json',
  sessionTimeout: 120, // 分钟
  auditLogRetention: 365, // 天
  autoBackupEnabled: true,
  backupInterval: 24, // 小时
})

async function saveSystem() {
  ElMessage.success('系统设置已保存')
}

onMounted(() => {
  applyTheme()
  const collapsed = localStorage.getItem('kab_sidebar_collapsed')
  if (collapsed !== null) appearanceForm.sidebarCollapsed = collapsed === 'true'
})

watch(() => appearanceForm.theme, applyTheme)
watch(() => appearanceForm.sidebarCollapsed, applySidebarCollapsed)
</script>

<template>
  <div class="settings-view">
    <div class="page-header">
      <h1>系统设置</h1>
      <el-tag effect="plain" type="warning" class="dev-badge">
        <el-icon><Warning /></el-icon>
        开发中
      </el-tag>
    </div>

    <el-alert title="系统设置功能正在开发中，当前为演示界面" type="warning" show-icon :closable="false" class="dev-banner" />

    <el-container class="settings-container">
      <el-aside width="220px" class="settings-sidebar">
        <el-menu
          :default-active="activeTab"
          class="settings-menu"
          router
          :collapse-transition="false"
          @select="tab => activeTab = tab as any"
        >
          <el-menu-item index="profile"><el-icon><User /></el-icon><span>个人资料</span></el-menu-item>
          <el-menu-item index="security"><el-icon><Lock /></el-icon><span>安全设置</span></el-menu-item>
          <el-menu-item index="appearance"><el-icon><Monitor /></el-icon><span>外观设置</span></el-menu-item>
          <el-menu-item index="notifications"><el-icon><Bell /></el-icon><span>通知设置</span></el-menu-item>
          <el-menu-item index="system" v-if="authStore.isProjectAdmin"><el-icon><Setting /></el-icon><span>系统设置</span></el-menu-item>
        </el-menu>
      </el-aside>

      <el-main class="settings-main">
        <el-tabs v-model="activeTab" type="card" class="settings-tabs">
          <!-- 个人资料 -->
          <el-tab-pane label="个人资料" name="profile">
            <el-form :model="profileForm" label-width="100px" size="small">
              <el-form-item label="显示名称" required><el-input v-model="profileForm.displayName" placeholder="请输入显示名称" /></el-form-item>
              <el-form-item label="邮箱" required><el-input v-model="profileForm.email" type="email" placeholder="请输入邮箱" /></el-form-item>
              <el-form-item label="手机号"><el-input v-model="profileForm.phone" placeholder="请输入手机号" /></el-form-item>
              <el-form-item label="部门"><el-input v-model="profileForm.department" placeholder="请输入部门" /></el-form-item>
              <el-form-item label="个人简介"><el-input v-model="profileForm.bio" type="textarea" placeholder="请输入个人简介" :rows="3" /></el-form-item>
              <el-form-item><el-button type="primary" @click="saveProfile">保存</el-button></el-form-item>
            </el-form>
          </el-tab-pane>

          <!-- 安全设置 -->
          <el-tab-pane label="安全设置" name="security">
            <el-card class="settings-card">
              <template #header><h3>修改密码</h3></template>
              <el-form :model="securityForm" label-width="120px" size="small">
                <el-form-item label="当前密码"><el-input v-model="securityForm.currentPassword" type="password" placeholder="请输入当前密码" show-password /></el-form-item>
                <el-form-item label="新密码"><el-input v-model="securityForm.newPassword" type="password" placeholder="请输入新密码（至少8位）" show-password /></el-form-item>
                <el-form-item label="确认新密码"><el-input v-model="securityForm.confirmPassword" type="password" placeholder="请再次输入新密码" show-password /></el-form-item>
                <el-form-item><el-button type="primary" @click="changePassword">修改密码</el-button></el-form-item>
              </el-form>
            </el-card>
            <el-card class="settings-card" style="margin-top: 16px">
              <template #header><h3>双因子认证</h3></template>
              <el-form :model="securityForm" label-width="120px" size="small">
                <el-form-item label="启用 2FA"><el-switch v-model="securityForm.twoFactorEnabled" @change="val => ElMessage.info(val ? '请使用认证器扫描二维码' : '已禁用 2FA')" /></el-form-item>
              </el-form>
            </el-card>
          </el-tab-pane>

          <!-- 外观设置 -->
          <el-tab-pane label="外观设置" name="appearance">
            <el-card class="settings-card">
              <template #header><h3>主题</h3></template>
              <el-form :model="appearanceForm" label-width="100px" size="small">
                <el-form-item label="主题模式"><el-radio-group v-model="appearanceForm.theme"><el-radio value="dark">深色</el-radio><el-radio value="light">浅色</el-radio><el-radio value="auto">跟随系统</el-radio></el-radio-group></el-form-item>
                <el-form-item label="侧边栏折叠"><el-switch v-model="appearanceForm.sidebarCollapsed" /></el-form-item>
                <el-form-item label="紧凑模式"><el-switch v-model="appearanceForm.compactMode" /></el-form-item>
                <el-form-item label="语言"><el-select v-model="appearanceForm.language" placeholder="请选择" style="width: 200px"><el-option label="简体中文" value="zh-CN" /><el-option label="English" value="en-US" /></el-select></el-form-item>
              </el-form>
            </el-card>
          </el-tab-pane>

          <!-- 通知设置 -->
          <el-tab-pane label="通知设置" name="notifications">
            <el-card class="settings-card">
              <template #header><h3>通知渠道</h3></template>
              <el-form :model="notificationForm" label-width="140px" size="small">
                <el-form-item label="邮件通知"><el-switch v-model="notificationForm.emailEnabled" /></el-form-item>
                <el-form-item label="浏览器通知"><el-switch v-model="notificationForm.browserEnabled" /></el-form-item>
              </el-form>
            </el-card>
            <el-card class="settings-card" style="margin-top: 16px">
              <template #header><h3>通知类型</h3></template>
              <el-form :model="notificationForm" label-width="180px" size="small">
                <el-form-item label="任务分配给我"><el-switch v-model="notificationForm.taskAssigned" /></el-form-item>
                <el-form-item label="任务完成"><el-switch v-model="notificationForm.taskCompleted" /></el-form-item>
                <el-form-item label="需要我复核"><el-switch v-model="notificationForm.reviewRequested" /></el-form-item>
                <el-form-item label="复核完成"><el-switch v-model="notificationForm.reviewCompleted" /></el-form-item>
                <el-form-item label="导出就绪"><el-switch v-model="notificationForm.exportReady" /></el-form-item>
                <el-form-item label="实验完成"><el-switch v-model="notificationForm.experimentFinished" /></el-form-item>
                <el-form-item><el-button type="primary" @click="saveNotifications">保存通知设置</el-button></el-form-item>
              </el-form>
            </el-card>
          </el-tab-pane>

          <!-- 系统设置 -->
          <el-tab-pane label="系统设置" name="system" v-if="authStore.isProjectAdmin">
            <el-card class="settings-card">
              <template #header><h3>上传限制</h3></template>
              <el-form :model="systemForm" label-width="160px" size="small">
                <el-form-item label="最大文件大小 (MB)"><el-input-number v-model="systemForm.maxFileSize" :min="10" :max="10240" :step="10" style="width: 200px" /></el-form-item>
                <el-form-item label="允许的文件格式"><el-input v-model="systemForm.allowedFormats" placeholder="逗号分隔" /></el-form-item>
              </el-form>
            </el-card>
            <el-card class="settings-card" style="margin-top: 16px">
              <template #header><h3>会话与审计</h3></template>
              <el-form :model="systemForm" label-width="160px" size="small">
                <el-form-item label="会话超时 (分钟)"><el-input-number v-model="systemForm.sessionTimeout" :min="10" :max="1440" :step="5" style="width: 200px" /></el-form-item>
                <el-form-item label="审计日志保留 (天)"><el-input-number v-model="systemForm.auditLogRetention" :min="30" :max="3650" :step="10" style="width: 200px" /></el-form-item>
              </el-form>
            </el-card>
            <el-card class="settings-card" style="margin-top: 16px">
              <template #header><h3>自动备份</h3></template>
              <el-form :model="systemForm" label-width="160px" size="small">
                <el-form-item label="启用自动备份"><el-switch v-model="systemForm.autoBackupEnabled" /></el-form-item>
                <el-form-item label="备份间隔 (小时)"><el-input-number v-model="systemForm.backupInterval" :min="1" :max="168" :step="1" style="width: 200px" /></el-form-item>
                <el-form-item><el-button type="primary" @click="saveSystem">保存系统设置</el-button></el-form-item>
              </el-form>
            </el-card>
          </el-tab-pane>
        </el-tabs>
      </el-main>
    </el-container>
  </div>
</template>

<style scoped lang="scss">
@use '@/styles/variables' as *;

.settings-view { height: 100%; }

.settings-container { height: 100%; }

.settings-sidebar { background: $kab-bg-secondary; border-right: 1px solid $kab-border-color; }
.settings-menu { border: none; background: transparent; padding: $kab-space-md 0; }
.settings-menu :deep(.el-menu-item) { padding: $kab-space-sm $kab-space-lg; margin: $kab-space-xs $kab-space-md; border-radius: $kab-radius-md; }
.settings-menu :deep(.el-menu-item.is-active) { background: color-mix(in srgb, $kab-primary 15%, $kab-bg-secondary); color: $kab-primary; }

.settings-main { padding: $kab-space-lg; overflow: auto; height: 100%; }
.settings-tabs :deep(.el-tab-pane) { padding: $kab-space-lg 0; }
.settings-card { background: $kab-bg-secondary; border: 1px solid $kab-border-color; }
.settings-card :deep(.el-card__header) { border-bottom: 1px solid $kab-border-color; padding-bottom: $kab-space-sm; }
.settings-card h3 { margin: 0; font-size: 14px; font-weight: 600; color: $kab-text-primary; }

.dev-badge {
  margin-left: $kab-space-md;
  font-size: 12px;
  height: 24px;
  line-height: 20px;
}

.dev-banner {
  margin-bottom: $kab-space-md;
}

.page-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: $kab-space-lg;
}

h1 {
  font-size: 24px;
  font-weight: 600;
  color: $kab-text-primary;
  margin: 0;
}
</style>