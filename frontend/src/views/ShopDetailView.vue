<template>
  <div class="shop-detail-page">
    <div class="top-nav">
      <button class="top-nav-btn" @click="router.back()">
        <el-icon><ArrowLeft /></el-icon>
      </button>
      <div class="top-nav-title">{{ shop?.name || '商户详情' }}</div>
      <button class="top-nav-btn" @click="router.push('/orders')" title="查看订单">
        <el-icon><Tickets /></el-icon>
      </button>
    </div>

    <div v-if="loading" class="detail-skeleton">
      <el-skeleton :rows="8" animated />
    </div>

    <div v-else-if="backendOffline" class="offline-banner">
      <div class="offline-banner-title">无法加载商户详情</div>
      <div class="offline-banner-desc">请确认后端服务 (127.0.0.1:8081) 已启动</div>
      <el-button type="primary" size="small" round @click="loadDetail">重新加载</el-button>
    </div>

    <template v-else-if="shop">
      <!-- 店铺主图横滑 -->
      <div v-if="shopImages.length" class="gallery-wrap">
        <img
          v-for="(img, idx) in shopImages"
          :key="idx"
          :src="img"
          :alt="shop.name"
          class="gallery-img"
          @error="(e) => (e.target.style.display = 'none')"
        />
      </div>

      <!-- 商户基础信息卡 -->
      <section class="shop-info-card surface-card">
        <div class="shop-title-row">
          <h1 class="shop-title">{{ shop.name }}</h1>
          <span class="score-pill">
            <el-icon><StarFilled /></el-icon>
            {{ formatScore(shop.score) }} 分
          </span>
        </div>

        <div class="shop-stats-row">
          <span v-if="shop.avgPrice">人均 ¥{{ shop.avgPrice }}</span>
          <span>·</span>
          <span>已售 {{ shop.sold ?? 0 }}</span>
          <span>·</span>
          <span>{{ shop.comments ?? 0 }} 条评价</span>
        </div>

        <div class="shop-meta-list">
          <div class="meta-item">
            <el-icon class="meta-ico"><Clock /></el-icon>
            <span>营业时间：{{ shop.openHours || '10:00 - 22:00' }}</span>
          </div>
          <div class="meta-item">
            <el-icon class="meta-ico"><LocationInformation /></el-icon>
            <span>
              <strong v-if="shop.area">{{ shop.area }} · </strong>
              {{ shop.address }}
            </span>
          </div>
        </div>
      </section>

      <!-- 代金券与限时秒杀专区 -->
      <section class="voucher-section">
        <div class="section-header">
          <div class="section-title-wrap">
            <span class="voucher-badge">券</span>
            <span class="section-title">优惠券与限时秒杀</span>
          </div>
          <el-button link type="primary" size="small" @click="loadVouchers">刷新库存</el-button>
        </div>

        <div v-if="vouchers.length" class="voucher-list">
          <div
            v-for="v in vouchers"
            :key="v.id"
            class="voucher-ticket surface-card"
            :class="{ 'is-seckill': v.type === 1 }"
          >
            <div class="ticket-left">
              <div class="ticket-tags">
                <span v-if="v.type === 1" class="tag-seckill">限时秒杀</span>
                <span v-else class="tag-normal">超值代金券</span>
                <span v-if="calcDiscount(v.payValue, v.actualValue)" class="tag-discount">
                  {{ calcDiscount(v.payValue, v.actualValue) }}折
                </span>
              </div>

              <div class="ticket-title">{{ v.title }}</div>
              <div v-if="v.subTitle" class="ticket-subtitle">{{ v.subTitle }}</div>

              <div class="ticket-price-row">
                <span class="pay-price">￥{{ formatFenToYuan(v.payValue) }}</span>
                <span class="actual-price">面值 ￥{{ formatFenToYuan(v.actualValue) }}</span>
              </div>

              <div v-if="v.type === 1" class="ticket-window">
                活动时间：{{ formatVoucherWindow(v.beginTime, v.endTime) }}
              </div>
              <div v-if="v.rules" class="ticket-rules">
                {{ String(v.rules).replace(/\\n/g, ' · ') }}
              </div>
            </div>

            <div class="ticket-divider">
              <span class="notch top" />
              <span class="dashed-line" />
              <span class="notch bottom" />
            </div>

            <div class="ticket-right">
              <template v-if="v.type === 1">
                <el-button
                  type="primary"
                  round
                  size="small"
                  class="grab-btn"
                  :loading="seckillLoadingId === v.id"
                  :disabled="isSeckillDisabled(v)"
                  @click="handleSeckill(v)"
                >
                  {{ seckillButtonText(v) }}
                </el-button>
                <div class="stock-label">
                  剩余 <strong>{{ v.stock ?? 0 }}</strong> 张
                </div>
              </template>
              <template v-else>
                <el-button round size="small" disabled class="grab-btn">到店可用</el-button>
                <div class="stock-label">普通代金券</div>
              </template>
            </div>
          </div>
        </div>

        <div v-else class="empty-vouchers surface-card">
          <el-empty description="该商户暂未上架代金券" :image-size="68" />
        </div>
      </section>
    </template>

    <!-- 异步秒杀 -> 轮询查单 -> 模拟支付 闭环弹窗 -->
    <OrderPayDialog
      v-model="payDialogVisible"
      :order-id="activeOrderId"
      :voucher-summary="activeVoucherSummary"
      @paid="handleOrderPaid"
    />
  </div>
