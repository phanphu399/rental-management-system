<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { useAuthStore } from './authStore'

const auth = useAuthStore()
const router = useRouter()

const loadFailed = ref(false)

onMounted(() => {
  if (!auth.user) {
    auth.fetchMe().catch(() => {
      loadFailed.value = true
    })
  }
})

async function onSignOut(): Promise<void> {
  await auth.signOut()
  await router.replace({ name: 'login' })
}
</script>

<template>
  <main class="min-h-screen flex items-center justify-center bg-slate-50">
    <div class="bg-white p-8 rounded-lg shadow max-w-md w-full text-center">
      <h1 class="text-2xl font-bold text-slate-800">Account</h1>
      <template v-if="auth.user">
        <p class="mt-4 text-lg font-medium text-slate-800">{{ auth.user.email }}</p>
        <span class="mt-1 inline-block rounded bg-slate-100 px-2 py-0.5 text-xs font-medium text-slate-600 uppercase">
          {{ auth.user.role }}
        </span>
      </template>
      <p v-else-if="loadFailed" class="mt-4 text-sm text-slate-500">Unable to load profile.</p>
      <p v-else class="mt-4 text-sm text-slate-500">Loading profile...</p>
      <RouterLink
        v-if="auth.user?.role === 'LANDLORD'"
        :to="{ name: 'buildings' }"
        class="mt-6 inline-block w-full rounded bg-slate-800 py-2 text-sm font-medium text-white hover:bg-slate-700"
      >
        Manage buildings
      </RouterLink>
      <RouterLink
        v-if="auth.user?.role === 'LANDLORD'"
        :to="{ name: 'invoices' }"
        class="mt-2 inline-block w-full rounded bg-slate-800 py-2 text-sm font-medium text-white hover:bg-slate-700"
      >
        Manage invoices
      </RouterLink>
      <RouterLink
        v-if="auth.user?.role === 'LANDLORD'"
        :to="{ name: 'payments' }"
        class="mt-2 inline-block w-full rounded bg-slate-800 py-2 text-sm font-medium text-white hover:bg-slate-700"
      >
        Manage payments
      </RouterLink>
      <RouterLink
        v-if="auth.user?.role === 'LANDLORD'"
        :to="{ name: 'debt' }"
        class="mt-2 inline-block w-full rounded bg-slate-800 py-2 text-sm font-medium text-white hover:bg-slate-700"
      >
        Debt overview
      </RouterLink>
      <RouterLink
        v-if="auth.user?.role === 'LANDLORD'"
        :to="{ name: 'maintenance' }"
        class="mt-2 inline-block w-full rounded bg-slate-800 py-2 text-sm font-medium text-white hover:bg-slate-700"
      >
        Manage maintenance
      </RouterLink>
      <RouterLink
        v-else
        :to="{ name: 'my-readings' }"
        class="mt-6 inline-block w-full rounded bg-slate-800 py-2 text-sm font-medium text-white hover:bg-slate-700"
      >
        My meter readings
      </RouterLink>
      <RouterLink
        v-if="auth.user?.role === 'TENANT'"
        :to="{ name: 'my-invoices' }"
        class="mt-2 inline-block w-full rounded bg-slate-800 py-2 text-sm font-medium text-white hover:bg-slate-700"
      >
        My invoices
      </RouterLink>
      <RouterLink
        v-if="auth.user?.role === 'TENANT'"
        :to="{ name: 'my-payments' }"
        class="mt-2 inline-block w-full rounded bg-slate-800 py-2 text-sm font-medium text-white hover:bg-slate-700"
      >
        My payments
      </RouterLink>
      <RouterLink
        :to="{ name: 'maintenance' }"
        class="mt-2 inline-block w-full rounded bg-slate-800 py-2 text-sm font-medium text-white hover:bg-slate-700"
      >
        Manage maintenance
      </RouterLink>
      <RouterLink
        v-if="auth.user?.role === 'LANDLORD'"
        :to="{ name: 'reports' }"
        class="mt-2 inline-block w-full rounded bg-slate-800 py-2 text-sm font-medium text-white hover:bg-slate-700"
      >
        Reports
      </RouterLink>
      <RouterLink
        :to="{ name: 'ai' }"
        class="mt-2 inline-block w-full rounded bg-slate-800 py-2 text-sm font-medium text-white hover:bg-slate-700"
      >
        AI Assistant
      </RouterLink>
      <RouterLink
        :to="{ name: 'notifications' }"
        class="mt-2 inline-block w-full rounded bg-slate-800 py-2 text-sm font-medium text-white hover:bg-slate-700"
      >
        Notifications
      </RouterLink>
      <button
        v-if="auth.user?.role === 'LANDLORD'"
        type="button"
        class="mt-2 w-full rounded bg-slate-800 py-2 text-sm font-medium text-white hover:bg-slate-700"
        @click="onSignOut"
      >
        Sign out
      </button>
    </div>
  </main>
</template>
