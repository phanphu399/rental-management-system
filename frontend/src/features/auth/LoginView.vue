<script setup lang="ts">
import { ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { useAuthStore } from './authStore'

const auth = useAuthStore()
const router = useRouter()
const route = useRoute()

const email = ref('')
const password = ref('')
const submitted = ref(false)

async function onSubmit(): Promise<void> {
  if (submitted.value) return
  submitted.value = true
  try {
    await auth.signIn(email.value, password.value)
    const redirect = typeof route.query.redirect === 'string' ? route.query.redirect : '/me'
    await router.replace(redirect)
  } catch {
    // error message is surfaced through auth.errorMessage
  } finally {
    submitted.value = false
  }
}
</script>

<template>
  <main class="min-h-screen flex items-center justify-center bg-slate-50">
    <div class="bg-white p-8 rounded-lg shadow max-w-md w-full">
      <h1 class="text-2xl font-bold text-slate-800">Sign in</h1>
      <p class="mt-1 text-sm text-slate-500">Rental Management System</p>
      <form class="mt-6 space-y-4" @submit.prevent="onSubmit">
        <div>
          <label for="email" class="block text-sm font-medium text-slate-700">Email</label>
          <input
            id="email"
            v-model="email"
            type="email"
            required
            autocomplete="username"
            class="mt-1 w-full rounded border border-slate-300 px-3 py-2 text-sm focus:border-slate-500 focus:outline-none"
          />
        </div>
        <div>
          <label for="password" class="block text-sm font-medium text-slate-700">Password</label>
          <input
            id="password"
            v-model="password"
            type="password"
            required
            autocomplete="current-password"
            class="mt-1 w-full rounded border border-slate-300 px-3 py-2 text-sm focus:border-slate-500 focus:outline-none"
          />
        </div>
        <p v-if="auth.errorMessage" class="text-sm text-red-600">{{ auth.errorMessage }}</p>
        <button
          type="submit"
          :disabled="submitted"
          class="w-full rounded bg-slate-800 py-2 text-sm font-medium text-white hover:bg-slate-700 disabled:opacity-50"
        >
          {{ submitted ? 'Signing in...' : 'Sign in' }}
        </button>
      </form>
    </div>
  </main>
</template>
