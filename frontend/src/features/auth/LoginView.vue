<script setup lang="ts">
import { ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { useAuthStore } from './authStore'
import AppIcon from '@/core/ui/AppIcon.vue'

const auth = useAuthStore()
const router = useRouter()
const route = useRoute()

const loginMode = ref<'email' | 'phone'>('email')
const email = ref('')
const phone = ref('')
const password = ref('')
const submitted = ref(false)

async function onSubmit(): Promise<void> {
  if (submitted.value) return
  submitted.value = true
  try {
    const identifier = loginMode.value === 'email' ? email.value : phone.value
    await auth.signIn(identifier, password.value)
    const redirect = typeof route.query.redirect === 'string' ? route.query.redirect : '/me'
    await router.replace(redirect)
  } catch {
  } finally {
    submitted.value = false
  }
}
</script>

<template>
  <main class="flex min-h-screen items-center justify-center bg-slate-100 px-4">
    <div class="w-full max-w-6xl overflow-hidden rounded-2xl bg-white shadow-card-hover lg:grid lg:grid-cols-2">
      <div class="hidden flex-col justify-between bg-slate-900 p-10 lg:flex">
        <div class="flex items-center gap-3">
          <span class="inline-flex h-10 w-10 items-center justify-center rounded-lg bg-brand-600 text-white">
            <AppIcon name="building" :size="20" />
          </span>
          <div>
            <p class="text-base font-bold text-white">Rental Manager</p>
            <p class="text-xs text-slate-400">Quản lý bất động sản cho thuê</p>
          </div>
        </div>
        <div>
          <h1 class="text-3xl font-bold leading-tight text-white">
            Quản lý bất động sản của bạn
            <span class="text-brand-400">thật đơn giản.</span>
          </h1>
          <p class="mt-3 max-w-sm text-sm leading-relaxed text-slate-400">
            Tòa nhà, phòng, hợp đồng, đồng hồ, hóa đơn và thanh toán — tất cả trong
            một nơi, dành cho chủ nhà và khách thuê Việt Nam.
          </p>
          <ul class="mt-8 space-y-3 text-sm text-slate-300">
            <li class="flex items-center gap-3">
              <span class="inline-flex h-6 w-6 items-center justify-center rounded-full bg-emerald-500/20 text-emerald-400">
                <AppIcon name="check" :size="14" />
              </span>
              Đọc chỉ số và lập hóa đơn hàng tháng tự động
            </li>
            <li class="flex items-center gap-3">
              <span class="inline-flex h-6 w-6 items-center justify-center rounded-full bg-emerald-500/20 text-emerald-400">
                <AppIcon name="check" :size="14" />
              </span>
              Thanh toán, phân bổ và theo dõi công nợ
            </li>
            <li class="flex items-center gap-3">
              <span class="inline-flex h-6 w-6 items-center justify-center rounded-full bg-emerald-500/20 text-emerald-400">
                <AppIcon name="check" :size="14" />
              </span>
              Phân tích tiêu thụ bằng AI
            </li>
          </ul>
        </div>
        <p class="text-xs text-slate-500">Đăng nhập an toàn &middot; JWT + refresh token xoay vòng</p>
      </div>

      <div class="flex items-center justify-center px-6 py-12 sm:px-12">
        <div class="w-full max-w-sm">
          <div class="mb-8 flex items-center gap-3 lg:hidden">
            <span class="inline-flex h-10 w-10 items-center justify-center rounded-lg bg-brand-600 text-white">
              <AppIcon name="building" :size="20" />
            </span>
            <p class="text-lg font-bold text-slate-900">Rental Manager</p>
          </div>

          <h2 class="text-2xl font-bold text-slate-900">Đăng nhập</h2>
          <p class="mt-1 text-sm text-slate-500">Chào mừng trở lại — vui lòng nhập thông tin đăng nhập.</p>

          <div class="mt-6 flex rounded-lg border border-slate-200 bg-slate-50 p-0.5">
            <button
              type="button"
              class="flex-1 rounded-md px-3 py-1.5 text-sm font-medium transition-colors"
              :class="loginMode === 'email' ? 'bg-white text-slate-900 shadow-sm' : 'text-slate-500 hover:text-slate-700'"
              @click="loginMode = 'email'"
            >
              Email
            </button>
            <button
              type="button"
              class="flex-1 rounded-md px-3 py-1.5 text-sm font-medium transition-colors"
              :class="loginMode === 'phone' ? 'bg-white text-slate-900 shadow-sm' : 'text-slate-500 hover:text-slate-700'"
              @click="loginMode = 'phone'"
            >
              Số điện thoại
            </button>
          </div>

          <form class="mt-6 space-y-5" @submit.prevent="onSubmit">
            <div v-if="loginMode === 'email'">
              <label for="email" class="mb-1.5 block text-sm font-medium text-slate-700">Email</label>
              <input
                id="email"
                v-model="email"
                type="email"
                required
                autocomplete="username"
                class="w-full rounded-lg border border-slate-300 px-3 py-2.5 text-sm text-slate-800 shadow-sm placeholder:text-slate-400 focus:border-brand-500 focus:outline-none focus:ring-2 focus:ring-brand-500"
                placeholder="you@example.com"
              />
            </div>
            <div v-else>
              <label for="phone" class="mb-1.5 block text-sm font-medium text-slate-700">Số điện thoại</label>
              <div class="flex">
                <span class="inline-flex items-center rounded-l-lg border border-r-0 border-slate-300 bg-slate-50 px-3 text-sm text-slate-500">
                  +84
                </span>
                <input
                  id="phone"
                  v-model="phone"
                  type="tel"
                  required
                  autocomplete="tel"
                  class="w-full rounded-r-lg border border-slate-300 px-3 py-2.5 text-sm text-slate-800 shadow-sm placeholder:text-slate-400 focus:border-brand-500 focus:outline-none focus:ring-2 focus:ring-brand-500"
                  placeholder="912 345 678"
                />
              </div>
            </div>
            <div>
              <label for="password" class="mb-1.5 block text-sm font-medium text-slate-700">Mật khẩu</label>
              <input
                id="password"
                v-model="password"
                type="password"
                required
                autocomplete="current-password"
                class="w-full rounded-lg border border-slate-300 px-3 py-2.5 text-sm text-slate-800 shadow-sm placeholder:text-slate-400 focus:border-brand-500 focus:outline-none focus:ring-2 focus:ring-brand-500"
                placeholder="••••••••"
              />
            </div>

            <div
              v-if="auth.errorMessage"
              class="flex items-start gap-2 rounded-lg border border-red-200 bg-red-50 p-3 text-sm text-red-700"
              role="alert"
            >
              <AppIcon name="alert" :size="16" class="mt-0.5 shrink-0" />
              <span>{{ auth.errorMessage }}</span>
            </div>

            <button
              type="submit"
              :disabled="submitted"
              class="flex w-full items-center justify-center gap-2 rounded-lg bg-brand-600 px-4 py-2.5 text-sm font-medium text-white shadow-sm transition-colors hover:bg-brand-700 disabled:opacity-50"
            >
              <span>{{ submitted ? 'Đang đăng nhập...' : 'Đăng nhập' }}</span>
              <AppIcon v-if="!submitted" name="arrow-right" :size="16" />
            </button>
          </form>
        </div>
      </div>
    </div>
  </main>
</template>
