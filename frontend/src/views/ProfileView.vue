<template>
  <div class="profile-page">
    <div class="profile-hero">
      <div v-if="user" class="user-card">
        <img
          v-if="user.icon"
          :src="resolveImageUrl(user.icon)"
          class="avatar"
          @error="(e) => (e.target.style.display = 'none')"
        />
        <div v-else class="avatar-fallback">
          {{ (user.nickName || 'U').slice(0, 1) }}
        </div>
        <div class="user-meta">
          <div class="user-name">{{ user.nickName || '点评用户' }}</div>
          <div class="user-id">ID：{{ user.id }}</div>
          <div v-if="userInfo?.introduce" class="user-bio">{{ userInfo.introduce }}</div>
        </div>
        <button class="logout-btn" @click="handleLogout">退出</button>
      </div>

      <div v-else class="guest-card">
        <div class="avatar-fallback guest">?</div>
        <div class="user-meta">
          <div class="user-name">未登录账号</div>
          <div class="user-id">登录后可参与优惠券秒杀与订单查询</div>
        </div>
        <el-button type="primary" size="small" round @click="goLogin">去登录</el-button>
      </div>
    </div>

    <div class="profile-body">
      <!-- 资料统计 -->
      <section v-if="user" class="stats-card surface-card">
        <div class="stat-item">
          <div class="stat-val">{{ userInfo?.followee ?? 0 }}</div>
          <div class="stat-label">关注</div>
        </div>
        <div class="stat-item">
          <div class="stat-val">{{ userInfo?.fans ?? 0 }}</div>
          <div class="stat-label">粉丝</div>
        </div>
        <div class="stat-item">
          <div class="stat-val">{{ userInfo?.credits ?? 0 }}</div>
          <div class="stat-label">积分</div>
        </div>
        <div class="stat-item">
          <div class="stat-val">{{ userInfo?.city || '杭州' }}</div>
          <div class="stat-label">城市</div>
        </div>
      </section>

      <!-- 快捷服务 -->
      <section class="menu-card surface-card">
        <div class="menu-item" @click="router.push('/orders')">
          <span class="menu-left">
            <el-icon><Tickets /></el-icon>
            我的秒杀订单（实时查单）
          </span>
          <el-icon class="menu-arrow"><ArrowRight /></el-icon>
        </div>
        <div class="menu-item" @click="router.push('/blog/publish')">
          <span class="menu-left">
            <el-icon><EditPen /></el-icon>
            发布探店笔记
          </span>
          <el-icon class="menu-arrow"><ArrowRight /></el-icon>
        </div>
        <div class="menu-item" @click="router.push('/shops')">
          <span class="menu-left">
            <el-icon><Shop /></el-icon>
            浏览全部商户
          </span>
          <el-icon class="menu-arrow"><ArrowRight /></el-icon>
        </div>
      </section>

      <!-- 我的笔记 -->
      <section v-if="user" class="my-blogs-section">
        <div class="section-title">我的探店笔记</div>
        <div v-if="myBlogs.length" class="my-blogs-list">
          <div v-for="b in myBlogs" :key="b.id" class="my-blog-card surface-card">
            <div class="my-blog-title">{{ b.title }}</div>
            <div class="my-blog-meta">
              <span>点赞 {{ b.liked ?? 0 }}</span>
              <span>{{ formatDateTime(b.createTime) }}</span>
            </div>
          </div>
        </div>
        <div v-else class="surface-card empty-box">
          <el-empty description="还没有发布过探店笔记" :image-size="64" />
        </div>
      </section>
    </div>
  </div>
</template>

