<template>
  <el-dialog
    :model-value="modelValue"
    title="秒杀订单确认与支付"
    width="390px"
    align-center
    :close-on-click-modal="false"
    @update:model-value="emit('update:modelValue', $event)"
    @closed="handleClosed"
  >
    <div class="dialog-body">
      <!-- 1. 轮询中：等待 Kafka 异步消费落库 -->
      <div v-if="phase === 'POLLING'" class="state-box">
        <div class="pulse-ring">
          <el-icon class="is-loading state-icon primary"><Loading /></el-icon>
        </div>
        <div class="state-title">订单排队创建中...</div>
        <div class="state-desc">
          已抢购成功，正在等待异步落库确认（第 {{ pollCount }}/{{ MAX_POLL_COUNT }} 次同步）
        </div>
        <div class="order-id-pill">订单号：{{ orderId }}</div>
      </div>

      <!-- 2. 轮询超时仍未查到 -->
      <div v-else-if="phase === 'POLL_TIMEOUT'" class="state-box">
        <div class="state-circle warning">
          <el-icon><Clock /></el-icon>
        </div>
        <div class="state-title">订单创建较慢，请点击刷新</div>
        <div class="state-desc">
          秒杀请求已接收，异步落库可能存在短暂延迟，请手动刷新查看最新状态
        </div>
        <div class="order-id-pill">订单号：{{ orderId }}</div>
        <el-button
          type="primary"
          round
          class="action-btn"
          :loading="manualRefreshing"
          @click="handleManualRefresh"
        >
          刷新状态
        </el-button>
      </div>

      <!-- 3. 查单出错 -->
      <div v-else-if="phase === 'ERROR'" class="state-box">
        <div class="state-circle danger">
          <el-icon><WarningFilled /></el-icon>
        </div>
        <div class="state-title">查询订单失败</div>
        <div class="state-desc">{{ errorMessage || '请检查网络或登录状态后重试' }}</div>
        <div class="order-id-pill">订单号：{{ orderId }}</div>
        <el-button
          type="primary"
          plain
          round
          class="action-btn"
          :loading="manualRefreshing"
          @click="handleManualRefresh"
        >
          重新查询
        </el-button>
      </div>

      <!-- 4. 已落库：展示订单详情与状态流转 -->
      <div v-else-if="order" class="order-detail-box">
        <div class="status-banner" :class="statusBannerClass">
          <el-icon class="banner-icon">
            <CircleCheckFilled v-if="order.status === 2 || order.status === 3" />
            <CircleCloseFilled v-else-if="order.status === 4 || order.status === 6" />
            <Wallet v-else />
          </el-icon>
          <div>
            <div class="banner-title">{{ statusLabel }}</div>
            <div v-if="order.status === 1 && remainingSeconds > 0" class="banner-sub">
              请在 <strong>{{ formatCountdown(remainingSeconds) }}</strong> 内完成支付，超时自动关单
            </div>
            <div v-else-if="order.status === 1" class="banner-sub">
              订单已超过 15 分钟支付窗口，可能即将被系统关闭
            </div>
            <div v-else-if="order.status === 2" class="banner-sub">
              感谢购买，代金券已锁定至您的账户
            </div>
            <div v-else-if="order.status === 4" class="banner-sub">
              订单已关闭，库存已自动释放
            </div>
          </div>
        </div>

        <div class="info-card">
          <div v-if="voucherSummary?.voucherTitle" class="info-row">
            <span class="info-label">商品名称</span>
            <span class="info-val strong">{{ voucherSummary.voucherTitle }}</span>
          </div>
          <div v-if="voucherSummary?.payValue != null" class="info-row">
            <span class="info-label">应付金额</span>
            <span class="info-val price">￥{{ formatFenToYuan(voucherSummary.payValue) }}</span>
          </div>
          <div class="info-row">
            <span class="info-label">订单编号</span>
            <span class="info-val mono" @click="copyOrderId">
              {{ order.id }}
              <el-icon class="copy-ico"><CopyDocument /></el-icon>
            </span>
          </div>
          <div class="info-row">
            <span class="info-label">下单时间</span>
            <span class="info-val">{{ formatDateTime(order.createTime) }}</span>
          </div>
          <div v-if="order.payTime" class="info-row">
            <span class="info-label">支付时间</span>
            <span class="info-val">{{ formatDateTime(order.payTime) }}</span>
          </div>
        </div>

        <!-- 模拟支付方式（status === 1 时展示） -->
        <div v-if="order.status === 1" class="pay-method-row">
          <span>支付方式</span>
          <span class="pay-method-chip">
            <el-icon><WalletFilled /></el-icon>
            模拟余额支付
          </span>
        </div>

        <div class="footer-actions">
          <el-button
            v-if="order.status === 1"
            type="primary"
            size="large"
            round
            class="action-btn"
            :loading="payLoading"
            :disabled="payLoading"
            @click="handlePay"
          >
            立即支付{{
              voucherSummary?.payValue != null
                ? ` ￥${formatFenToYuan(voucherSummary.payValue)}`
                : ''
            }}
          </el-button>

          <el-button
            v-else
            size="large"
            round
            class="action-btn"
            @click="emit('update:modelValue', false)"
          >
            完成
          </el-button>
        </div>
      </div>
    </div>
  </el-dialog>
