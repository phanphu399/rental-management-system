<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { useNotificationStore } from '../store'
import type { AppNotification } from '../types'

const store = useNotificationStore()
const loadFailed = ref(false)

onMounted(() => {
  store.fetchList().catch(() => {
    loadFailed.value = true
  })
})

function typeBadgeClass(notification: AppNotification): string {
  switch (notification.type) {
    case 'INVOICE_ISSUED':
      return 'bg-blue-100 text-blue-700'
    case 'PAYMENT_RECEIVED':
      return 'bg-emerald-100 text-emerald-700'
    case 'MAINTENANCE_STATUS':
      return 'bg-amber-100 text-amber-700'
    default:
      return 'bg-slate-100 text-slate-600'
  }
}

function typeLabel(type: string): string {
  return type.split('_').map((word) => word.charAt(0) + word.slice(1).toLowerCase()).join(' ')
}

async function onMarkRead(notification: AppNotification): Promise<void> {
  try {
    await store.markRead(notification.id)
  } catch {
    // error surfaced through store.errorMessage
  }
}
</script>

<template>
  <main class="min-h-screen bg-slate-50">
    <div class="mx-auto max-w-3xl px-4 py-8">
      <div class="flex items-center justify-between">
        <div>
          <h1 class="text-2xl font-bold text-slate-800">Notifications</h1>
          <p class="mt-1 text-sm text-slate-500">
            {{ store.unreadCount }} unread
          </p>
        </div>
      </div>

      <RouterLink to="/me" class="mt-4 inline-block text-sm text-slate-600 hover:underline">&larr; Back to account</RouterLink>

      <p v-if="store.errorMessage" class="mt-4 p-3 bg-red-50 text-red-700 rounded">{{ store.errorMessage }}</p>
      <p v-else-if="loadFailed" class="mt-4 p-3 bg-red-50 text-red-700 rounded">Unable to load notifications.</p>
      <p v-else-if="store.loading" class="mt-6 text-slate-500">Loading notifications...</p>
      <p v-else-if="store.notifications.length === 0" class="mt-6 text-slate-500">No notifications yet.</p>

      <ul v-else class="mt-6 space-y-3">
        <li
          v-for="notification in store.notifications"
          :key="notification.id"
          class="flex items-start justify-between rounded-lg bg-white p-4 shadow"
          :class="{ 'ring-2 ring-slate-200': notification.readAt === null }"
        >
          <div class="min-w-0">
            <div class="flex items-center gap-2">
              <span class="inline-block rounded px-2 py-0.5 text-xs font-medium uppercase" :class="typeBadgeClass(notification)">
                {{ typeLabel(notification.type) }}
              </span>
              <span v-if="notification.readAt === null" class="inline-block h-2 w-2 rounded-full bg-slate-800"></span>
            </div>
            <p class="mt-2 text-sm font-semibold text-slate-800">{{ notification.title }}</p>
            <p class="mt-1 text-sm text-slate-600">{{ notification.body }}</p>
            <p class="mt-1 text-xs text-slate-400">{{ notification.createdAt }}</p>
          </div>
          <button
            v-if="notification.readAt === null"
            type="button"
            class="ml-4 whitespace-nowrap rounded bg-slate-100 px-3 py-1.5 text-xs font-medium text-slate-700 hover:bg-slate-200"
            @click="onMarkRead(notification)"
          >
            Mark read
          </button>
        </li>
      </ul>
    </div>
  </main>
</template>