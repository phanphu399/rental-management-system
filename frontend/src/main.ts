import { createApp } from 'vue'
import { createPinia } from 'pinia'
import App from './App.vue'
import router from './router'
import { onAuthCleared } from './core/http/api'
import { useAuthStore } from './features/auth/authStore'
import './style.css'

const pinia = createPinia()
const app = createApp(App)

app.use(pinia).use(router)

// When a refresh attempt fails (or the session expires), drop auth state and
// bounce to the login page if the current route requires authentication.
onAuthCleared(() => {
  useAuthStore(pinia).resetSession()
  if (router.currentRoute.value.meta.requiresAuth) {
    router.replace({ name: 'login' })
  }
})

app.mount('#app')
