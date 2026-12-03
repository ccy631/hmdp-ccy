<template>
  <div class="shop-list-page">
    <div class="top-nav">
      <button class="top-nav-btn" @click="router.back()">
        <el-icon><ArrowLeft /></el-icon>
      </button>
      <div class="top-nav-title">{{ pageTitle }}</div>
      <div style="width: 34px" />
    </div>

    <div class="filter-bar">
      <div class="search-box">
        <el-icon class="search-ico"><Search /></el-icon>
        <input
          v-model="keyword"
          type="text"
          placeholder="输入店名关键字筛选，如：茶餐厅、火锅"
          @keyup.enter="handleKeywordSearch"
        />
        <el-button type="primary" size="small" round @click="handleKeywordSearch">
          搜索
        </el-button>
      </div>

      <div class="type-pills">
        <button
          class="type-pill"
          :class="{ active: !selectedTypeId }"
          @click="selectType(null)"
        >
          全部商户
        </button>
        <button
          v-for="t in shopTypes"
          :key="t.id"
          class="type-pill"
          :class="{ active: String(selectedTypeId) === String(t.id) }"
          @click="selectType(t)"
        >
          {{ t.name }}
        </button>
      </div>
    </div>

    <div v-if="backendOffline" class="offline-banner">
      <div class="offline-banner-title">后端服务暂未连接 (127.0.0.1:8081)</div>
      <div class="offline-banner-desc">请先启动 Spring Boot 后端服务后点击重试</div>
      <el-button type="primary" size="small" round @click="fetchShops(1)">重新加载</el-button>
    </div>

    <div class="list-wrap">
      <div v-if="loading && shops.length === 0" class="loading-box">
        <el-skeleton :rows="4" animated />
      </div>

      <template v-else-if="shops.length > 0">
        <ShopCard
          v-for="shop in shops"
          :key="shop.id"
          :shop="shop"
          @click="router.push(`/shop/${shop.id}`)"
        />

        <div class="load-more-row">
          <el-button
            v-if="hasMore"
            round
            plain
            :loading="loadingMore"
            @click="loadMore"
          >
            加载更多商户
          </el-button>
          <span v-else class="no-more-text">已展示全部商户</span>
        </div>
      </template>

      <div v-else-if="!backendOffline" class="empty-wrap surface-card">
        <el-empty description="没有找到匹配的商户" :image-size="78" />
      </div>
    </div>
  </div>
</template>

<script setup>
import { computed, onMounted, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import ShopCard from '@/components/ShopCard.vue'
import { getShopsByName, getShopsByType, getShopTypes } from '@/api/shop'

const route = useRoute()
const router = useRouter()

const shopTypes = ref([])
const shops = ref([])
const selectedTypeId = ref(route.query.typeId ? String(route.query.typeId) : '')
const keyword = ref(route.query.keyword ? String(route.query.keyword) : '')
const currentPage = ref(1)
const hasMore = ref(false)
const loading = ref(false)
const loadingMore = ref(false)
const backendOffline = ref(false)

const pageTitle = computed(() => {
  if (selectedTypeId.value) {
    const found = shopTypes.value.find((t) => String(t.id) === String(selectedTypeId.value))
    return found?.name || route.query.typeName || '商户列表'
  }
  if (keyword.value.trim()) {
    return `搜索：${keyword.value.trim()}`
  }
  return '探索好店'
})

async function loadTypes() {
  try {
    const res = await getShopTypes({ silentNetworkError: true })
    shopTypes.value = Array.isArray(res?.data) ? res.data : []
  } catch {
    // 忽略，由主列表展示离线提示
  }
}

async function fetchShops(page = 1) {
  if (page === 1) {
    loading.value = true
  } else {
    loadingMore.value = true
  }
  backendOffline.value = false

  try {
    let res
    if (selectedTypeId.value) {
      res = await getShopsByType(selectedTypeId.value, page, { silentNetworkError: true })
    } else {
      res = await getShopsByName(keyword.value.trim(), page, { silentNetworkError: true })
    }
    const list = Array.isArray(res?.data) ? res.data : []
    if (page === 1) {
      shops.value = list
    } else {
      shops.value.push(...list)
    }
    currentPage.value = page
    const pageSize = selectedTypeId.value ? 5 : 10
    hasMore.value = list.length >= pageSize
  } catch (err) {
    if (err?.isNetworkError) {
      backendOffline.value = true
    }
  } finally {
    loading.value = false
    loadingMore.value = false
  }
}

function handleKeywordSearch() {
  selectedTypeId.value = ''
  router.replace({
    path: '/shops',
    query: keyword.value.trim() ? { keyword: keyword.value.trim() } : {}
  })
  fetchShops(1)
}

function selectType(type) {
  keyword.value = ''
  selectedTypeId.value = type ? String(type.id) : ''
  router.replace({
    path: '/shops',
    query: type ? { typeId: type.id, typeName: type.name } : {}
  })
  fetchShops(1)
}

function loadMore() {
  fetchShops(currentPage.value + 1)
}

watch(
  () => [route.query.typeId, route.query.keyword],
  ([tId, kw]) => {
    const nextType = tId ? String(tId) : ''
    const nextKw = kw ? String(kw) : ''
    if (nextType !== selectedTypeId.value || nextKw !== keyword.value) {
      selectedTypeId.value = nextType
      keyword.value = nextKw
      fetchShops(1)
    }
  }
)

onMounted(() => {
  loadTypes()
  fetchShops(1)
})
</script>

<style scoped>
.filter-bar {
  background: #fff;
  padding: 10px 14px 12px;
  border-bottom: 1px solid var(--border-light);
}

.search-box {
  display: flex;
  align-items: center;
  gap: 8px;
  background: #f4f6fa;
  border-radius: 999px;
  padding: 5px 6px 5px 12px;
  margin-bottom: 10px;
}

.search-ico {
  color: var(--text-muted);
}

.search-box input {
  flex: 1;
  border: none;
  outline: none;
  background: transparent;
  font-size: 13px;
  color: var(--text-main);
}

.type-pills {
  display: flex;
  gap: 8px;
  overflow-x: auto;
  padding-bottom: 2px;
}

.type-pills::-webkit-scrollbar {
  display: none;
}

.type-pill {
  flex-shrink: 0;
  border: none;
  background: #f4f6fa;
  color: var(--text-sub);
  font-size: 12px;
  padding: 6px 12px;
  border-radius: 999px;
  cursor: pointer;
  transition: all 0.16s ease;
}

.type-pill.active {
  background: var(--brand-soft);
  color: var(--brand);
  font-weight: 600;
}

.list-wrap {
  padding: 12px 14px;
  display: flex;
  flex-direction: column;
  gap: 10px;
}

.loading-box {
  background: #fff;
  border-radius: 16px;
  padding: 16px;
}

.load-more-row {
  display: flex;
  justify-content: center;
  padding: 8px 0 4px;
}

.no-more-text {
  font-size: 12px;
  color: var(--text-muted);
}

.empty-wrap {
  padding: 20px 0;
}
</style>
