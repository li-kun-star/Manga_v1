<template>
  <div class="notfound container">
    <p class="notfound__code">404</p>
    <h1>这一页，翻丢了。</h1>
    <p>地址可能写错了，或者这部作品还没上架。回到漫画库，重新找一本。</p>
    <div class="notfound__actions">
      <RouterLink to="/comics" class="btn btn--primary">去漫画库</RouterLink>
      <RouterLink to="/home" class="btn btn--ghost">返回首页</RouterLink>
    </div>
  </div>
</template>

<style scoped>
.notfound {
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  min-height: 62vh;
  text-align: center;
}

.notfound__code {
  font-family: var(--font-display);
  font-size: clamp(90px, 18vw, 170px);
  font-style: italic;
  font-weight: 800;
  line-height: 0.9;
  letter-spacing: -0.02em;
  background: linear-gradient(140deg, var(--violet), var(--pink));
  -webkit-background-clip: text;
  background-clip: text;
  color: transparent;
  opacity: 0.85;
}

.notfound h1 {
  margin-top: 8px;
  font-family: var(--font-display);
  font-size: 28px;
  color: var(--ink);
}

.notfound > p:not(.notfound__code) {
  max-width: 44ch;
  margin-top: 10px;
  font-size: 13px;
  color: var(--muted);
}

.notfound__actions {
  display: flex;
  gap: 10px;
  margin-top: 24px;
}
</style>