<script setup>
import { onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { getCurrentUser, getUserInfo } from '@/api/user'
import { getMyBlogs } from '@/api/blog'
import { clearToken, getToken } from '@/utils/auth'
import { formatDateTime, resolveImageUrl } from '@/utils/format'

const router = useRouter()

const user = ref(null)
const userInfo = ref(null)
const myBlogs = ref([])

async function loadProfile() {
  if (!getToken()) {
    user.value = null
    userInfo.value = null
    myBlogs.value = []
    return
  }

  try {
    const meRes = await getCurrentUser({ silentNetworkError: true, silentError: true })
    user.value = meRes?.data || null
    if (user.value?.id) {
      const [infoRes, blogsRes] = await Promise.allSettled([
        getUserInfo(user.value.id, { silentNetworkError: true, silentError: true }),
        getMyBlogs(1, { silentNetworkError: true, silentError: true })
      ])
      if (infoRes.status === 'fulfilled') {
        userInfo.value = infoRes.value?.data || null
      }
      if (blogsRes.status === 'fulfilled') {
        myBlogs.value = Array.isArray(blogsRes.value?.data) ? blogsRes.value.data : []
      }
    }
  } catch {
    user.value = null
  }
}

function goLogin() {
  router.push({ path: '/login', query: { redirect: '/profile' } })
}

function handleLogout() {
  clearToken()
  user.value = null
  userInfo.value = null
  myBlogs.value = []
  ElMessage.success('已退出登录')
}

onMounted(() => {
  loadProfile()
})
</script>

<style scoped>
.profile-hero {
  background: var(--brand-gradient);
  padding: 24px 16px 32px;
  color: #fff;
  border-bottom-left-radius: 22px;
  border-bottom-right-radius: 22px;
}

.user-card,
.guest-card {
  display: flex;
  align-items: center;
  gap: 12px;
}

.avatar,
.avatar-fallback {
  width: 56px;
  height: 56px;
  border-radius: 50%;
  object-fit: cover;
  flex-shrink: 0;
  border: 2px solid rgba(255, 255, 255, 0.5);
}

.avatar-fallback {
  background: rgba(255, 255, 255, 0.25);
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 22px;
  font-weight: 700;
}

.user-meta {
  flex: 1;
  min-width: 0;
}

.user-name {
  font-size: 17px;
  font-weight: 700;
}

.user-id {
  font-size: 12px;
  opacity: 0.88;
  margin-top: 2px;
}

.user-bio {
  font-size: 11px;
  opacity: 0.85;
  margin-top: 3px;
}

.logout-btn {
  border: 1px solid rgba(255, 255, 255, 0.45);
  background: rgba(255, 255, 255, 0.14);
  color: #fff;
  font-size: 12px;
  padding: 5px 12px;
  border-radius: 999px;
  cursor: pointer;
}

.profile-body {
  padding: 0 14px;
  margin-top: -14px;
  display: flex;
  flex-direction: column;
  gap: 12px;
}

.stats-card {
  padding: 14px 8px;
  display: grid;
  grid-template-columns: repeat(4, 1fr);
  text-align: center;
}

.stat-val {
  font-size: 16px;
  font-weight: 700;
  color: var(--text-main);
}

.stat-label {
  font-size: 11px;
  color: var(--text-muted);
  margin-top: 2px;
}

.menu-card {
  overflow: hidden;
}

.menu-item {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 14px 16px;
  cursor: pointer;
  border-bottom: 1px solid var(--border-light);
}

.menu-item:last-child {
  border-bottom: none;
}

.menu-left {
  display: inline-flex;
  align-items: center;
  gap: 10px;
  font-size: 14px;
  font-weight: 500;
}

.menu-arrow {
  color: var(--text-muted);
}

.my-blogs-section {
  display: flex;
  flex-direction: column;
  gap: 10px;
}

.section-title {
  font-size: 15px;
  font-weight: 700;
}

.my-blogs-list {
  display: flex;
  flex-direction: column;
  gap: 8px;
}

.my-blog-card {
  padding: 12px 14px;
}

.my-blog-title {
  font-size: 14px;
  font-weight: 600;
}

.my-blog-meta {
  margin-top: 6px;
  display: flex;
  justify-content: space-between;
  font-size: 11px;
  color: var(--text-muted);
}

.empty-box {
  padding: 12px 0;
}
</style>
