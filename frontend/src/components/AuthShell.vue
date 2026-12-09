<script setup>
defineProps({
  kicker: { type: String, default: 'MANGA ACCOUNT' },
  title: { type: String, required: true },
  subtitle: { type: String, default: '' }
})
</script>

<template>
  <div class="auth container">
    <div class="auth__card">
      <RouterLink to="/home" class="auth__brand">
        <span class="auth__mark" aria-hidden="true">漫</span>
        <span>
          漫域
          <small>マンガ</small>
        </span>
      </RouterLink>

      <p class="auth__kicker">{{ kicker }}</p>
      <h1>{{ title }}</h1>
      <p v-if="subtitle" class="auth__sub">{{ subtitle }}</p>

      <slot />
    </div>
  </div>
</template>

<style scoped>
.auth {
  display: grid;
  place-items: center;
  padding: 38px 0 10px;
}

.auth__card {
  position: relative;
  width: min(420px, 100%);
  padding: 28px 30px 26px;
  border: 2px solid var(--ink);
  border-radius: 8px;
  background: var(--paper-2);
  box-shadow: 8px 8px 0 var(--ink);
  overflow: hidden;
}

.auth__card::before {
  content: "";
  position: absolute;
  inset: 0;
  background-image: radial-gradient(circle, rgba(23, 19, 31, 0.08) 1px, transparent 1px);
  background-size: 12px 12px;
  pointer-events: none;
}

.auth__brand {
  position: relative;
  display: inline-flex;
  align-items: center;
  gap: 9px;
  font-family: var(--font-display);
  font-size: 18px;
  font-weight: 900;
  letter-spacing: 0.08em;
}

.auth__brand small {
  margin-left: 5px;
  font-family: var(--font-jp);
  font-size: 8px;
  letter-spacing: 0.2em;
  color: var(--muted);
}

.auth__mark {
  display: grid;
  place-items: center;
  width: 30px;
  height: 30px;
  border: 2px solid var(--ink);
  border-radius: 4px;
  background: var(--violet);
  color: #fff;
  font-family: var(--font-display);
  font-size: 15px;
  font-weight: 900;
}

.auth__kicker {
  position: relative;
  margin-top: 24px;
  font-family: var(--font-jp);
  font-size: 9.5px;
  font-weight: 700;
  letter-spacing: 0.24em;
  color: var(--violet);
}

.auth__card h1 {
  position: relative;
  margin-top: 6px;
  font-family: var(--font-display);
  font-size: 28px;
  font-weight: 900;
  line-height: 1.2;
}

.auth__sub {
  position: relative;
  margin-top: 6px;
  margin-bottom: 18px;
  font-size: 12px;
  color: var(--muted);
}

@media (max-width: 520px) {
  .auth {
    padding-top: 22px;
  }

  .auth__card {
    padding: 22px 18px;
    box-shadow: 5px 5px 0 var(--ink);
  }
}
</style>
