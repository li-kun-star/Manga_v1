<script setup>
import { computed } from 'vue'
import { useRoute } from 'vue-router'
import SiteHeader from './components/SiteHeader.vue'
import SiteFooter from './components/SiteFooter.vue'
import ToastHost from './components/ToastHost.vue'

const route = useRoute()
const immersive = computed(() => Boolean(route.meta.immersive))
</script>

<template>
  <div class="app-shell" :class="{ 'is-immersive': immersive }">
    <SiteHeader v-if="!immersive" />
    <main class="app-main">
      <RouterView />
    </main>
    <SiteFooter v-if="!immersive" />
    <ToastHost />
  </div>
</template>

<style scoped>
.app-shell {
  min-height: 100vh;
  display: flex;
  flex-direction: column;
}

.app-main {
  flex: 1;
  padding-top: calc(var(--header-h) + 12px);
}

.app-shell.is-immersive .app-main {
  padding-top: 0;
}
</style>
