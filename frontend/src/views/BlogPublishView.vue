<template>
  <div class="publish-page">
    <div class="top-nav">
      <button class="top-nav-btn" @click="router.back()">
        <el-icon><ArrowLeft /></el-icon>
      </button>
      <div class="top-nav-title">发布探店笔记</div>
      <div style="width: 34px" />
    </div>

    <div class="form-wrap">
      <div class="form-card surface-card">
        <el-form label-position="top" @submit.prevent>
          <el-form-item label="关联商户" required>
            <el-select
              v-model="form.shopId"
              filterable
              remote
              reserve-keyword
              placeholder="输入店名搜索并选择商户"
              :remote-method="searchShops"
              :loading="searchingShop"
              style="width: 100%"
            >
              <el-option
                v-for="s in shopOptions"
                :key="s.id"
                :label="`${s.name}${s.area ? ' · ' + s.area : ''}`"
                :value="s.id"
              />
            </el-select>
          </el-form-item>

          <el-form-item label="笔记标题" required>
            <el-input
              v-model="form.title"
              placeholder="分享你的探店标题，例如：周末宝藏茶餐厅打卡"
              maxlength="80"
              show-word-limit
            />
          </el-form-item>

          <el-form-item label="图片地址（多个用英文逗号隔开）" required>
            <el-input
              v-model="form.images"
              placeholder="例如：/imgs/blogs/blog1.jpg"
            />
            <div class="quick-img-tips">
              <span>示例本地图：</span>
              <button
                type="button"
                class="tip-chip"
                @click="form.images = '/imgs/blogs/blog1.jpg'"
              >
                /imgs/blogs/blog1.jpg
              </button>
            </div>
          </el-form-item>

          <el-form-item label="探店体验" required>
            <el-input
              v-model="form.content"
              type="textarea"
              :rows="5"
              placeholder="写下菜品推荐、环境感受或人均消费..."
              maxlength="1000"
              show-word-limit
            />
          </el-form-item>

          <el-button
            type="primary"
            size="large"
            round
            class="submit-btn"
            :loading="submitting"
            @click="handleSubmit"
          >
            发布笔记
          </el-button>
        </el-form>
      </div>
    </div>
  </div>
</template>

<script setup>
import { onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { getShopsByName } from '@/api/shop'
import { createBlog } from '@/api/blog'

const router = useRouter()

const form = reactive({
  shopId: null,
  title: '',
  images: '/imgs/blogs/blog1.jpg',
  content: ''
})

const shopOptions = ref([])
const searchingShop = ref(false)
const submitting = ref(false)

async function searchShops(query = '') {
  searchingShop.value = true
  try {
    const res = await getShopsByName(query, 1, { silentNetworkError: true })
    shopOptions.value = Array.isArray(res?.data) ? res.data : []
  } catch {
    shopOptions.value = []
  } finally {
    searchingShop.value = false
  }
}

async function handleSubmit() {
  if (!form.shopId) {
    ElMessage.warning('请选择关联商户')
    return
  }
  if (!form.title.trim()) {
    ElMessage.warning('请输入笔记标题')
    return
  }
  if (!form.images.trim()) {
    ElMessage.warning('请填写至少一张图片地址')
    return
  }
  if (!form.content.trim()) {
    ElMessage.warning('请输入探店体验内容')
    return
  }

  submitting.value = true
  try {
    await createBlog({
      shopId: form.shopId,
      title: form.title.trim(),
      images: form.images.trim(),
      content: form.content.trim()
    })
    ElMessage.success('发布成功！')
    router.replace('/')
  } finally {
    submitting.value = false
  }
}

onMounted(() => {
  searchShops('')
})
</script>

<style scoped>
.form-wrap {
  padding: 14px;
}

.form-card {
  padding: 16px;
}

.quick-img-tips {
  margin-top: 6px;
  font-size: 11px;
  color: var(--text-muted);
  display: flex;
  align-items: center;
  gap: 6px;
}

.tip-chip {
  border: none;
  background: #f3f5fa;
  color: var(--text-sub);
  font-size: 11px;
  padding: 2px 8px;
  border-radius: 6px;
  cursor: pointer;
}

.submit-btn {
  width: 100%;
  margin-top: 6px;
  font-weight: 600;
}
</style>
