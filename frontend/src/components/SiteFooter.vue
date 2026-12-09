<script setup>
const year = new Date().getFullYear()
</script>

<template>
  <footer class="site-footer">
    <div class="container footer-inner">
      <div class="footer-brand">
        <strong>漫域</strong>
        <span>MANGA HUB</span>
      </div>
      <nav class="footer-links">
        <RouterLink to="/home">首页</RouterLink>
        <RouterLink to="/comics">漫画</RouterLink>
        <RouterLink to="/images">图片</RouterLink>
        <RouterLink to="/freehand">手绘</RouterLink>
        <RouterLink to="/me">个人中心</RouterLink>
      </nav>
      <p class="footer-copy">© {{ year }} 漫域</p>
    </div>
  </footer>
</template>

<style scoped>
.site-footer {
  margin-top: 64px;
  border-top: 1px dashed var(--line-dashed);
  background: #1f1e1f;
}

.footer-inner {
  display: flex;
  align-items: center;
  gap: 22px;
  padding: 20px 0;
}

.footer-brand {
  display: flex;
  align-items: baseline;
  gap: 9px;
  margin-right: auto;
}

.footer-brand strong {
  font-size: 16px;
  font-weight: 600;
  letter-spacing: 0.08em;
  color: var(--ink);
}

.footer-brand span {
  font-family: var(--font-mono);
  font-size: 9.5px;
  letter-spacing: 0.16em;
  color: var(--muted);
}

.footer-links {
  display: flex;
  gap: 18px;
  font-size: 12.5px;
  font-weight: 500;
  color: var(--ink-2);
}

@media (hover: hover) {
  .footer-links a:hover {
    color: var(--gold-bright);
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
    padding: 16px 0;
  }

  .footer-brand {
    margin-right: 0;
  }

  .footer-copy {
    width: 100%;
  }
}
</style>
