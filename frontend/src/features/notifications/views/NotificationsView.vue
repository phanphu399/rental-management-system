<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { useNotificationStore } from '../store'
import { useAuthStore } from '@/features/auth/authStore'
import type { AppNotification } from '../types'
import { notificationTypeLabel } from '@/core/ui/status'
import PageHeader from '@/core/ui/PageHeader.vue'
import BaseCard from '@/core/ui/BaseCard.vue'
import BaseButton from '@/core/ui/BaseButton.vue'
import EmptyState from '@/core/ui/EmptyState.vue'
import BaseBadge from '@/core/ui/BaseBadge.vue'
import AppIcon from '@/core/ui/AppIcon.vue'

const store = useNotificationStore()
const auth = useAuthStore()
const loadFailed = ref(false)

onMounted(() => {
  store.fetchList().catch(() => {
    loadFailed.value = true
  })
})

function typeTone(notification: AppNotification): 'blue' | 'green' | 'amber' | 'gray' {
  switch (notification.type) {
    case 'INVOICE_ISSUED':
      return 'blue'
    case 'PAYMENT_RECEIVED':
      return 'green'
    case 'MAINTENANCE_STATUS':
      return 'amber'
    default:
      return 'gray'
  }
}

function typeIcon(notification: AppNotification) {
  switch (notification.type) {
    case 'INVOICE_ISSUED':
      return 'receipt'
    case 'PAYMENT_RECEIVED':
      return 'card'
    case 'MAINTENANCE_STATUS':
      return 'wrench'
    default:
      return 'bell'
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
  <div class="mx-auto max-w-3xl space-y-6">
    <PageHeader
      title="Thông báo"
      :description="`${store.unreadCount} chưa đọc`"
    >
      <template v-if="auth.user?.role === 'LANDLORD'" #actions>
        <RouterLink to="/notifications/send-email">
          <BaseButton variant="secondary" icon="arrow-right">Gửi email</BaseButton>
        </RouterLink>
      </template>
    </PageHeader>

    <p v-if="store.errorMessage" class="rounded-lg bg-red-50 p-4 text-sm text-red-700">{{ store.errorMessage }}</p>
    <p v-else-if="loadFailed" class="rounded-lg bg-red-50 p-4 text-sm text-red-700">Không thể tải danh sách thông báo.</p>

    <div v-if="store.loading" class="space-y-3">
      <div v-for="i in 4" :key="i" class="h-20 animate-pulse rounded-xl border border-slate-200 bg-white shadow-card" />
    </div>

    <EmptyState
      v-else-if="!loadFailed && store.notifications.length === 0"
      icon="bell"
      title="Chưa có thông báo"
      description="Các cập nhật về hóa đơn, thanh toán và bảo trì sẽ hiển thị tại đây."
    />

    <ul v-else class="space-y-3">
      <li
        v-for="notification in store.notifications"
        :key="notification.id"
        class="flex items-start gap-4 rounded-xl border bg-white p-4 shadow-card transition hover:shadow-card-hover"
        :class="notification.readAt === null ? 'border-brand-200' : 'border-slate-200'"
      >
        <span
          class="inline-flex h-10 w-10 shrink-0 items-center justify-center rounded-lg bg-slate-100 text-slate-500"
        >
          <AppIcon :name="typeIcon(notification)" :size="20" />
        </span>
        <div class="min-w-0 flex-1">
          <div class="flex flex-wrap items-center gap-2">
            <BaseBadge :tone="typeTone(notification)">{{ notificationTypeLabel[notification.type] ?? notification.type }}</BaseBadge>
            <span v-if="notification.readAt === null" class="inline-block h-2 w-2 rounded-full bg-brand-600" />
          </div>
          <p class="mt-2 text-sm font-semibold text-slate-800">{{ notification.title }}</p>
          <p class="mt-1 text-sm text-slate-600">{{ notification.body }}</p>
          <p class="mt-1 text-xs text-slate-400">{{ notification.createdAt }}</p>
        </div>
        <BaseButton
          v-if="notification.readAt === null"
          variant="secondary"
          size="sm"
          @click="onMarkRead(notification)"
        >
          Đánh dấu đã đọc
        </BaseButton>
      </li>
    </ul>
  </div>
</template>