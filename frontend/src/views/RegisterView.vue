<script setup>
import { computed, onBeforeUnmount, ref } from 'vue'
import { useRouter } from 'vue-router'
import AuthShell from '../components/AuthShell.vue'
import { preUploadAvatar, register, sendCode } from '../api/user'
import { toast } from '../composables/useToast'

const router = useRouter()

const form = ref({
  username: '',
  nickname: '',
  password: '',
  confirm: '',
  email: '',
  code: '',
  avatar: ''
})

const submitting = ref(false)
const error = ref('')
const sending = ref(false)
const countdown = ref(0)
const uploadIng = ref(false)
const avatarInput = ref(null)
let timer = null

const emailValid = computed(() => /^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(form.value.email.trim()))

function startCountdown() {
  countdown.value = 60
  window.clearInterval(timer)
  timer = window.setInterval(() => {
    countdown.value -= 1
    if (countdown.value <= 0) window.clearInterval(timer)
  }, 1000)
}

async function handleSendCode() {
  if (!emailValid.value) {
    error.value = '先填写一个有效的邮箱'
    return
  }
  error.value = ''
  sending.value = true
  try {
    await sendCode(form.value.email.trim())
    startCountdown()
    toast('验证码已发送，5 分钟内有效', 'success')
  } catch (err) {
    error.value = err.message
  } finally {
    sending.value = false
  }
}

async function handleAvatar(event) {
  const file = event.target.files?.[0]
  if (!file) return
  uploadIng.value = true
  try {
    form.value.avatar = await preUploadAvatar(file)
    toast('头像已上传', 'success')
  } catch (err) {
    error.value = err.message
  } finally {
    uploadIng.value = false
    event.target.value = ''
  }
}

async function submit() {
  error.value = ''
  const data = form.value
  if (!data.username.trim() || data.username.trim().length < 2) {
    error.value = '用户名至少 2 个字符'
    return
  }
  if (!data.nickname.trim()) {
    error.value = '请填写昵称'
    return
  }
  if (data.password.length < 6 || data.password.length > 20) {
    error.value = '密码长度需在 6–20 位之间'
    return
  }
  if (data.password !== data.confirm) {
    error.value = '两次输入的密码不一致'
    return
  }
  if (!emailValid.value) {
    error.value = '请填写有效的邮箱'
    return
  }
  if (!/^\d{6}$/.test(data.code.trim())) {
    error.value = '验证码为 6 位数字'
    return
  }

  submitting.value = true
  try {
    const payload = {
      username: data.username.trim(),
      nickname: data.nickname.trim(),
      password: data.password,
      email: data.email.trim(),
      code: data.code.trim()
    }
    if (data.avatar) payload.avatar = data.avatar
    await register(payload)
    toast('注册成功，请登录', 'success')
    router.push({ name: 'login', query: { username: payload.username } })
  } catch (err) {
    error.value = err.message
  } finally {
    submitting.value = false
  }
}

onBeforeUnmount(() => window.clearInterval(timer))
</script>

<template>
  <AuthShell kicker="新規登録" title="注册" subtitle="填写账号信息，验证邮箱后即可登录">
    <form class="auth-form" @submit.prevent="submit">
      <div class="avatar-row">
        <span class="avatar-row__preview">
          <img v-if="form.avatar" :src="form.avatar" alt="头像预览" />
          <span v-else>{{ (form.nickname || '漫').slice(0, 1) }}</span>
        </span>
        <div class="avatar-row__body">
          <strong>头像</strong>
          <p>可选，支持 jpg / png / webp，10MB 以内</p>
        </div>
        <button type="button" class="btn btn--ghost btn--sm" :disabled="uploadIng" @click="avatarInput?.click()">
          {{ uploadIng ? '上传中…' : '选择图片' }}
        </button>
        <input ref="avatarInput" type="file" accept="image/jpeg,image/png,image/webp" class="sr-only" @change="handleAvatar" />
      </div>

      <div class="form-grid">
        <label class="field">
          <span>用户名</span>
          <input v-model="form.username" class="input" type="text" autocomplete="username" placeholder="2–20 字符" />
        </label>
        <label class="field">
          <span>昵称</span>
          <input v-model="form.nickname" class="input" type="text" maxlength="20" placeholder="展示给其他读者" />
        </label>
        <label class="field">
          <span>密码</span>
          <input v-model="form.password" class="input" type="password" autocomplete="new-password" placeholder="6–20 位" />
        </label>
        <label class="field">
          <span>确认密码</span>
          <input v-model="form.confirm" class="input" type="password" autocomplete="new-password" placeholder="再输入一次" />
        </label>
      </div>

      <label class="field">
        <span>邮箱</span>
        <input v-model="form.email" class="input" type="email" autocomplete="email" placeholder="用于接收验证码" />
      </label>

      <div class="code-row">
        <label class="field">
          <span>邮箱验证码</span>
          <input v-model="form.code" class="input" type="text" inputmode="numeric" maxlength="6" placeholder="6 位数字" />
        </label>
        <button type="button" class="btn btn--ghost code-row__btn" :disabled="sending || countdown > 0" @click="handleSendCode">
          {{ countdown > 0 ? `${countdown}s 后重发` : sending ? '发送中…' : '发送验证码' }}
        </button>
      </div>

      <p v-if="error" class="error-text">{{ error }}</p>

      <button class="btn btn--primary btn--block" type="submit" :disabled="submitting">
        {{ submitting ? '注册中…' : '创建账号' }}
      </button>

      <p class="auth-switch">
        已经有账号？
        <RouterLink to="/login">直接登录</RouterLink>
      </p>
    </form>
  </AuthShell>
</template>

<style scoped>
.auth-form {
  display: flex;
  flex-direction: column;
  gap: 14px;
}

.avatar-row {
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 10px 12px;
  border: 1px solid var(--line);
  border-radius: 14px;
  background: rgba(247, 242, 255, 0.55);
}

.avatar-row__preview {
  display: grid;
  place-items: center;
  width: 42px;
  height: 42px;
  flex: none;
  border-radius: 50%;
  overflow: hidden;
  background: linear-gradient(140deg, var(--violet), var(--pink));
  color: #fff;
  font-family: var(--font-display);
  font-size: 17px;
  font-weight: 700;
}

.avatar-row__preview img {
  width: 100%;
  height: 100%;
  object-fit: cover;
}

.avatar-row__body {
  min-width: 0;
}

.avatar-row__body strong {
  font-size: 12.5px;
}

.avatar-row__body p {
  font-size: 10.5px;
  color: var(--muted);
}

.avatar-row .btn {
  margin-left: auto;
}

.form-grid {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 12px;
}

.code-row {
  display: flex;
  align-items: flex-end;
  gap: 10px;
}

.code-row .field {
  flex: 1;
}

.code-row__btn {
  min-height: 44px;
  margin-bottom: 0;
}

.auth-switch {
  text-align: center;
  font-size: 12.5px;
  color: var(--muted);
}

.auth-switch a {
  color: var(--violet-deep);
  font-weight: 600;
}

@media (max-width: 520px) {
  .form-grid {
    grid-template-columns: 1fr;
  }

  .avatar-row {
    flex-wrap: wrap;
  }

  .avatar-row .btn {
    margin-left: 54px;
  }
}
</style>
