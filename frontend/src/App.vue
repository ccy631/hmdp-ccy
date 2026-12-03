<template>
  <div class="h5-viewport">
    <main class="page-content" :class="{ 'has-tabbar': showTabBar }">
      <router-view />
    </main>

    <nav v-if="showTabBar" class="tabbar">
      <router-link
        v-for="tab in tabs"
        :key="tab.path"
        :to="tab.path"
        class="tab-item"
        :class="{ active: isActive(tab.path) }"
      >
        <el-icon class="tab-icon"><component :is="tab.icon" /></el-icon>
        <span class="tab-label">{{ tab.label }}</span>
      </router-link>
    </nav>
  </div>
</template>

<script setup>
import { computed } from 'vue'
import { useRoute } from 'vue-router'

const route = useRoute()

const showTabBar = computed(() => Boolean(route.meta.showTabBar))

const tabs = [
  { path: '/', label: '首页', icon: 'HomeFilled' },
  { path: '/shops', label: '找商户', icon: 'Shop' },
  { path: '/orders', label: '查订单', icon: 'Tickets' },
  { path: '/ai', label: '智能客服', icon: 'ChatDotRound' },
  { path: '/profile', label: '我的', icon: 'User' }
]

function isActive(path) {
  if (path === '/') return route.path === '/'
  return route.path.startsWith(path)
}
</script>

<style scoped>
.tabbar {
  position: fixed;
  bottom: 0;
  left: 50%;
  transform: translateX(-50%);
  width: 100%;
  max-width: 440px;
  height: 62px;
  background: rgba(255, 255, 255, 0.92);
  backdrop-filter: blur(18px);
  border-top: 1px solid var(--border-light);
  display: grid;
  grid-template-columns: repeat(5, 1fr);
  align-items: center;
  z-index: 50;
  padding-bottom: env(safe-area-inset-bottom, 0);
}

.tab-item {
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 3px;
  color: var(--text-muted);
  transition: color 0.18s ease, transform 0.18s ease;
}

.tab-item.active {
  color: var(--brand);
}

.tab-icon {
  font-size: 20px;
}

.tab-label {
  font-size: 11px;
  font-weight: 500;
}
</style>
