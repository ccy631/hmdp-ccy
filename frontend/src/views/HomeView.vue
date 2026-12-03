<template>
  <div class="home-page">
    <!-- 顶部品牌搜索区 -->
    <header class="hero-header">
      <div class="hero-top-row">
        <div class="city-pill">
          <el-icon><LocationFilled /></el-icon>
          <span>杭州</span>
        </div>
        <div class="brand-title">黑马点评</div>
        <button class="publish-pill" @click="goPublish">
          <el-icon><EditPen /></el-icon>
          <span>写笔记</span>
        </button>
      </div>

      <div class="search-bar" @click="focusSearch">
        <el-icon class="search-ico"><Search /></el-icon>
        <input
          v-model="keyword"
          type="text"
          placeholder="搜索美食、KTV、周边好店..."
          @keyup.enter="handleSearch"
        />
        <button v-if="keyword" class="search-go-btn" @click.stop="handleSearch">搜索</button>
      </div>
    </header>

    <!-- 后端离线提示（仅在真实接口不可达时显示） -->
    <div v-if="backendOffline" class="offline-banner">
      <div class="offline-banner-title">后端服务暂未连接 (127.0.0.1:8081)</div>
      <div class="offline-banner-desc">
        当前为纯真实接口模式，启动 Spring Boot 后端后点击下方按钮即可加载商铺分类与探店笔记
      </div>
      <el-button type="primary" size="small" round :loading="loading" @click="loadHomeData">
        重新连接
      </el-button>
    </div>

    <!-- 10宫格商户分类 -->
    <section class="category-card surface-card">
      <div v-if="loadingTypes" class="type-skeleton-grid">
        <div v-for="i in 10" :key="i" class="type-skeleton-item">
          <div class="sk-circle" />
          <div class="sk-line" />
        </div>
      </div>

      <div v-else-if="shopTypes.length" class="type-grid">
        <div
          v-for="item in shopTypes"
          :key="item.id"
          class="type-item"
          @click="goShopType(item)"
        >
          <div class="type-icon-wrap">
            <img
              :src="resolveImageUrl(item.icon)"
              :alt="item.name"
              @error="(e) => (e.target.style.display = 'none')"
            />
          </div>
          <span class="type-name">{{ item.name }}</span>
        </div>
      </div>

      <div v-else class="empty-types-tip">
        <span>暂无分类数据</span>
        <el-button link type="primary" @click="router.push('/shops')">浏览商户页</el-button>
      </div>
    </section>

    <!-- 秒杀与查单快捷入口 Banner -->
    <section class="promo-banner surface-card" @click="router.push('/orders')">
      <div class="promo-left">
        <span class="promo-tag">Kafka 异步秒杀</span>
        <div class="promo-title">优惠券订单实时查单与支付</div>
        <div class="promo-sub">支持 500ms 轮询同步落库状态 & 模拟支付</div>
      </div>
      <div class="promo-btn">
        去查单 <el-icon><ArrowRight /></el-icon>
      </div>
    </section>

    <!-- 热门探店笔记 -->
    <section class="feed-section">
      <div class="section-head">
        <div class="section-title">热门探店</div>
        <button class="section-link" @click="router.push('/shops')">
          逛好店 <el-icon><ArrowRight /></el-icon>
        </button>
      </div>

      <div v-if="blogs.length" class="blog-grid">
        <article
          v-for="blog in blogs"
          :key="blog.id"
          class="blog-card surface-card"
          @click="openBlogDetail(blog)"
        >
          <div class="blog-cover-box">
            <img
              v-if="splitImages(blog.images)[0]"
              :src="splitImages(blog.images)[0]"
              :alt="blog.title"
              class="blog-cover"
              @error="(e) => (e.target.style.display = 'none')"
            />
            <div v-else class="blog-cover-placeholder">
              <el-icon><Picture /></el-icon>
            </div>
          </div>

          <div class="blog-body">
            <div class="blog-title">{{ blog.title }}</div>
            <div class="blog-footer">
              <div class="author-info">
                <img
                  v-if="blog.icon"
                  :src="resolveImageUrl(blog.icon)"
                  class="author-avatar"
                  @error="(e) => (e.target.style.display = 'none')"
                />
                <div v-else class="author-avatar-fallback">
                  {{ (blog.name || '友').slice(0, 1) }}
                </div>
                <span class="author-name">{{ blog.name || '点评达人' }}</span>
              </div>
              <button class="like-btn" @click.stop="handleLike(blog)">
                <el-icon><Pointer /></el-icon>
                <span>{{ blog.liked ?? 0 }}</span>
              </button>
            </div>
          </div>
        </article>
      </div>

      <div v-else-if="!loading && !backendOffline" class="empty-feed surface-card">
        <el-empty description="暂无热门探店笔记" :image-size="72" />
      </div>

      <div v-if="blogs.length && hasMoreBlogs" class="load-more-wrap">
        <el-button round plain :loading="loadingMore" @click="loadMoreBlogs">
          加载更多笔记
        </el-button>
      </div>
    </section>

    <!-- 探店笔记详情抽屉 -->
    <el-drawer
      v-model="drawerVisible"
      direction="btt"
      size="82%"
      :title="activeBlog?.title || '探店详情'"
      class="blog-drawer"
    >
      <div v-if="activeBlog" class="drawer-content">
        <div class="drawer-author">
          <img
            v-if="activeBlog.icon"
            :src="resolveImageUrl(activeBlog.icon)"
            class="drawer-avatar"
            @error="(e) => (e.target.style.display = 'none')"
          />
          <div>
            <div class="drawer-author-name">{{ activeBlog.name || '点评达人' }}</div>
            <div class="drawer-time">{{ formatDateTime(activeBlog.createTime) }}</div>
          </div>
          <el-button
            v-if="activeBlog.shopId"
            type="primary"
            size="small"
            round
            class="visit-shop-btn"
            @click="goShopFromBlog(activeBlog.shopId)"
          >
            进店抢券
          </el-button>
        </div>

        <div v-if="splitImages(activeBlog.images).length" class="drawer-images">
          <img
            v-for="(img, idx) in splitImages(activeBlog.images)"
            :key="idx"
            :src="img"
            class="drawer-img"
            @error="(e) => (e.target.style.display = 'none')"
          />
        </div>

        <div class="drawer-text" v-html="sanitizedContent(activeBlog.content)" />

        <div class="drawer-actions">
          <el-button round type="primary" plain @click="handleLike(activeBlog)">
            <el-icon><Pointer /></el-icon>&nbsp;点赞 ({{ activeBlog.liked ?? 0 }})
          </el-button>
          <el-button
            v-if="activeBlog.shopId"
            round
            type="primary"
            @click="goShopFromBlog(activeBlog.shopId)"
          >
            查看关联商户
          </el-button>
        </div>
      </div>
    </el-drawer>
  </div>
