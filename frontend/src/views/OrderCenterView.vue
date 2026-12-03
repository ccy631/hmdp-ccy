<template>
  <div class="orders-page">
    <div class="top-nav">
      <div style="width: 34px" />
      <div class="top-nav-title">秒杀订单中心</div>
      <div style="width: 34px" />
    </div>

    <div class="content-wrap">
      <!-- 按订单 ID 实时查单卡片 -->
      <section class="lookup-card surface-card">
        <div class="lookup-title">订单状态实时查询与支付</div>
        <div class="lookup-desc">
          输入秒杀返回的 64 位订单号，实时调用 <code>GET /api/voucher-order/{id}</code> 获取落库状态
        </div>

        <div class="lookup-form">
          <el-input
            v-model="manualOrderId"
            placeholder="请输入或粘贴订单号（orderId）"
            clearable
            @keyup.enter="openManualOrder"
          />
          <el-button type="primary" round @click="openManualOrder">查单 / 支付</el-button>
        </div>
      </section>

      <!-- 本机最近抢购的订单号记录 -->
      <section class="history-section">
        <div class="section-head">
          <span class="section-title">近期秒杀记录</span>
          <span class="section-tip">状态以点击后实时查单为准</span>
        </div>

        <div v-if="orderRefs.length" class="history-list">
          <div
            v-for="item in orderRefs"
            :key="item.orderId"
            class="history-card surface-card"
          >
            <div class="history-main">
              <div class="history-title">{{ item.voucherTitle }}</div>
              <div v-if="item.shopName" class="history-shop">{{ item.shopName }}</div>
              <div class="history-id">订单号：{{ item.orderId }}</div>
              <div class="history-time">抢购时间：{{ formatSavedAt(item.savedAt) }}</div>
            </div>

            <div class="history-side">
              <div v-if="item.payValue != null" class="history-price">
                ￥{{ formatFenToYuan(item.payValue) }}
              </div>
              <el-button
                type="primary"
                plain
                size="small"
                round
                @click="openOrderDialog(item)"
              >
                查状态 / 支付
              </el-button>
              <button class="remove-link" @click="handleRemoveRef(item.orderId)">移除</button>
            </div>
          </div>
        </div>

        <div v-else class="empty-card surface-card">
          <el-empty description="暂无本地抢购记录，去商户详情页体验秒杀吧" :image-size="72">
            <el-button type="primary" round @click="router.push('/shops')">去逛商户</el-button>
          </el-empty>
        </div>
      </section>
    </div>

    <OrderPayDialog
      v-model="dialogVisible"
      :order-id="activeOrderId"
      :voucher-summary="activeSummary"
    />
  </div>
</template>

<script setup>
import { onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { getSavedOrderRefs, getToken, removeOrderRef } from '@/utils/auth'
import { formatFenToYuan } from '@/utils/format'
import OrderPayDialog from '@/components/OrderPayDialog.vue'

const router = useRouter()

const manualOrderId = ref('')
const orderRefs = ref([])
const dialogVisible = ref(false)
const activeOrderId = ref('')
const activeSummary = ref(null)

function refreshRefs() {
  orderRefs.value = getSavedOrderRefs()
}

function ensureLoggedIn() {
  if (!getToken()) {
    ElMessage.warning('查询订单需要登录，请先登录')
    router.push({ path: '/login', query: { redirect: '/orders' } })
    return false
  }
  return true
}

function openManualOrder() {
  const id = manualOrderId.value.trim()
  if (!id) {
    ElMessage.warning('请输入订单号')
    return
  }
  if (!ensureLoggedIn()) return
  const matched = orderRefs.value.find((o) => String(o.orderId) === id)
  activeSummary.value = matched || null
  activeOrderId.value = id
  dialogVisible.value = true
}

function openOrderDialog(item) {
  if (!ensureLoggedIn()) return
  activeSummary.value = item
  activeOrderId.value = String(item.orderId)
  dialogVisible.value = true
}

function handleRemoveRef(orderId) {
  removeOrderRef(orderId)
  refreshRefs()
}

function formatSavedAt(ts) {
  if (!ts) return '-'
  const d = new Date(ts)
  const pad = (n) => String(n).padStart(2, '0')
  return `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())} ${pad(d.getHours())}:${pad(d.getMinutes())}:${pad(d.getSeconds())}`
}

onMounted(() => {
  refreshRefs()
})
</script>

<style scoped>
.content-wrap {
  padding: 14px;
  display: flex;
  flex-direction: column;
  gap: 16px;
}

.lookup-card {
  padding: 16px;
}

.lookup-title {
  font-size: 16px;
  font-weight: 700;
  color: var(--text-main);
}

.lookup-desc {
  font-size: 12px;
  color: var(--text-sub);
  margin: 6px 0 12px;
  line-height: 1.5;
}

.lookup-desc code {
  background: #f3f5fa;
  padding: 1px 5px;
  border-radius: 4px;
  font-family: ui-monospace, SFMono-Regular, Menlo, monospace;
}

.lookup-form {
  display: flex;
  gap: 8px;
}

.section-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 10px;
}

.section-title {
  font-size: 15px;
  font-weight: 700;
}

.section-tip {
  font-size: 11px;
  color: var(--text-muted);
}

.history-list {
  display: flex;
  flex-direction: column;
  gap: 10px;
}

.history-card {
  padding: 14px;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
}

.history-main {
  flex: 1;
  min-width: 0;
}

.history-title {
  font-size: 14px;
  font-weight: 700;
  color: var(--text-main);
}

.history-shop {
  font-size: 12px;
  color: var(--text-sub);
  margin-top: 2px;
}

.history-id {
  font-size: 11px;
  color: var(--text-muted);
  font-family: ui-monospace, SFMono-Regular, Menlo, monospace;
  margin-top: 4px;
  word-break: break-all;
}

.history-time {
  font-size: 11px;
  color: var(--text-muted);
  margin-top: 2px;
}

.history-side {
  display: flex;
  flex-direction: column;
  align-items: flex-end;
  gap: 6px;
  flex-shrink: 0;
}

.history-price {
  font-size: 15px;
  font-weight: 700;
  color: var(--brand);
}

.remove-link {
  border: none;
  background: transparent;
  color: var(--text-muted);
  font-size: 11px;
  cursor: pointer;
}

.empty-card {
  padding: 16px 0;
}
</style>
