<script setup lang="ts">
import { computed, ref } from 'vue'
import AppIcon from './AppIcon.vue'
import BaseButton from './BaseButton.vue'

const props = defineProps<{
  roomCode: string
  billingPeriod: string
  amount: string
  bankId?: string
  bankName?: string
  bankAccount?: string
  accountName?: string
}>()

const emit = defineEmits<{
  close: []
}>()

const show = ref(true)
const copySuccess = ref(false)

const vietQrUrl = computed(() => {
  const amt = Number(props.amount)
  if (isNaN(amt) || amt <= 0) return ''
  if (!props.bankId || !props.bankAccount || !props.accountName) return ''
  const desc = encodeURIComponent(`HD ${props.roomCode} T${props.billingPeriod}`)
  const name = encodeURIComponent(props.accountName)
  return `https://img.vietqr.io/image/${props.bankId}-${props.bankAccount}-compact2.png?amount=${Math.round(amt)}&addInfo=${desc}&accountName=${name}`
})

const transferContent = computed(() => `HD ${props.roomCode} T${props.billingPeriod}`)

function copyContent(): void {
  navigator.clipboard.writeText(transferContent.value).then(() => {
    copySuccess.value = true
    setTimeout(() => { copySuccess.value = false }, 2000)
  })
}

function copyAccountNo(): void {
  navigator.clipboard.writeText(props.bankAccount ?? '').then(() => {})
}

function close(): void {
  show.value = false
  emit('close')
}
</script>

<template>
  <Teleport to="body">
    <Transition
      enter-active-class="transition-opacity duration-200"
      enter-from-class="opacity-0"
      leave-active-class="transition-opacity duration-200"
      leave-to-class="opacity-0"
    >
      <div v-if="show" class="fixed inset-0 z-50 flex items-center justify-center bg-slate-900/50 p-4" @click.self="close">
        <div class="w-full max-w-md rounded-2xl bg-white shadow-card-hover">
          <div class="flex items-center justify-between border-b border-slate-100 px-6 py-4">
            <h3 class="text-base font-bold text-slate-900">Thanh toán qua VietQR</h3>
            <button type="button" class="rounded-lg p-1.5 text-slate-400 hover:bg-slate-100" @click="close">
              <AppIcon name="x" :size="18" />
            </button>
          </div>

          <div class="px-6 py-5">
            <div class="flex flex-col items-center gap-4">
              <div class="flex h-52 w-52 items-center justify-center rounded-xl border border-slate-200 bg-white">
                <img v-if="vietQrUrl" :src="vietQrUrl" alt="VietQR" class="h-48 w-48 object-contain" />
                <span v-else class="text-sm text-slate-400">Không thể tạo mã QR</span>
              </div>

              <div class="w-full space-y-2.5 text-sm">
                <div class="flex items-center justify-between rounded-lg bg-slate-50 px-3 py-2">
                  <span class="text-slate-500">Ngân hàng</span>
                  <span class="font-medium text-slate-800">{{ bankName || '—' }}</span>
                </div>
                <div class="flex items-center justify-between rounded-lg bg-slate-50 px-3 py-2">
                  <span class="text-slate-500">Số tài khoản</span>
                  <div class="flex items-center gap-2">
                    <span class="font-medium text-slate-800">{{ bankAccount || '—' }}</span>
                    <button v-if="bankAccount" type="button" class="rounded p-1 text-slate-400 hover:bg-slate-200 hover:text-slate-600" @click="copyAccountNo" title="Sao chép STK">
                      <AppIcon name="clipboard" :size="13" />
                    </button>
                  </div>
                </div>
                <div class="flex items-center justify-between rounded-lg bg-slate-50 px-3 py-2">
                  <span class="text-slate-500">Chủ tài khoản</span>
                  <span class="font-medium text-slate-800">{{ accountName || '—' }}</span>
                </div>
                <div class="flex items-center justify-between rounded-lg bg-slate-50 px-3 py-2">
                  <span class="text-slate-500">Nội dung CK</span>
                  <div class="flex items-center gap-2">
                    <span class="font-mono font-medium text-slate-800">{{ transferContent }}</span>
                    <button type="button" class="rounded p-1 text-slate-400 hover:bg-slate-200 hover:text-slate-600" @click="copyContent" title="Sao chép">
                      <AppIcon name="clipboard" :size="13" />
                    </button>
                  </div>
                </div>
                <div class="flex items-center justify-between rounded-lg bg-brand-50 px-3 py-2">
                  <span class="font-medium text-slate-600">Số tiền</span>
                  <span class="text-lg font-bold text-brand-600">{{ new Intl.NumberFormat('vi-VN', { maximumFractionDigits: 0 }).format(Number(amount)) }} ₫</span>
                </div>
              </div>
            </div>
          </div>

          <div class="flex items-center gap-3 border-t border-slate-100 px-6 py-4">
            <BaseButton variant="ghost" class="flex-1" @click="close">Đóng</BaseButton>
            <BaseButton class="flex-1" @click="copyContent">
              <AppIcon name="clipboard" :size="14" />
              {{ copySuccess ? 'Đã copy!' : 'Sao chép nội dung CK' }}
            </BaseButton>
          </div>
        </div>
      </div>
    </Transition>
  </Teleport>
</template>
