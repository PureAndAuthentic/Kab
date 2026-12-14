<script setup lang="ts">
import { h, defineComponent, type Component } from 'vue'

interface NavItem {
  name: string
  icon: string
  title: string
  roles?: string[]
  status?: 'dev' | 'beta' | 'stable'
}

interface NavGroup {
  label: string
  items: NavItem[]
}

interface Props {
  groups: NavGroup[]
  collapsed: boolean
  activeName: string
}

const props = defineProps<Props>()
const emit = defineEmits<{ 'nav-click': [name: string] }>()

// 动态导入 Element Plus 图标
const iconMap = new Map<string, Component>()

async function getIcon(name: string): Promise<Component> {
  if (!iconMap.has(name)) {
    try {
      const mod = await import(`@element-plus/icons-vue/${name}`)
      iconMap.set(name, mod.default)
    } catch {
      iconMap.set(name, () => null)
    }
  }
  return iconMap.get(name)!
}

// 菜单项组件
const MenuItem = defineComponent({
  name: 'SidebarMenuItem',
  props: {
    item: { type: Object as () => NavItem, required: true },
    collapsed: Boolean,
    active: Boolean,
  },
  emits: ['click'],
  async setup(props, { emit }) {
    const IconComp = await getIcon(props.item.icon)
    function getStatusTag(status: string) {
      const config: Record<string, { label: string; type: 'info' | 'warning' | 'success' | 'danger' }> = {
        dev: { label: '开发中', type: 'warning' },
        beta: { label: 'Beta', type: 'info' },
        stable: { label: '稳定', type: 'success' },
      }
      return config[status] || { label: status, type: 'info' }
    }

    return () =>
      h(
        'div',
        {
          class: [
            'nav-item',
            { active: props.active, collapsed: props.collapsed },
          ],
          onClick: () => emit('click', props.item.name),
          title: props.collapsed ? props.item.title : undefined,
        },
        [
          h('div', { class: 'nav-item-content' }, [
            h(IconComp, { class: 'nav-icon' }),
            !props.collapsed && h('span', { class: 'nav-title' }, props.item.title),
            !props.collapsed && props.item.status && h('el-tag', {
              size: 'small',
              effect: 'plain',
              type: getStatusTag(props.item.status).type,
              class: 'nav-status-tag',
            }, getStatusTag(props.item.status).label),
          ]),
        ],
      )
  },
})

// 菜单组组件
const MenuGroup = defineComponent({
  name: 'SidebarMenuGroup',
  props: {
    group: { type: Object as () => NavGroup, required: true },
    collapsed: Boolean,
    activeName: String,
  },
  emits: ['nav-click'],
  setup(props, { emit }) {
    return () =>
      h('div', { class: 'nav-group' }, [
        !props.collapsed && h('div', { class: 'nav-group-label' }, props.group.label),
        ...props.group.items.map((item) =>
          h(MenuItem, {
            key: item.name,
            item,
            collapsed: props.collapsed,
            active: props.activeName === item.name,
            onClick: (name: string) => emit('nav-click', name),
          }),
        ),
      ])
  },
})
</script>

<template>
  <el-menu
    :default-active="activeName"
    :collapse="collapsed"
    :unique-opened="true"
    router
    class="sidebar-menu"
  >
    <MenuGroup
      v-for="group in groups"
      :key="group.label"
      :group="group"
      :collapsed="collapsed"
      :active-name="activeName"
      @nav-click="emit('nav-click', $event)"
    />
  </el-menu>
</template>

<style scoped lang="scss">
@use '@/styles/variables' as *;

.sidebar-menu {
  border: none;
  background: transparent;
  padding: $kab-space-sm 0;
}

.nav-group {
  margin-bottom: $kab-space-xs;

  .nav-group-label {
    padding: $kab-space-xs $kab-space-md;
    font-size: 11px;
    font-weight: 600;
    text-transform: uppercase;
    letter-spacing: 0.5px;
    color: $kab-text-muted;
  }
}

.nav-item {
  display: flex;
  align-items: center;
  padding: $kab-space-sm $kab-space-md;
  border-radius: $kab-radius-md;
  margin: 0 $kab-space-sm $kab-space-xs;
  cursor: pointer;
  transition: all $kab-transition-fast;
  color: $kab-text-secondary;

  &:hover {
    background: $kab-bg-tertiary;
    color: $kab-text-primary;
  }

  &.active {
    background: color-mix(in srgb, $kab-primary 15%, $kab-bg-secondary);
    color: $kab-primary;
    font-weight: 500;

    .nav-icon {
      color: $kab-primary;
    }
  }

  .nav-item-content {
    display: flex;
    align-items: center;
    gap: $kab-space-md;
    width: 100%;
  }

  .nav-icon {
    font-size: 18px;
    color: inherit;
    flex-shrink: 0;
  }

  .nav-title {
    white-space: nowrap;
    overflow: hidden;
    text-overflow: ellipsis;
  }

  .nav-status-tag {
    margin-left: auto;
    font-size: 10px;
    padding: 0 6px;
    height: 18px;
    line-height: 18px;
  }
}

/* 折叠状态 tooltip 样式增强 */
.el-tooltip__content {
  font-size: 12px !important;
}
</style>