</template>

<script setup>
import { onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { getShopTypes } from '@/api/shop'
import { getHotBlogs, likeBlog } from '@/api/blog'
import { getToken } from '@/utils/auth'
import { formatDateTime, resolveImageUrl, splitImages } from '@/utils/format'

const router = useRouter()

const keyword = ref('')
const shopTypes = ref([])
const blogs = ref([])
const blogPage = ref(1)
const hasMoreBlogs = ref(true)
const loading = ref(false)
const loadingTypes = ref(false)
const loadingMore = ref(false)
const backendOffline = ref(false)

const drawerVisible = ref(false)
const activeBlog = ref(null)

async function loadHomeData() {
  loading.value = true
  loadingTypes.value = true
  backendOffline.value = false
  blogPage.value = 1

  const [typesRes, blogsRes] = await Promise.allSettled([
    getShopTypes({ silentNetworkError: true }),
    getHotBlogs(1, { silentNetworkError: true })
  ])

  loadingTypes.value = false
  loading.value = false

  let anyNetworkError = false

  if (typesRes.status === 'fulfilled') {
    shopTypes.value = Array.isArray(typesRes.value?.data) ? typesRes.value.data : []
  } else if (typesRes.reason?.isNetworkError) {
    anyNetworkError = true
  }

  if (blogsRes.status === 'fulfilled') {
    const list = Array.isArray(blogsRes.value?.data) ? blogsRes.value.data : []
    blogs.value = list
    hasMoreBlogs.value = list.length >= 10
  } else if (blogsRes.reason?.isNetworkError) {
    anyNetworkError = true
  }

  backendOffline.value = anyNetworkError
}

async function loadMoreBlogs() {
  if (loadingMore.value) return
  loadingMore.value = true
  try {
    const nextPage = blogPage.value + 1
    const res = await getHotBlogs(nextPage)
    const list = Array.isArray(res?.data) ? res.data : []
    if (list.length) {
      blogs.value.push(...list)
      blogPage.value = nextPage
    }
    hasMoreBlogs.value = list.length >= 10
  } finally {
    loadingMore.value = false
  }
}

async function handleLike(blog) {
  if (!getToken()) {
    ElMessage.warning('请先登录后点赞')
    router.push({ path: '/login', query: { redirect: '/' } })
    return
  }
  await likeBlog(blog.id)
  blog.liked = (blog.liked || 0) + 1
  ElMessage.success('点赞成功')
}

function handleSearch() {
  router.push({
    path: '/shops',
    query: keyword.value.trim() ? { keyword: keyword.value.trim() } : {}
  })
}

function focusSearch() {}

function goShopType(type) {
  router.push({
    path: '/shops',
    query: { typeId: type.id, typeName: type.name }
  })
}

function goPublish() {
  router.push('/blog/publish')
}

function openBlogDetail(blog) {
  activeBlog.value = blog
  drawerVisible.value = true
}

function goShopFromBlog(shopId) {
  drawerVisible.value = false
  router.push(`/shop/${shopId}`)
}

function sanitizedContent(raw) {
  if (!raw) return ''
  return String(raw)
    .replace(/&/g, '&amp;')
    .replace(/</g, '&lt;')
    .replace(/>/g, '&gt;')
    .replace(/&lt;br\s*\/?&gt;/gi, '<br/>')
    .replace(/\n/g, '<br/>')
}

onMounted(() => {
  loadHomeData()
})
</script>

<style scoped>
.hero-header {
  background: var(--brand-gradient);
  padding: 14px 14px 22px;
  border-bottom-left-radius: 22px;
  border-bottom-right-radius: 22px;
  color: #fff;
}

.hero-top-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 12px;
}

