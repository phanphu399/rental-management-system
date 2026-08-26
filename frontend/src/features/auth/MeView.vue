<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { useAuthStore } from './authStore'
import BaseCard from '@/core/ui/BaseCard.vue'
import BaseBadge from '@/core/ui/BaseBadge.vue'
import BaseButton from '@/core/ui/BaseButton.vue'
import AppIcon from '@/core/ui/AppIcon.vue'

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

const isLandlord = computed(() => auth.isLandlord)

function initials(): string {
  const base = auth.user?.email?.split('@')[0] ?? '?'
  return base.slice(0, 2).toUpperCase() || '?'
}

async function onSignOut(): Promise<void> {
  await auth.signOut()
  await router.replace({ name: 'login' })
}

const quickLinks = computed(() => {
  if (isLandlord.value) {
    return [
      { label: 'Tòa nhà', description: 'Quản lý tòa nhà và phòng', to: '/buildings', icon: 'building' as const },
      { label: 'Hóa đơn', description: 'Tạo và xem hóa đơn', to: '/invoices', icon: 'receipt' as const },
      { label: 'Thanh toán', description: 'Ghi nhận và xem thanh toán', to: '/payments', icon: 'card' as const },
      { label: 'Tổng quan công nợ', description: 'Theo dõi số dư còn thiếu', to: '/debt', icon: 'trending-down' as const },
      { label: 'Báo cáo', description: 'Doanh thu, công suất và công nợ', to: '/reports', icon: 'chart' as const },
      { label: 'Trợ lý AI', description: 'Hỏi đáp bằng ngôn ngữ tự nhiên', to: '/ai', icon: 'sparkles' as const }
    ]
  }
  return [
    { label: 'Hóa đơn của tôi', description: 'Xem hóa đơn hàng tháng của bạn', to: '/my-invoices', icon: 'receipt' as const },
    { label: 'Thanh toán của tôi', description: 'Xem lịch sử thanh toán của bạn', to: '/my-payments', icon: 'card' as const },
    { label: 'Chỉ số của tôi', description: 'Xem chỉ số đồng hồ của bạn', to: '/my-readings', icon: 'gauge' as const },
    { label: 'Bảo trì', description: 'Gửi và theo dõi yêu cầu', to: '/maintenance', icon: 'wrench' as const },
    { label: 'Thông báo', description: 'Xem cập nhật từ chủ nhà', to: '/notifications', icon: 'bell' as const },
    { label: 'Trợ lý AI', description: 'Hỏi đáp bằng ngôn ngữ tự nhiên', to: '/ai', icon: 'sparkles' as const }
  ]
})
</script>

<template>
  <div class="mx-auto max-w-4xl space-y-6">
    <BaseCard>
      <div class="flex flex-col items-center gap-4 text-center sm:flex-row sm:items-center sm:justify-between sm:text-left">
        <div class="flex flex-col items-center gap-4 sm:flex-row">
          <span
            class="inline-flex h-16 w-16 items-center justify-center rounded-full bg-brand-600 text-xl font-bold text-white"
          >
            {{ initials() }}
          </span>
          <div v-if="auth.user">
            <h1 class="text-xl font-bold text-slate-900">{{ auth.user.email }}</h1>
            <div class="mt-1.5 flex items-center gap-2">
              <BaseBadge :tone="isLandlord ? 'violet' : 'blue'">{{ auth.user.role }}</BaseBadge>
              <span class="text-sm text-slate-500">ID {{ auth.user.id }}</span>
            </div>
          </div>
          <p v-else-if="loadFailed" class="text-sm text-red-600">Không thể tải hồ sơ.</p>
          <p v-else class="text-sm text-slate-500">Đang tải hồ sơ...</p>
        </div>

        <div class="flex items-center gap-2">
          <RouterLink :to="isLandlord ? '/dashboard' : '/dashboard'">
            <BaseButton variant="secondary" icon="home">Bảng điều khiển</BaseButton>
          </RouterLink>
          <BaseButton variant="danger" icon="logout" @click="onSignOut">Đăng xuất</BaseButton>
        </div>
      </div>
    </BaseCard>

    <div>
      <h2 class="mb-3 text-sm font-semibold uppercase tracking-wide text-slate-500">Đường dẫn nhanh</h2>
      <div class="grid grid-cols-1 gap-3 sm:grid-cols-2">
        <RouterLink
          v-for="link in quickLinks"
          :key="link.label"
          :to="link.to"
          class="group flex items-center gap-3 rounded-xl border border-slate-200 bg-white p-4 shadow-card transition hover:border-brand-300 hover:shadow-card-hover"
        >
          <span class="inline-flex h-10 w-10 shrink-0 items-center justify-center rounded-lg bg-slate-100 text-slate-500 transition group-hover:bg-brand-50 group-hover:text-brand-600">
            <AppIcon :name="link.icon" :size="20" />
          </span>
          <div class="min-w-0 flex-1">
            <p class="text-sm font-semibold text-slate-800">{{ link.label }}</p>
            <p class="truncate text-xs text-slate-500">{{ link.description }}</p>
          </div>
          <AppIcon name="arrow-right" :size="16" class="shrink-0 text-slate-300 transition group-hover:text-brand-500" />
        </RouterLink>
      </div>
    </div>
  </div>
</template>