</template>

<script setup>
import { computed, onBeforeUnmount, ref, watch } from 'vue'
import { ElMessage } from 'element-plus'
import { payVoucherOrder, queryOrderById } from '@/api/order'
import {
  calcRemainingSeconds,
  formatCountdown,
  formatDateTime,
  formatFenToYuan
} from '@/utils/format'

const POLL_INTERVAL_MS = 500
const MAX_POLL_COUNT = 15

const STATUS_MAP = {
  1: '待支付',
  2: '支付成功',
  3: '已核销',
  4: '已取消',
  5: '退款中',
  6: '已退款'
}

const props = defineProps({
  modelValue: {
    type: Boolean,
    default: false
  },
  orderId: {
    type: String,
    default: ''
  },
  voucherSummary: {
    type: Object,
    default: null
  }
})

const emit = defineEmits(['update:modelValue', 'paid', 'status-updated'])

const phase = ref('POLLING') // POLLING | READY | POLL_TIMEOUT | ERROR
const pollCount = ref(0)
const order = ref(null)
const errorMessage = ref('')
const payLoading = ref(false)
const manualRefreshing = ref(false)
const remainingSeconds = ref(0)

let pollTimer = null
let countdownTimer = null
let activeRunToken = 0

const statusLabel = computed(() => STATUS_MAP[order.value?.status] || '未知状态')

const statusBannerClass = computed(() => {
  const st = order.value?.status
  if (st === 2 || st === 3) return 'success'
  if (st === 4 || st === 6) return 'closed'
  return 'pending'
})

function clearAllTimers() {
  if (pollTimer) {
    clearTimeout(pollTimer)
    pollTimer = null
  }
  if (countdownTimer) {
    clearInterval(countdownTimer)
    countdownTimer = null
  }
}

function startCountdown(createTimeStr) {
  if (countdownTimer) {
    clearInterval(countdownTimer)
    countdownTimer = null
  }
  const update = () => {
    remainingSeconds.value = calcRemainingSeconds(createTimeStr, 15)
    if (remainingSeconds.value <= 0 && countdownTimer) {
      clearInterval(countdownTimer)
      countdownTimer = null
    }
  }
  update()
  countdownTimer = setInterval(update, 1000)
}

function applyFetchedOrder(data) {
  order.value = data
  phase.value = 'READY'
  emit('status-updated', data)
  if (data.status === 1 && data.createTime) {
    startCountdown(data.createTime)
  } else if (countdownTimer) {
    clearInterval(countdownTimer)
    countdownTimer = null
  }
}

async function runPollStep(runToken) {
  if (runToken !== activeRunToken || !props.modelValue || !props.orderId) return

  pollCount.value += 1
  try {
    const res = await queryOrderById(props.orderId, { silentError: true })
    if (runToken !== activeRunToken) return

    if (res?.data) {
      clearAllTimers()
      applyFetchedOrder(res.data)
      return
    }

    if (pollCount.value >= MAX_POLL_COUNT) {
      clearAllTimers()
      phase.value = 'POLL_TIMEOUT'
      return
    }

    pollTimer = setTimeout(() => {
      runPollStep(runToken)
    }, POLL_INTERVAL_MS)
  } catch (err) {
    if (runToken !== activeRunToken) return
    clearAllTimers()
    errorMessage.value = err?.message || '查询订单状态失败'
    phase.value = 'ERROR'
  }
}

function startFlow() {
  clearAllTimers()
  activeRunToken += 1
  const runToken = activeRunToken

  phase.value = 'POLLING'
  pollCount.value = 0
  order.value = null
  errorMessage.value = ''
  payLoading.value = false
  remainingSeconds.value = 0

  runPollStep(runToken)
}

async function refreshSingleOrder() {
  if (!props.orderId) return null
  try {
    const res = await queryOrderById(props.orderId, { silentError: true })
    if (res?.data) {
      applyFetchedOrder(res.data)
      return res.data
    }
    return null
  } catch (err) {
    errorMessage.value = err?.message || '查询订单状态失败'
    phase.value = 'ERROR'
    return null
  }
}