.city-pill,
.publish-pill {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  font-size: 12px;
  background: rgba(255, 255, 255, 0.2);
  color: #fff;
  padding: 5px 10px;
  border-radius: 999px;
  border: none;
  cursor: pointer;
}

.brand-title {
  font-size: 17px;
  font-weight: 700;
  letter-spacing: 0.5px;
}

.search-bar {
  display: flex;
  align-items: center;
  gap: 8px;
  background: #fff;
  border-radius: 999px;
  padding: 6px 8px 6px 14px;
  box-shadow: 0 6px 18px rgba(190, 50, 12, 0.16);
}

.search-ico {
  color: var(--text-muted);
  font-size: 16px;
}

.search-bar input {
  flex: 1;
  border: none;
  outline: none;
  font-size: 13px;
  color: var(--text-main);
  background: transparent;
}

.search-go-btn {
  border: none;
  background: var(--brand);
  color: #fff;
  font-size: 12px;
  font-weight: 600;
  padding: 5px 12px;
  border-radius: 999px;
  cursor: pointer;
}

.category-card {
  margin: -10px 14px 12px;
  padding: 14px 10px;
  position: relative;
  z-index: 2;
}

.type-grid {
  display: grid;
  grid-template-columns: repeat(5, 1fr);
  row-gap: 12px;
}

.type-item {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 5px;
  cursor: pointer;
}

.type-icon-wrap {
  width: 40px;
  height: 40px;
  border-radius: 12px;
  background: #fff7f4;
  display: flex;
  align-items: center;
  justify-content: center;
  overflow: hidden;
}

.type-icon-wrap img {
  width: 30px;
  height: 30px;
  object-fit: contain;
}

.type-name {
  font-size: 11px;
  color: var(--text-sub);
  text-align: center;
}

.type-skeleton-grid {
  display: grid;
  grid-template-columns: repeat(5, 1fr);
  row-gap: 12px;
}

.type-skeleton-item {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 6px;
}

.sk-circle {
  width: 38px;
  height: 38px;
  border-radius: 12px;
  background: #f0f2f7;
}

.sk-line {
  width: 34px;
  height: 10px;
  border-radius: 4px;
  background: #f0f2f7;
}

.empty-types-tip {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 8px;
  font-size: 12px;
  color: var(--text-muted);
  padding: 8px 0;
}

