<script setup lang="ts">
import { computed, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { useAuthStore } from '@/features/auth/authStore'
import AppIcon, { type IconName } from '@/core/ui/AppIcon.vue'
import AppBreadcrumb from '@/core/ui/AppBreadcrumb.vue'
import type { Role } from '@/features/auth/types'

interface NavItem {
  to: string
  label: string
  icon: IconName
  match?: RegExp
}

interface NavGroup {
  label: string
  items: NavItem[]
}

const auth = useAuthStore()
const route = useRoute()
const router = useRouter()

const sidebarOpen = ref(false)
const profileOpen = ref(false)

const isLandlord = computed(() => auth.isLandlord)

const userDisplayName = computed(() => {
  const user = auth.user
  if (!user) return 'bạn'
  const fullName = (user as any).fullName ?? ''
  if (fullName && fullName !== user.email) return fullName
  const email = user.email ?? ''
  const local = email.split('@')[0] ?? ''
  if (!local) return 'bạn'
  return local.charAt(0).toUpperCase() + local.slice(1)
})

const greetingText = computed(() => {
  const hour = new Date().getHours()
  if (hour < 12) return 'Chào buổi sáng'
  if (hour < 18) return 'Chào buổi chiều'
  return 'Chào buổi tối'
})

const userRoleLabel = computed(() => {
  return isLandlord.value ? 'Chủ nhà' : 'Khách thuê'
})

const navGroups = computed<NavGroup[]>(() => {
  const landlord: NavGroup[] = [
    {
      label: 'Tổng quan',
      items: [{ to: '/dashboard', label: 'Bảng điều khiển', icon: 'home', match: /^\/dashboard/ }]
    },
    {
      label: 'Quản lý',
      items: [
        { to: '/buildings', label: 'Tòa nhà', icon: 'building', match: /^\/buildings/ },
        { to: '/contracts', label: 'Hợp đồng', icon: 'contract', match: /^\/contracts/ },
        { to: '/metering/bulk', label: 'Ghi chỉ số hàng loạt', icon: 'clipboard', match: /^\/metering\/bulk/ },
        { to: '/maintenance', label: 'Bảo trì', icon: 'wrench', match: /^\/maintenance/ }
      ]
    },
    {
      label: 'Tài chính',
      items: [
        { to: '/invoices', label: 'Hóa đơn', icon: 'receipt', match: /^\/invoices/ },
        { to: '/utility-rates', label: 'Biểu giá tiện ích', icon: 'gauge', match: /^\/utility-rates/ },
        { to: '/payments', label: 'Thanh toán', icon: 'card', match: /^\/payments/ },
        { to: '/debt', label: 'Công nợ', icon: 'trending-down', match: /^\/debt/ }
      ]
    },
    {
      label: 'Phân tích',
      items: [
        { to: '/reports', label: 'Báo cáo', icon: 'chart', match: /^\/reports/ },
        { to: '/ai', label: 'Trợ lý AI', icon: 'sparkles', match: /^\/ai/ }
      ]
    },
    {
      label: 'Tài khoản',
      items: [
        { to: '/notifications', label: 'Thông báo', icon: 'bell', match: /^\/notifications/ },
        { to: '/me', label: 'Hồ sơ', icon: 'user', match: /^\/me/ }
      ]
    }
  ]

  const tenant: NavGroup[] = [
    {
      label: 'Tổng quan',
      items: [{ to: '/dashboard', label: 'Bảng điều khiển', icon: 'home', match: /^\/dashboard/ }]
    },
    {
      label: 'Căn hộ của tôi',
      items: [
        { to: '/my-invoices', label: 'Hóa đơn của tôi', icon: 'receipt', match: /^\/my-invoices/ },
        { to: '/my-payments', label: 'Thanh toán của tôi', icon: 'card', match: /^\/my-payments/ },
        { to: '/my-readings', label: 'Chỉ số của tôi', icon: 'gauge', match: /^\/my-readings/ },
        { to: '/maintenance', label: 'Bảo trì', icon: 'wrench', match: /^\/maintenance/ }
      ]
    },
    {
      label: 'Phân tích',
      items: [{ to: '/ai', label: 'Trợ lý AI', icon: 'sparkles', match: /^\/ai/ }]
    },
    {
      label: 'Tài khoản',
      items: [
        { to: '/notifications', label: 'Thông báo', icon: 'bell', match: /^\/notifications/ },
        { to: '/me', label: 'Hồ sơ', icon: 'user', match: /^\/me/ }
      ]
    }
  ]

  return isLandlord.value ? landlord : tenant
})

const pageTitle = computed(() => {
  const name = String(route.name ?? '')
  const labels: Record<string, string> = {
    dashboard: 'Bảng điều khiển',
    me: 'Hồ sơ',
    buildings: 'Tòa nhà',
    'building-new': 'Tòa nhà mới',
    'building-edit': 'Sửa tòa nhà',
    rooms: 'Phòng',
    'room-new': 'Phòng mới',
    'room-edit': 'Sửa phòng',
    contracts: 'Hợp đồng',
    'contract-new': 'Hợp đồng mới',
    'contract-edit': 'Sửa hợp đồng',
    'contract-terminate': 'Chấm dứt hợp đồng',
    invoices: 'Hóa đơn',
    'invoice-new': 'Tạo hóa đơn',
    'invoice-detail': 'Hóa đơn',
    'invoice-payments': 'Thanh toán hóa đơn',
    'utility-rates': 'Biểu giá tiện ích',
    'my-invoices': 'Hóa đơn của tôi',
    payments: 'Thanh toán',
    'payment-new': 'Ghi nhận thanh toán',
    'payment-detail': 'Thanh toán',
    'my-payments': 'Thanh toán của tôi',
    debt: 'Công nợ',
    maintenance: 'Bảo trì',
    'maintenance-new': 'Yêu cầu mới',
    'maintenance-detail': 'Yêu cầu',
    notifications: 'Thông báo',
    reports: 'Báo cáo',
    'report-revenue': 'Báo cáo doanh thu',
    'report-occupancy': 'Báo cáo công suất',
    'report-debt': 'Báo cáo công nợ',
    ai: 'Trợ lý AI',
    'ai-consumption': 'Phân tích tiêu thụ',
    'ai-anomalies': 'Phát hiện bất thường',
    meters: 'Đồng hồ',
    'meter-new': 'Đồng hồ mới',
    'meter-edit': 'Sửa đồng hồ',
    'meter-replace': 'Thay đồng hồ',
    readings: 'Chỉ số',
    'reading-new': 'Chỉ số mới',
    'reading-edit': 'Sửa chỉ số',
    'reading-correct': 'Hiệu chỉnh chỉ số',
    'my-readings': 'Chỉ số của tôi'
  }
  return labels[name] ?? 'Dashboard'
})

function isActive(item: NavItem): boolean {
  if (item.match) return item.match.test(route.path)
  return route.path === item.to || route.path.startsWith(`${item.to}/`)
}

function onNav(): void {
  sidebarOpen.value = false
  profileOpen.value = false
}

function initials(): string {
  const email = auth.user?.email ?? ''
  const base = email.split('@')[0] ?? '?'
  return base.slice(0, 2).toUpperCase() || '?'
}

async function onSignOut(): Promise<void> {
  await auth.signOut()
  await router.replace({ name: 'login' })
}
</script>

<template>
  <div class="min-h-screen bg-slate-100">
    <Transition
      enter-active-class="transition-opacity duration-200"
      enter-from-class="opacity-0"
      leave-active-class="transition-opacity duration-200"
      leave-to-class="opacity-0"
    >
      <div
        v-if="sidebarOpen"
        class="fixed inset-0 z-30 bg-slate-900/50 lg:hidden"
        @click="sidebarOpen = false"
      />
    </Transition>

    <aside
      class="fixed inset-y-0 left-0 z-40 flex w-64 flex-col border-r border-slate-800 bg-slate-900 transition-transform duration-200 lg:translate-x-0"
      :class="sidebarOpen ? 'translate-x-0' : '-translate-x-full'"
    >
      <div class="flex h-16 items-center gap-2.5 border-b border-slate-800 px-5">
        <span
          class="inline-flex h-9 w-9 items-center justify-center rounded-lg bg-brand-600 text-white"
        >
          <AppIcon name="building" :size="18" />
        </span>
        <div class="min-w-0">
          <p class="truncate text-sm font-bold text-white">Rental Manager</p>
          <p class="text-xs text-slate-400">{{ isLandlord ? 'Không gian chủ nhà' : 'Cổng khách thuê' }}</p>
        </div>
      </div>

      <nav class="flex-1 space-y-6 overflow-y-auto px-3 py-5">
        <div v-for="group in navGroups" :key="group.label">
          <p class="px-3 text-[11px] font-semibold uppercase tracking-wider text-slate-500">
            {{ group.label }}
          </p>
          <div class="mt-1.5 space-y-0.5">
            <RouterLink
              v-for="item in group.items"
              :key="item.label"
              :to="item.to"
              class="group flex items-center gap-3 rounded-lg px-3 py-2 text-sm font-medium transition-colors"
              :class="
                isActive(item)
                  ? 'bg-brand-600 text-white'
                  : 'text-slate-300 hover:bg-slate-800 hover:text-white'
              "
              @click="onNav"
            >
              <AppIcon :name="item.icon" :size="18" class="shrink-0" />
              <span class="truncate">{{ item.label }}</span>
            </RouterLink>
          </div>
        </div>
      </nav>

      <div class="border-t border-slate-800 p-3">
        <RouterLink
          to="/me"
          class="flex items-center gap-3 rounded-lg px-2 py-2 transition-colors hover:bg-slate-800"
          @click="onNav"
        >
          <span
            class="inline-flex h-9 w-9 shrink-0 items-center justify-center rounded-full bg-slate-700 text-sm font-bold text-white"
          >
            {{ initials() }}
          </span>
          <div class="min-w-0 flex-1">
            <p class="truncate text-sm font-medium text-white">{{ userDisplayName }}</p>
            <p class="truncate text-xs text-slate-400">{{ auth.user?.email ?? '' }}</p>
            <span class="mt-0.5 inline-block rounded-full bg-brand-600/20 px-2 py-0.5 text-[10px] font-semibold text-brand-400">
              {{ userRoleLabel }}
            </span>
          </div>
        </RouterLink>
      </div>
    </aside>

    <div class="flex min-h-screen flex-col lg:pl-64">
      <header
        class="sticky top-0 z-20 flex h-16 items-center justify-between gap-3 border-b border-slate-200 bg-white/80 px-4 backdrop-blur sm:px-6"
      >
        <div class="flex items-center gap-3">
          <button
            type="button"
            class="rounded-lg p-2 text-slate-500 hover:bg-slate-100 lg:hidden"
            aria-label="Chuyển đổi menu"
            @click="sidebarOpen = !sidebarOpen"
          >
            <AppIcon name="menu" :size="20" />
          </button>
          <div>
            <p class="text-xs text-slate-400">{{ greetingText }}, Anh {{ userDisplayName }}!</p>
            <h2 class="text-sm font-semibold text-slate-700">{{ pageTitle }}</h2>
          </div>
        </div>

        <div class="relative">
          <button
            type="button"
            class="inline-flex items-center gap-2 rounded-lg p-1.5 hover:bg-slate-100"
            :aria-expanded="profileOpen"
            @click="profileOpen = !profileOpen"
          >
            <span
              class="inline-flex h-8 w-8 items-center justify-center rounded-full bg-brand-600 text-xs font-bold text-white"
            >
              {{ initials() }}
            </span>
          </button>

          <Transition
            enter-active-class="transition duration-100 ease-out"
            enter-from-class="opacity-0 scale-95"
            enter-to-class="opacity-100 scale-100"
            leave-active-class="transition duration-75 ease-in"
            leave-from-class="opacity-100 scale-100"
            leave-to-class="opacity-0 scale-95"
          >
            <div
              v-if="profileOpen"
              class="absolute right-0 mt-2 w-52 overflow-hidden rounded-xl border border-slate-200 bg-white py-1 shadow-card-hover"
            >
              <RouterLink
                to="/me"
                class="flex items-center gap-2.5 px-3 py-2 text-sm text-slate-700 hover:bg-slate-50"
                @click="profileOpen = false"
              >
                <AppIcon name="user" :size="16" class="text-slate-400" />
                Hồ sơ
              </RouterLink>
              <RouterLink
                to="/notifications"
                class="flex items-center gap-2.5 px-3 py-2 text-sm text-slate-700 hover:bg-slate-50"
                @click="profileOpen = false"
              >
                <AppIcon name="bell" :size="16" class="text-slate-400" />
                Thông báo
              </RouterLink>
              <div class="my-1 h-px bg-slate-100" />
              <button
                type="button"
                class="flex w-full items-center gap-2.5 px-3 py-2 text-left text-sm text-red-600 hover:bg-red-50"
                @click="onSignOut"
              >
                <AppIcon name="logout" :size="16" />
                Đăng xuất
              </button>
            </div>
          </Transition>
        </div>
      </header>

      <main class="flex-1 px-4 py-6 sm:px-6 lg:px-8">
        <AppBreadcrumb />
        <RouterView />
      </main>
    </div>
  </div>
</template>