async function handleManualRefresh() {
  if (manualRefreshing.value || !props.orderId) return
  manualRefreshing.value = true
  try {
    const fetched = await refreshSingleOrder()
    if (!fetched && phase.value !== 'ERROR') {
      phase.value = 'POLL_TIMEOUT'
      ElMessage.info('订单仍在异步创建中，请稍后再试')
    }
  } finally {
    manualRefreshing.value = false
  }
}

async function handlePay() {
  if (payLoading.value || !props.orderId) return
  payLoading.value = true
  try {
    const res = await payVoucherOrder(props.orderId)
    ElMessage.success(typeof res?.data === 'string' ? res.data : '支付成功！')
    await refreshSingleOrder()
    emit('paid', order.value)
  } catch {
    // 拦截器已通过 ElMessage.error 展示后端返回的 errorMsg（如乐观锁关单提示）
    // 同步刷新一次最新订单状态，确保 UI 与数据库一致
    await refreshSingleOrder()
  } finally {
    payLoading.value = false
  }
}

async function copyOrderId() {
  const text = String(order.value?.id || props.orderId || '')
  if (!text) return
  try {
    await navigator.clipboard.writeText(text)
    ElMessage.success('订单号已复制')
  } catch {
    ElMessage.info(`订单号：${text}`)
  }
}

function handleClosed() {
  activeRunToken += 1
  clearAllTimers()
}

watch(
  () => [props.modelValue, props.orderId],
  ([visible, id]) => {
    if (visible && id) {
      startFlow()
    } else if (!visible) {
      handleClosed()
    }
  },
  { immediate: true }
)

onBeforeUnmount(() => {
  handleClosed()
})
</script>

<style scoped>
.dialog-body {
  padding: 4px 2px 6px;
}

.state-box {
  display: flex;
  flex-direction: column;
  align-items: center;
  text-align: center;
  padding: 14px 8px 6px;
}

.pulse-ring {
  width: 64px;
  height: 64px;
  border-radius: 50%;
  background: var(--brand-soft);
  display: flex;
  align-items: center;
  justify-content: center;
  margin-bottom: 14px;
}

.state-icon.primary {
  font-size: 30px;
  color: var(--brand);
}

.state-circle {
  width: 58px;
  height: 58px;
  border-radius: 50%;
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 28px;
  margin-bottom: 12px;
}

.state-circle.warning {
  background: #fff7ed;
  color: var(--warning);
}

.state-circle.danger {
  background: #fef2f2;
  color: var(--danger);
}

.state-title {
  font-size: 16px;
  font-weight: 700;
  color: var(--text-main);
  margin-bottom: 6px;
}

.state-desc {
  font-size: 13px;
  color: var(--text-sub);
  margin-bottom: 14px;
  line-height: 1.5;
}

.order-id-pill {
  font-size: 12px;
  color: var(--text-sub);
  background: #f4f6fa;
  padding: 6px 12px;
  border-radius: 999px;
  font-family: ui-monospace, SFMono-Regular, Menlo, monospace;
  margin-bottom: 14px;
}

.status-banner {
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 14px;
  border-radius: 14px;
  margin-bottom: 14px;
}

.status-banner.pending {
  background: #fff5f0;
  color: #c2410c;
}

.status-banner.success {
  background: #ecfdf3;
  color: #15803d;
}

.status-banner.closed {
  background: #f4f5f7;
  color: #6b7280;
}

.banner-icon {
  font-size: 26px;
  flex-shrink: 0;
}

.banner-title {
  font-size: 15px;
  font-weight: 700;
}

.banner-sub {
  font-size: 12px;
  margin-top: 2px;
  opacity: 0.9;
}

.info-card {
  background: #f8f9fc;
  border-radius: 12px;
  padding: 12px 14px;
  display: flex;
  flex-direction: column;
  gap: 10px;
  margin-bottom: 12px;
}

.info-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
  font-size: 13px;
}

.info-label {
  color: var(--text-muted);
  flex-shrink: 0;
}

.info-val {
  color: var(--text-main);
  text-align: right;
  word-break: break-all;
}

.info-val.strong {
  font-weight: 600;
}

.info-val.price {
  color: var(--brand);
  font-size: 16px;
  font-weight: 700;
}

.info-val.mono {
  font-family: ui-monospace, SFMono-Regular, Menlo, monospace;
  font-size: 12px;
  cursor: pointer;
  display: inline-flex;
  align-items: center;
  gap: 4px;
}

.copy-ico {
  color: var(--text-muted);
}

.pay-method-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 10px 14px;
  border-radius: 12px;
  border: 1px solid var(--border-light);
  font-size: 13px;
  color: var(--text-sub);
  margin-bottom: 16px;
}

.pay-method-chip {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  color: var(--text-main);
  font-weight: 600;
}

.footer-actions {
  margin-top: 4px;
}

.action-btn {
  width: 100%;
  font-weight: 600;
}
</style>
