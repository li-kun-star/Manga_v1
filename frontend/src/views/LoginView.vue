<script setup>
import { onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import AuthShell from '../components/AuthShell.vue'
import { useAuthStore } from '../stores/auth'
import { toast } from '../composables/useToast'

const route = useRoute()
const router = useRouter()
const auth = useAuthStore()

const username = ref('')
const password = ref('')
const submitting = ref(false)
const error = ref('')

async function submit() {
  error.value = ''
  if (!username.value.trim() || !password.value) {
    error.value = '请输入用户名和密码'
    return
  }
  submitting.value = true
  try {
    const user = await auth.login({ username: username.value.trim(), password: password.value })
    toast(`欢迎回来，${user.nickname || user.username}`, 'success')
    const redirect = route.query.redirect
    router.replace(typeof redirect === 'string' && redirect.startsWith('/') ? redirect : '/home')
  } catch (err) {
    error.value = err.message
  } finally {
    submitting.value = false
  }
}

onMounted(() => {
  if (typeof route.query.username === 'string') username.value = route.query.username
})
</script>

<template>
  <AuthShell kicker="ログイン" title="登录" subtitle="使用注册时的用户名与密码">
    <form class="auth-form" @submit.prevent="submit">
      <label class="field">
        <span>用户名</span>
        <input v-model="username" class="input" type="text" autocomplete="username" placeholder="输入用户名" />
      </label>

      <label class="field">
        <span>密码</span>
        <input v-model="password" class="input" type="password" autocomplete="current-password" placeholder="输入密码" />
      </label>

      <p v-if="error" class="error-text">{{ error }}</p>

      <button class="btn btn--primary btn--block" type="submit" :disabled="submitting">
        {{ submitting ? '登录中…' : '登录' }}
      </button>

      <p class="auth-switch">
        还没有账号？
        <RouterLink to="/register">注册一个</RouterLink>
      </p>
    </form>
  </AuthShell>
</template>

<style scoped>
.auth-form {
  display: flex;
  flex-direction: column;
  gap: 16px;
}

.auth-form .btn {
  margin-top: 6px;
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

</style>
