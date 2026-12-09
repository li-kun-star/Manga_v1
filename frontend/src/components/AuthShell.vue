<script setup>
defineProps({
  kicker: { type: String, default: 'MANGA ACCOUNT' },
  title: { type: String, required: true },
  subtitle: { type: String, default: '' }
})
</script>

<template>
  <div class="auth container">
    <div class="auth__card neu-panel">
      <RouterLink to="/home" class="auth__brand">
        <span class="auth__mark" aria-hidden="true">漫</span>
        <span>
          漫域
          <small>MANGA HUB</small>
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
  padding: 36px 0 18px;
}

.auth__card {
  position: relative;
  width: min(440px, 100%);
  padding: 30px 32px 28px;
  border-radius: 24px;
  background:
    radial-gradient(circle at 86% 10%, rgba(216, 191, 140, 0.1), transparent 52%),
    var(--surface-card);
  overflow: hidden;
}

.auth__brand {
  display: inline-flex;
  align-items: center;
  gap: 10px;
  font-size: 17px;
  font-weight: 600;
  letter-spacing: 0.08em;
}

.auth__brand small {
  margin-left: 6px;
  font-family: var(--font-mono);
  font-size: 9px;
  letter-spacing: 0.16em;
  color: var(--muted);
}

.auth__mark {
  display: grid;
  place-items: center;
  width: 32px;
  height: 32px;
  border: 1px solid rgba(216, 191, 140, 0.55);
  border-radius: 50%;
  background: var(--well);
  color: var(--gold-bright);
  box-shadow: var(--shadow-inset-sm);
  font-size: 14px;
  font-weight: 600;
}

.auth__kicker {
  margin-top: 22px;
  font-family: var(--font-mono);
  font-size: 10.5px;
  letter-spacing: 0.16em;
  color: var(--gold);
}

.auth__card h1 {
  margin-top: 6px;
  font-size: 25px;
  font-weight: 600;
  line-height: 1.25;
}

.auth__sub {
  margin-top: 6px;
  margin-bottom: 20px;
  font-size: 12.5px;
  color: var(--muted);
}

@media (max-width: 520px) {
  .auth {
    padding-top: 18px;
  }

  .auth__card {
    padding: 24px 20px;
  }
}
</style>
