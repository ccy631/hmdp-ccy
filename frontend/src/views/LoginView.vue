<template>
  <div class="login-page">
    <div class="top-nav">
      <button class="top-nav-btn" @click="router.back()">
        <el-icon><ArrowLeft /></el-icon>
      </button>
      <div class="top-nav-title">手机验证码登录</div>
      <div style="width: 34px" />
    </div>

    <div class="login-wrap">
      <div class="brand-hero">
        <div class="brand-logo">点</div>
        <h1 class="brand-heading">欢迎来到黑马点评</h1>
        <p class="brand-sub">登录后即可参与优惠券秒杀与订单实时支付</p>
      </div>

      <div class="login-card surface-card">
        <el-form label-position="top" @submit.prevent>
          <el-form-item label="手机号">
            <el-input
              v-model="phone"
              size="large"
              maxlength="11"
              placeholder="请输入11位手机号码"
              clearable
            />
          </el-form-item>

          <el-form-item label="短信验证码">
            <div class="code-row">
              <el-input
                v-model="code"
                size="large"
                maxlength="6"
                placeholder="请输入6位验证码"
                @keyup.enter="handleLogin"
              />
              <el-button
                size="large"
                plain
                type="primary"
                :disabled="countdown > 0 || sendingCode"
                :loading="sendingCode"
                @click="handleSendCode"
              >
                {{ countdown > 0 ? `${countdown}s` : '获取验证码' }}
              </el-button>
            </div>
          </el-form-item>

          <el-button
            type="primary"
            size="large"
            round
            class="login-btn"
            :loading="loggingIn"
            @click="handleLogin"
          >
            登录 / 注册
          </el-button>
        </el-form>

        <div class="login-tip">
          提示：验证码由后端生成并在 Spring Boot 控制台日志中打印。
        </div>
      </div>
    </div>
  </div>
</template>

<script setup>
import { onBeforeUnmount, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { loginByCode, sendCode } from '@/api/user'
import { setToken } from '@/utils/auth'

const route = useRoute()
const router = useRouter()

const phone = ref('')
const code = ref('')
const sendingCode = ref(false)
const loggingIn = ref(false)
const countdown = ref(0)

let timer = null

function startCountdown() {
  countdown.value = 60
  if (timer) clearInterval(timer)
  timer = setInterval(() => {
    countdown.value -= 1
    if (countdown.value <= 0) {
      clearInterval(timer)
      timer = null
    }
  }, 1000)
}

async function handleSendCode() {
  const p = phone.value.trim()
  if (!/^1[3-9]\d{9}$/.test(p)) {
    ElMessage.warning('请输入正确的11位手机号')
    return
  }
  sendingCode.value = true
  try {
    await sendCode(p)
    ElMessage.success('验证码已发送，请查看后端控制台日志')
    startCountdown()
  } finally {
    sendingCode.value = false
  }
}

async function handleLogin() {
  const p = phone.value.trim()
  const c = code.value.trim()
  if (!/^1[3-9]\d{9}$/.test(p)) {
    ElMessage.warning('请输入正确的11位手机号')
    return
  }
  if (!c) {
    ElMessage.warning('请输入验证码')
    return
  }

  loggingIn.value = true
  try {
    const res = await loginByCode({ phone: p, code: c })
    const token = res?.data
    if (!token) {
      ElMessage.error('登录响应缺少 token')
      return
    }
    setToken(String(token))
    ElMessage.success('登录成功')
    const redirect = typeof route.query.redirect === 'string' ? route.query.redirect : '/'
    router.replace(redirect)
  } finally {
    loggingIn.value = false
  }
}

onBeforeUnmount(() => {
  if (timer) {
    clearInterval(timer)
    timer = null
  }
})
</script>

<style scoped>
.login-wrap {
  padding: 26px 16px;
}

.brand-hero {
  text-align: center;
  margin-bottom: 22px;
}

.brand-logo {
  width: 54px;
  height: 54px;
  border-radius: 16px;
  margin: 0 auto 12px;
  background: var(--brand-gradient);
  color: #fff;
  font-size: 24px;
  font-weight: 800;
  display: flex;
  align-items: center;
  justify-content: center;
  box-shadow: 0 8px 20px rgba(255, 90, 44, 0.25);
}

.brand-heading {
  margin: 0;
  font-size: 20px;
  font-weight: 700;
}

.brand-sub {
  margin: 6px 0 0;
  font-size: 12px;
  color: var(--text-sub);
}

.login-card {
  padding: 18px 16px;
}

.code-row {
  display: flex;
  gap: 8px;
  width: 100%;
}

.login-btn {
  width: 100%;
  margin-top: 8px;
  font-weight: 600;
}

.login-tip {
  margin-top: 14px;
  font-size: 11px;
  color: var(--text-muted);
  text-align: center;
}
</style>
