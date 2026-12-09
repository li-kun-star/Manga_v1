<script setup>
import { computed, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { useAuthStore } from '../stores/auth'
import { updateMe, uploadAvatar } from '../api/user'
import { chapterLabel } from '../utils/comicAssets'
import { toast } from '../composables/useToast'

const auth = useAuthStore()
const router = useRouter()

const nickname = ref(auth.user?.nickname || '')
const email = ref(auth.user?.email || '')
const saving = ref(false)
const uploading = ref(false)
const avatarInput = ref(null)
const history = ref([])

const user = computed(() => auth.user || {})
const initial = computed(() => (user.value.nickname || user.value.username || '漫').slice(0, 1))
const created = computed(() => (user.value.createTime ? String(user.value.createTime).replace('T', ' ').slice(0, 16) : '—'))

function loadHistory() {
  const rows = []
  for (let index = 0; index < localStorage.length; index += 1) {
    const key = localStorage.key(index)
    if (!key?.startsWith('manga:progress:')) continue
    try {
      const value = JSON.parse(localStorage.getItem(key))
      if (value?.comicId && value?.epNo) rows.push(value)
    } catch {
      /* 忽略损坏的记录 */
    }
  }
  history.value = rows.sort((a, b) => (b.at || 0) - (a.at || 0))
}

function removeHistory(item) {
  localStorage.removeItem(`manga:progress:${item.comicId}`)
  loadHistory()
}

async function save() {
  if (!nickname.value.trim()) {
    toast('昵称不能为空', 'error')
    return
  }
  saving.value = true
  try {
    await updateMe({ nickname: nickname.value.trim(), email: email.value.trim() || undefined })
    auth.patchUser({ nickname: nickname.value.trim(), email: email.value.trim() })
    toast('资料已更新', 'success')
  } catch (err) {
    toast(err.message, 'error')
  } finally {
    saving.value = false
  }
}

async function handleAvatar(event) {
  const file = event.target.files?.[0]
  if (!file) return
  uploading.value = true
  try {
    const url = await uploadAvatar(file)
    auth.patchUser({ avatar: url })
    toast('头像已更新', 'success')
  } catch (err) {
    toast(err.message, 'error')
  } finally {
    uploading.value = false
    event.target.value = ''
  }
}

async function handleLogout() {
  await auth.logout()
  toast('已退出登录', 'success')
  router.push({ name: 'home' })
}

onMounted(loadHistory)
</script>

<template>
  <div class="profile container">
    <header class="profile__head">
      <h1>个人中心</h1>
      <p>账号资料与阅读记录</p>
    </header>

    <div class="profile__grid">
      <aside class="id-card">
        <div class="id-card__avatar">
          <img v-if="user.avatar" :src="user.avatar" :alt="`${user.nickname} 的头像`" />
          <span v-else>{{ initial }}</span>
          <button type="button" class="id-card__camera" :disabled="uploading" @click="avatarInput?.click()">
            {{ uploading ? '···' : '更换' }}
          </button>
          <input ref="avatarInput" type="file" accept="image/jpeg,image/png,image/webp" class="sr-only" @change="handleAvatar" />
        </div>

        <h2>{{ user.nickname || user.username }}</h2>
        <p class="id-card__handle">@{{ user.username }}</p>

        <div class="id-card__tags">
          <span class="chip" :class="{ 'chip--gold': auth.isAdmin }">{{ auth.isAdmin ? '管理员' : '普通读者' }}</span>
          <span class="chip" :class="user.status === 1 ? 'chip--pink' : ''">{{ user.status === 1 ? '账号正常' : '账号禁用' }}</span>
        </div>

        <dl class="id-card__meta">
          <div><dt>用户 ID</dt><dd>NO.{{ String(user.id || 0).padStart(4, '0') }}</dd></div>
          <div><dt>邮箱</dt><dd>{{ user.email || '未填写' }}</dd></div>
          <div><dt>加入时间</dt><dd>{{ created }}</dd></div>
        </dl>

        <div class="id-card__actions">
          <RouterLink v-if="auth.isAdmin" to="/admin" class="btn btn--primary btn--sm">进入管理台</RouterLink>
          <button type="button" class="btn btn--ghost btn--sm" @click="handleLogout">退出登录</button>
        </div>
      </aside>

      <div class="profile__main">
        <section class="panel">
          <header class="panel__head">
            <div>
              <h2>编辑资料</h2>
              <p>昵称与邮箱会更新到数据库。</p>
            </div>
          </header>

          <form class="profile-form" @submit.prevent="save">
            <label class="field">
              <span>昵称</span>
              <input v-model="nickname" class="input" type="text" maxlength="20" placeholder="最多 20 个字符" />
            </label>
            <label class="field">
              <span>邮箱</span>
              <input v-model="email" class="input" type="email" placeholder="用于接收通知" />
            </label>
            <div class="profile-form__actions">
              <button type="submit" class="btn btn--primary" :disabled="saving">{{ saving ? '保存中…' : '保存修改' }}</button>
              <span class="hint">角色与状态由管理员维护，读者不可自行修改。</span>
            </div>
          </form>
        </section>

        <section class="panel">
          <header class="panel__head">
            <div>
              <h2>阅读记录</h2>
              <p>进度保存在当前浏览器。</p>
            </div>
            <span class="panel__count">{{ history.length }} 条</span>
          </header>

          <div v-if="history.length" class="history">
            <RouterLink
              v-for="item in history"
              :key="item.comicId"
              :to="`/read/${item.comicId}/${item.epNo}`"
              class="history__row"
            >
              <span class="history__no">{{ String(item.comicId).padStart(2, '0') }}</span>
              <span class="history__body">
                <strong>{{ item.title || `漫画 ${item.comicId}` }}</strong>
                <small>{{ chapterLabel(item.epNo) }} · 第 {{ item.page }} 页</small>
              </span>
              <span class="history__time">{{ item.at ? new Date(item.at).toLocaleDateString('zh-CN') : '' }}</span>
              <button type="button" class="history__remove" aria-label="删除这条记录" @click.prevent.stop="removeHistory(item)">×</button>
            </RouterLink>
          </div>

          <div v-else class="state" style="padding: 40px 20px">
            <span class="state__mark">✦</span>
            <h3>还没有阅读记录</h3>
            <p>打开任意一话，进度会自动记录在这里。</p>
            <RouterLink to="/comics" class="btn btn--ghost btn--sm">去漫画库</RouterLink>
          </div>
        </section>
      </div>
    </div>
  </div>
</template>

<style scoped>
.profile {
  padding-top: 30px;
}

.profile__head {
  padding-bottom: 14px;
  border-bottom: 2px solid var(--ink);
}

.profile__head h1 {
  font-family: var(--font-display);
  font-size: 34px;
  font-weight: 900;
  letter-spacing: 0.03em;
  color: var(--ink);
}

.profile__head p:last-child {
  margin-top: 4px;
  font-size: 12px;
  color: var(--muted);
}

.profile__grid {
  display: grid;
  grid-template-columns: 300px minmax(0, 1fr);
  gap: 22px;
  padding-top: 22px;
  align-items: start;
}

.id-card {
  position: relative;
  overflow: hidden;
  padding: 22px 20px 20px;
  border: 2px solid var(--ink);
  border-radius: 6px;
  background: var(--paper-2);
  color: var(--ink);
  box-shadow: 5px 5px 0 var(--ink);
  text-align: center;
}

.id-card::before {
  content: "";
  position: absolute;
  inset: 0;
  background-image: radial-gradient(circle, rgba(23, 19, 31, 0.08) 1px, transparent 1px);
  background-size: 11px 11px;
  pointer-events: none;
}

.id-card__avatar {
  position: relative;
  width: 80px;
  height: 80px;
  margin: 4px auto 0;
  border: 2px solid var(--ink);
  border-radius: 4px;
  padding: 2px;
  background: var(--surface);
}

.id-card__avatar img,
.id-card__avatar > span {
  display: grid;
  place-items: center;
  width: 100%;
  height: 100%;
  border-radius: 2px;
  object-fit: cover;
  background:
    radial-gradient(circle, rgba(23, 19, 31, 0.14) 1px, transparent 1px),
    var(--paper);
  background-size: 8px 8px;
  font-family: var(--font-display);
  font-size: 28px;
  font-weight: 900;
}

.id-card__camera {
  position: absolute;
  right: -10px;
  bottom: -8px;
  padding: 2px 7px;
  border: 1.5px solid var(--ink);
  border-radius: 2px;
  background: var(--violet);
  color: #fff;
  font-size: 9.5px;
  font-weight: 700;
}

.id-card h2 {
  margin-top: 12px;
  font-family: var(--font-display);
  font-size: 22px;
  font-weight: 900;
}

.id-card__handle {
  font-size: 11.5px;
  color: var(--muted);
}

.id-card__tags {
  display: flex;
  justify-content: center;
  gap: 6px;
  margin-top: 12px;
}

.id-card__meta {
  display: flex;
  flex-direction: column;
  gap: 8px;
  margin: 18px 0 0;
  padding-top: 12px;
  border-top: 1.5px dashed rgba(23, 19, 31, 0.32);
  text-align: left;
  font-size: 11.5px;
}

.id-card__meta div {
  display: flex;
  justify-content: space-between;
  gap: 12px;
}

.id-card__meta dt {
  color: var(--muted);
}

.id-card__meta dd {
  margin: 0;
  max-width: 62%;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.id-card__actions {
  display: flex;
  flex-direction: column;
  gap: 8px;
  margin-top: 18px;
}

.profile__main {
  display: flex;
  flex-direction: column;
  gap: 20px;
}

.panel {
  padding: 20px 22px;
  border: 2px solid var(--ink);
  border-radius: 6px;
  background: var(--paper-2);
  box-shadow: 4px 4px 0 var(--ink);
}

.panel__head {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 16px;
  padding-bottom: 10px;
  margin-bottom: 14px;
  border-bottom: 2px solid var(--ink);
}

.panel__head h2 {
  font-family: var(--font-display);
  font-size: 20px;
  font-weight: 900;
  color: var(--ink);
}

.panel__head p {
  margin-top: 3px;
  font-size: 12px;
  color: var(--muted);
}

.panel__count {
  font-size: 12px;
  color: var(--muted);
}

.profile-form {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 16px;
}

.profile-form__actions {
  grid-column: 1 / -1;
  display: flex;
  align-items: center;
  gap: 14px;
}

.history {
  display: flex;
  flex-direction: column;
  gap: 4px;
}

.history__row {
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 9px 8px;
  border-bottom: 1.5px dashed rgba(23, 19, 31, 0.24);
  transition: background 0.14s;
}

.history__row:hover {
  background: rgba(106, 75, 255, 0.09);
}

.history__no {
  width: 28px;
  flex: none;
  font-family: var(--font-display);
  font-size: 13px;
  font-style: italic;
  font-weight: 900;
  color: var(--violet);
}

.history__body {
  display: flex;
  flex-direction: column;
  min-width: 0;
}

.history__body strong {
  font-size: 13px;
  font-weight: 600;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.history__body small {
  font-size: 11px;
  color: var(--muted);
}

.history__time {
  margin-left: auto;
  font-size: 11px;
  color: var(--muted);
}

.history__remove {
  width: 24px;
  height: 24px;
  flex: none;
  border: 0;
  border-radius: 50%;
  background: transparent;
  color: #b0a6c4;
  font-size: 15px;
}

.history__remove:hover {
  background: rgba(229, 72, 77, 0.09);
  color: #c02b30;
}

@media (max-width: 900px) {
  .profile__grid {
    grid-template-columns: 1fr;
  }

  .id-card {
    text-align: left;
  }

  .id-card__avatar {
    margin: 0;
  }

  .id-card__tags,
  .id-card__actions {
    justify-content: flex-start;
  }

  .id-card__actions {
    flex-direction: row;
    flex-wrap: wrap;
  }
}

@media (max-width: 620px) {
  .profile-form {
    grid-template-columns: 1fr;
  }

  .panel {
    padding: 20px 18px;
  }
}
</style>