.promo-banner {
  margin: 0 14px 14px;
  padding: 14px 16px;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  background: linear-gradient(120deg, #fff5f0 0%, #ffffff 70%);
  cursor: pointer;
}

.promo-tag {
  display: inline-block;
  font-size: 10px;
  font-weight: 700;
  color: var(--brand);
  background: var(--brand-soft);
  padding: 2px 7px;
  border-radius: 6px;
  margin-bottom: 4px;
}

.promo-title {
  font-size: 14px;
  font-weight: 700;
  color: var(--text-main);
}

.promo-sub {
  font-size: 11px;
  color: var(--text-sub);
  margin-top: 2px;
}

.promo-btn {
  flex-shrink: 0;
  display: inline-flex;
  align-items: center;
  gap: 2px;
  font-size: 12px;
  font-weight: 600;
  color: #fff;
  background: var(--brand);
  padding: 7px 12px;
  border-radius: 999px;
}

.feed-section {
  padding: 0 14px;
}

.section-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 10px;
}

.section-title {
  font-size: 16px;
  font-weight: 700;
  color: var(--text-main);
}

.section-link {
  border: none;
  background: transparent;
  color: var(--text-sub);
  font-size: 12px;
  display: inline-flex;
  align-items: center;
  gap: 2px;
  cursor: pointer;
}

.blog-grid {
  display: grid;
  grid-template-columns: repeat(2, 1fr);
  gap: 10px;
}

.blog-card {
  overflow: hidden;
  cursor: pointer;
  display: flex;
  flex-direction: column;
}

.blog-cover-box {
  width: 100%;
  height: 156px;
  background: #f2f4f8;
  overflow: hidden;
}

.blog-cover {
  width: 100%;
  height: 100%;
  object-fit: cover;
  display: block;
}

.blog-cover-placeholder {
  width: 100%;
  height: 100%;
  display: flex;
  align-items: center;
  justify-content: center;
  color: var(--text-muted);
  font-size: 26px;
}

.blog-body {
  padding: 10px;
  display: flex;
  flex-direction: column;
  justify-content: space-between;
  flex: 1;
  gap: 8px;
}

.blog-title {
  font-size: 13px;
  font-weight: 600;
  color: var(--text-main);
  display: -webkit-box;
  -webkit-line-clamp: 2;
  -webkit-box-orient: vertical;
  overflow: hidden;
  line-height: 1.4;
}

.blog-footer {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 6px;
}

.author-info {
  display: flex;
  align-items: center;
  gap: 5px;
  min-width: 0;
}

.author-avatar {
  width: 18px;
  height: 18px;
  border-radius: 50%;
  object-fit: cover;
  flex-shrink: 0;
}

.author-avatar-fallback {
  width: 18px;
  height: 18px;
  border-radius: 50%;
  background: var(--brand-soft);
  color: var(--brand);
  font-size: 10px;
  font-weight: 700;
  display: flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
}

.author-name {
  font-size: 11px;
  color: var(--text-muted);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.like-btn {
  border: none;
  background: #f6f7fb;
  color: var(--text-sub);
  border-radius: 999px;
  padding: 2px 7px;
  font-size: 11px;
  display: inline-flex;
  align-items: center;
  gap: 3px;
  cursor: pointer;
  flex-shrink: 0;
}

.empty-feed {
  padding: 20px 0;
}

.load-more-wrap {
  display: flex;
  justify-content: center;
  margin-top: 14px;
}

.drawer-content {
  display: flex;
  flex-direction: column;
  gap: 14px;
}

.drawer-author {
  display: flex;
  align-items: center;
  gap: 10px;
}

.drawer-avatar {
  width: 38px;
  height: 38px;
  border-radius: 50%;
  object-fit: cover;
}

.drawer-author-name {
  font-size: 14px;
  font-weight: 600;
}

.drawer-time {
  font-size: 11px;
  color: var(--text-muted);
}

.visit-shop-btn {
  margin-left: auto;
}

.drawer-images {
  display: flex;
  gap: 8px;
  overflow-x: auto;
}

.drawer-img {
  width: 150px;
  height: 150px;
  object-fit: cover;
  border-radius: 12px;
  flex-shrink: 0;
}

.drawer-text {
  font-size: 14px;
  color: var(--text-main);
  line-height: 1.7;
  word-break: break-word;
}

.drawer-actions {
  display: flex;
  gap: 10px;
  padding-top: 6px;
}
</style>