</template>

<script setup>
import { computed, onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { getShopById, getVouchersOfShop } from '@/api/shop'
import { seckillVoucher } from '@/api/order'
import { getToken, saveOrderRef } from '@/utils/auth'
import {
  calcDiscount,
  formatFenToYuan,
  formatScore,
  formatVoucherWindow,
  parseLocalDateTime,
  splitImages
} from '@/utils/format'
import OrderPayDialog from '@/components/OrderPayDialog.vue'

const route = useRoute()
const router = useRouter()

const shopId = computed(() => route.params.id)
const shop = ref(null)
const vouchers = ref([])
const loading = ref(true)
const backendOffline = ref(false)
const seckillLoadingId = ref(null)

const payDialogVisible = ref(false)
const activeOrderId = ref('')
const activeVoucherSummary = ref(null)

const shopImages = computed(() => splitImages(shop.value?.images))

async function loadVouchers() {
  try {
    const res = await getVouchersOfShop(shopId.value, { silentNetworkError: true })
    vouchers.value = Array.isArray(res?.data) ? res.data : []
  } catch {
    // ignore
  }
}

async function loadDetail() {
  loading.value = true
  backendOffline.value = false
  try {
    const [shopRes, voucherRes] = await Promise.all([
      getShopById(shopId.value, { silentNetworkError: true }),
      getVouchersOfShop(shopId.value, { silentNetworkError: true })
    ])
    shop.value = shopRes?.data || null
    vouchers.value = Array.isArray(voucherRes?.data) ? voucherRes.data : []
  } catch (err) {
    if (err?.isNetworkError) {
      backendOffline.value = true
    }
  } finally {
    loading.value = false
  }
}

function isNotBegin(v) {
  const begin = parseLocalDateTime(v.beginTime)
  return begin ? begin.getTime() > Date.now() : false
}

function isEnd(v) {
  const end = parseLocalDateTime(v.endTime)
  return end ? end.getTime() < Date.now() : false
}

function isSeckillDisabled(v) {
  return (
    seckillLoadingId.value === v.id ||
    isNotBegin(v) ||
    isEnd(v) ||
    Number(v.stock ?? 0) < 1
  )
}

function seckillButtonText(v) {
  if (seckillLoadingId.value === v.id) return '抢购中...'
  if (isNotBegin(v)) return '即将开始'
  if (isEnd(v)) return '已结束'
  if (Number(v.stock ?? 0) < 1) return '已抢光'
  return '立即抢购'
}

async function handleSeckill(v) {
  if (!getToken()) {
    ElMessage.warning('请先登录后参与秒杀抢购')
    router.push({ path: '/login', query: { redirect: route.fullPath } })
    return
  }
  if (isNotBegin(v)) {
    ElMessage.warning('优惠券抢购尚未开始！')
    return
  }
  if (isEnd(v)) {
    ElMessage.warning('优惠券抢购已经结束！')
    return
  }
  if (Number(v.stock ?? 0) < 1) {
    ElMessage.warning('库存不足，请刷新再试试！')
    return
  }

  seckillLoadingId.value = v.id
  try {
    const res = await seckillVoucher(v.id)
    const orderId = String(res?.data || '')
    if (!orderId) {
      ElMessage.error('未获取到订单编号，请稍后重试')
      return
    }

    const summary = {
      orderId,
      voucherTitle: v.title,
      payValue: v.payValue,
      actualValue: v.actualValue,
      shopId: shop.value?.id,
      shopName: shop.value?.name
    }
    saveOrderRef(summary)
    activeVoucherSummary.value = summary
    activeOrderId.value = orderId
    payDialogVisible.value = true

    // 同步刷新前端展示库存
    loadVouchers()
  } finally {
    seckillLoadingId.value = null
  }
}

function handleOrderPaid() {
  loadVouchers()
}

onMounted(() => {
  loadDetail()
})
</script>

<style scoped>
.detail-skeleton {
  padding: 16px;
}

.gallery-wrap {
  display: flex;
  gap: 8px;
  padding: 12px 14px 4px;
  overflow-x: auto;
}

.gallery-wrap::-webkit-scrollbar {
  display: none;
}

.gallery-img {
  width: 240px;
  height: 156px;
  border-radius: 14px;
  object-fit: cover;
  flex-shrink: 0;
  background: #eceff5;
}

.shop-info-card {
  margin: 10px 14px 14px;
  padding: 16px;
}

.shop-title-row {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 10px;
}

.shop-title {
  margin: 0;
  font-size: 19px;
  font-weight: 700;
  color: var(--text-main);
  line-height: 1.3;
}

.score-pill {
  flex-shrink: 0;
  display: inline-flex;
  align-items: center;
  gap: 3px;
  background: var(--brand-soft);
  color: var(--brand);
  font-size: 12px;
  font-weight: 700;
  padding: 4px 10px;
  border-radius: 999px;
}

.shop-stats-row {
  margin-top: 8px;
  display: flex;
  align-items: center;
  gap: 6px;
  font-size: 12px;
  color: var(--text-sub);
}

.shop-meta-list {
  margin-top: 12px;
  padding-top: 12px;
  border-top: 1px solid var(--border-light);
  display: flex;
  flex-direction: column;
  gap: 8px;
}

.meta-item {
  display: flex;
  align-items: flex-start;
  gap: 8px;
  font-size: 13px;
  color: var(--text-sub);
}

.meta-ico {
  color: var(--text-muted);
  margin-top: 2px;
  flex-shrink: 0;
}

.voucher-section {
  padding: 0 14px;
}

.section-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 10px;
}

