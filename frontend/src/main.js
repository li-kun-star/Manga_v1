import { createApp } from 'vue'
import { createPinia } from 'pinia'
import App from './App.vue'
import router from './router'
import { setUnauthorizedHandler } from './api/http'
import { useAuthStore } from './stores/auth'
import { createUnauthorizedHandler } from './utils/authRedirect'
import { toast } from './composables/useToast'
import './styles/tokens.css'
import './styles/base.css'

const app = createApp(App)
const pinia = createPinia()
app.use(pinia)
setUnauthorizedHandler(createUnauthorizedHandler({ auth: useAuthStore(pinia), router, notify: toast }))
app.use(router)
app.mount('#app')
