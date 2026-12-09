<script setup>
const year = new Date().getFullYear()
</script>

<template>
  <footer class="site-footer">
    <div class="container footer-inner">
      <div class="footer-brand">
        <strong>漫域</strong>
        <span>マンガ</span>
      </div>
      <nav class="footer-links">
        <RouterLink to="/home">首页</RouterLink>
        <RouterLink to="/comics">漫画库</RouterLink>
        <RouterLink to="/me">个人中心</RouterLink>
      </nav>
      <p class="footer-copy">© {{ year }} 漫域</p>
    </div>
  </footer>
</template>

<style scoped>
.site-footer {
  margin-top: 64px;
  border-top: 2px solid var(--ink);
  background: var(--paper-2);
}

.footer-inner {
  display: flex;
  align-items: center;
  gap: 22px;
  padding: 18px 0;
}

.footer-brand {
  display: flex;
  align-items: baseline;
  gap: 8px;
  margin-right: auto;
}

.footer-brand strong {
  font-family: var(--font-display);
  font-size: 18px;
  font-weight: 900;
  letter-spacing: 0.08em;
}

.footer-brand span {
  font-family: var(--font-jp);
  font-size: 9px;
  letter-spacing: 0.22em;
  color: var(--muted);
}

.footer-links {
  display: flex;
  gap: 16px;
  font-size: 12.5px;
  font-weight: 700;
}

@media (hover: hover) {
  .footer-links a:hover {
    color: var(--violet-deep);
    text-decoration: underline;
    text-underline-offset: 4px;
  }
}

.footer-copy {
  font-size: 11.5px;
  color: var(--muted);
}

@media (max-width: 640px) {
  .site-footer {
    margin-top: 44px;
  }

  .footer-inner {
    flex-wrap: wrap;
    gap: 10px 16px;
    padding: 14px 0;
  }

  .footer-brand {
    margin-right: 0;
  }

  .footer-copy {
    width: 100%;
  }
}
</style>