.section-title-wrap {
  display: flex;
  align-items: center;
  gap: 8px;
}

.voucher-badge {
  width: 22px;
  height: 22px;
  border-radius: 6px;
  background: var(--brand);
  color: #fff;
  font-size: 12px;
  font-weight: 700;
  display: inline-flex;
  align-items: center;
  justify-content: center;
}

.section-title {
  font-size: 16px;
  font-weight: 700;
  color: var(--text-main);
}

.voucher-list {
  display: flex;
  flex-direction: column;
  gap: 12px;
}

.voucher-ticket {
  display: flex;
  align-items: stretch;
  padding: 14px;
  position: relative;
  overflow: hidden;
}

.voucher-ticket.is-seckill {
  background: linear-gradient(135deg, #ffffff 0%, #fff8f5 100%);
  border-color: #ffe2d8;
}

.ticket-left {
  flex: 1;
  min-width: 0;
  padding-right: 10px;
}

.ticket-tags {
  display: flex;
  align-items: center;
  gap: 6px;
  margin-bottom: 6px;
}

.tag-seckill {
  font-size: 10px;
  font-weight: 700;
  color: #fff;
  background: var(--brand-gradient);
  padding: 2px 7px;
  border-radius: 6px;
}

.tag-normal {
  font-size: 10px;
  font-weight: 600;
  color: #2563eb;
  background: #eff6ff;
  padding: 2px 7px;
  border-radius: 6px;
}

.tag-discount {
  font-size: 10px;
  font-weight: 700;
  color: var(--brand);
  background: var(--brand-soft);
  padding: 2px 6px;
  border-radius: 6px;
}

.ticket-title {
  font-size: 15px;
  font-weight: 700;
  color: var(--text-main);
}

.ticket-subtitle {
  font-size: 12px;
  color: var(--text-sub);
  margin-top: 2px;
}

.ticket-price-row {
  display: flex;
  align-items: baseline;
  gap: 8px;
  margin-top: 8px;
}

.pay-price {
  font-size: 20px;
  font-weight: 800;
  color: var(--brand);
}

.actual-price {
  font-size: 12px;
  color: var(--text-muted);
  text-decoration: line-through;
}

.ticket-window {
  font-size: 11px;
  color: #c2410c;
  margin-top: 6px;
}

.ticket-rules {
  font-size: 11px;
  color: var(--text-muted);
  margin-top: 4px;
  line-height: 1.4;
}

.ticket-divider {
  width: 16px;
  position: relative;
  display: flex;
  align-items: center;
  justify-content: center;
}

.dashed-line {
  height: 100%;
  border-left: 1px dashed #e3e7ef;
}

.notch {
  position: absolute;
  width: 14px;
  height: 14px;
  border-radius: 50%;
  background: var(--bg-page);
  left: 1px;
}

.notch.top {
  top: -21px;
}

.notch.bottom {
  bottom: -21px;
}

.ticket-right {
  width: 94px;
  flex-shrink: 0;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 8px;
  padding-left: 6px;
}

.grab-btn {
  width: 100%;
  font-weight: 600;
}

.stock-label {
  font-size: 11px;
  color: var(--text-sub);
}

.stock-label strong {
  color: var(--brand);
}

.empty-vouchers {
  padding: 20px 0;
}
</style>
