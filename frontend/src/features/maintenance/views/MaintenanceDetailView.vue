<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { useRoute } from 'vue-router'
import { formatVndWithSymbol } from '@/core/money'
import { useAuthStore } from '@/features/auth/authStore'
import { exportPdf, viewPdf } from '@/core/http/pdfExport'
import { useMaintenanceStore } from '../store'
import type { MaintenanceStatus } from '../types'
import PageHeader from '@/core/ui/PageHeader.vue'
import BaseCard from '@/core/ui/BaseCard.vue'
import BaseButton from '@/core/ui/BaseButton.vue'
import BaseBadge from '@/core/ui/BaseBadge.vue'
import BaseInput from '@/core/ui/BaseInput.vue'
import BaseTextarea from '@/core/ui/BaseTextarea.vue'
import AppIcon from '@/core/ui/AppIcon.vue'
import { maintenanceTone, maintenanceStatusLabel, maintenanceCategoryLabel, maintenancePriorityLabel } from '@/core/ui/status'

const route = useRoute()
const store = useMaintenanceStore()
const auth = useAuthStore()

const id = Number(route.params.id)
const loadFailed = ref(false)

const cost = ref('')
const chargeToTenant = ref(false)
const reason = ref('')
const reasonTarget = ref<'reject' | 'cancel' | null>(null)
const acting = ref(false)
const pdfWorking = ref(false)

const isLandlord = computed(() => auth.user?.role === 'LANDLORD')
const request = computed(() => store.current)
const status = computed<MaintenanceStatus | undefined>(() => request.value?.status)

const canAssign = computed(() => isLandlord.value && status.value === 'SUBMITTED')
const canStart = computed(() => isLandlord.value && status.value === 'ASSIGNED')
const canComplete = computed(() => isLandlord.value && status.value === 'IN_PROGRESS')
const canReject = computed(() => isLandlord.value && status.value !== 'COMPLETED' && status.value !== 'REJECTED' && status.value !== 'CANCELLED')
const canCancel = computed(() => {
  if (!request.value) return false
  if (request.value.status === 'COMPLETED' || request.value.status === 'REJECTED' || request.value.status === 'CANCELLED') {
    return false
  }
  return isLandlord.value
})
const canCancelAsTenant = computed(() => {
  return (
    !isLandlord.value &&
    request.value?.submittedByTenantId != null &&
    request.value.status !== 'COMPLETED' &&
    request.value.status !== 'REJECTED' &&
    request.value.status !== 'CANCELLED'
  )
})

onMounted(() => {
  store.fetchDetail(id).catch(() => {
    loadFailed.value = true
  })
})

function categoryLabel(value: string): string {
  return maintenanceCategoryLabel[value as keyof typeof maintenanceCategoryLabel] ?? value.split('_').map((word) => word.charAt(0) + word.slice(1).toLowerCase()).join(' ')
}

async function onAssign(): Promise<void> {
  acting.value = true
  try {
    await store.assign(id)
  } catch {
    // error surfaced through store.currentError
  } finally {
    acting.value = false
  }
}

async function onStart(): Promise<void> {
  acting.value = true
  try {
    await store.start(id)
  } catch {
    // error surfaced through store.currentError
  } finally {
    acting.value = false
  }
}

async function onComplete(): Promise<void> {
  acting.value = true
  try {
    await store.complete(id, {
      cost: cost.value === '' ? null : cost.value,
      chargeToTenant: chargeToTenant.value
    })
  } catch {
    // error surfaced through store.currentError
  } finally {
    acting.value = false
  }
}

async function onRejectCancel(target: 'reject' | 'cancel'): Promise<void> {
  reasonTarget.value = target
  reason.value = ''
}

async function confirmReason(): Promise<void> {
  if (reason.value.trim() === '') {
    store.currentError = 'Vui lòng nhập lý do.'
    return
  }
  acting.value = true
  try {
    if (reasonTarget.value === 'reject') {
      await store.reject(id, { reason: reason.value.trim() })
    } else {
      await store.cancel(id, { reason: reason.value.trim() })
    }
    reasonTarget.value = null
  } catch {
    // error surfaced through store.currentError
  } finally {
    acting.value = false
  }
}

async function onExportPdf(): Promise<void> {
  if (pdfWorking.value) return
  pdfWorking.value = true
  try {
    await exportPdf(`/api/v1/maintenance/${id}/export-pdf`, `yeu-cau-bao-tri-${id}.pdf`)
  } catch {
    store.currentError = 'Không thể xuất PDF.'
  } finally {
    pdfWorking.value = false
  }
}

async function onViewPdf(): Promise<void> {
  if (pdfWorking.value) return
  pdfWorking.value = true
  try {
    await viewPdf(`/api/v1/maintenance/${id}/export-pdf`)
  } catch {
    store.currentError = 'Không thể tải PDF.'
  } finally {
    pdfWorking.value = false
  }
}
</script>

<template>
  <div class="mx-auto max-w-3xl space-y-6">
    <PageHeader :title="`Yêu cầu bảo trì #${id}`">
      <template #actions>
        <BaseButton variant="ghost" :disabled="pdfWorking" @click="onViewPdf">
          <AppIcon name="clipboard" :size="16" />
          In phiếu
        </BaseButton>
        <BaseButton variant="secondary" :disabled="pdfWorking" @click="onExportPdf">
          <AppIcon name="receipt" :size="16" />
          Xuất PDF
        </BaseButton>
        <RouterLink to="/maintenance">
          <BaseButton variant="secondary" icon="arrow-left">Yêu cầu</BaseButton>
        </RouterLink>
      </template>
      <template v-if="request">
        <BaseBadge :tone="maintenanceTone(request.status)">{{ maintenanceStatusLabel[request.status] ?? request.status }}</BaseBadge>
      </template>
    </PageHeader>

    <p v-if="store.currentError" class="rounded-lg bg-red-50 p-4 text-sm text-red-700">{{ store.currentError }}</p>
    <p v-else-if="loadFailed" class="rounded-lg bg-red-50 p-4 text-sm text-red-700">Không thể tải yêu cầu này.</p>
    <p v-else-if="store.currentLoading" class="text-sm text-slate-500">Đang tải...</p>

    <div v-else-if="request" class="space-y-6">
      <BaseCard :padded="false">
        <dl class="divide-y divide-slate-100 text-sm">
          <div class="flex items-center justify-between gap-4 px-5 py-3">
            <dt class="text-slate-500">Phòng</dt>
            <dd class="font-medium text-slate-800">Phòng #{{ request.roomId }}</dd>
          </div>
          <div class="flex items-center justify-between gap-4 px-5 py-3">
            <dt class="text-slate-500">Loại</dt>
            <dd class="text-slate-800">{{ categoryLabel(request.category) }}</dd>
          </div>
          <div class="flex items-center justify-between gap-4 px-5 py-3">
            <dt class="text-slate-500">Mức ưu tiên</dt>
            <dd class="uppercase text-slate-800">{{ maintenancePriorityLabel[request.priority as keyof typeof maintenancePriorityLabel] ?? request.priority }}</dd>
          </div>
          <div class="flex items-center justify-between gap-4 px-5 py-3">
            <dt class="text-slate-500">Mô tả</dt>
            <dd class="text-right text-slate-800">{{ request.description }}</dd>
          </div>
          <div class="flex items-center justify-between gap-4 px-5 py-3">
            <dt class="text-slate-500">Chi phí</dt>
            <dd class="text-slate-800">{{ request.cost === null ? '—' : formatVndWithSymbol(request.cost) }}</dd>
          </div>
          <div class="flex items-center justify-between gap-4 px-5 py-3">
            <dt class="text-slate-500">Tính phí cho khách thuê</dt>
            <dd class="text-slate-800">{{ request.chargeToTenant ? 'Có' : 'Không' }}</dd>
          </div>
          <div class="flex items-center justify-between gap-4 px-5 py-3">
            <dt class="text-slate-500">Lý do trạng thái</dt>
            <dd class="text-right text-slate-800">{{ request.statusReason ?? '—' }}</dd>
          </div>
          <div class="flex items-center justify-between gap-4 px-5 py-3">
            <dt class="text-slate-500">Đã xử lý lúc</dt>
            <dd class="text-slate-800">{{ request.resolvedAt ?? '—' }}</dd>
          </div>
          <div class="flex items-center justify-between gap-4 px-5 py-3">
            <dt class="text-slate-500">Đã tạo</dt>
            <dd class="text-slate-800">{{ request.createdAt }}</dd>
          </div>
        </dl>
      </BaseCard>

      <BaseCard v-if="canAssign || canStart || canComplete || canReject || canCancel || canCancelAsTenant">
        <h2 class="text-sm font-semibold text-slate-800">Thao tác</h2>

        <div class="mt-4 flex flex-wrap gap-3">
          <BaseButton v-if="canAssign" :disabled="acting" :loading="acting" @click="onAssign">Gán cho tôi</BaseButton>
          <BaseButton v-if="canStart" :disabled="acting" :loading="acting" @click="onStart">Bắt đầu xử lý</BaseButton>
          <BaseButton v-if="canReject" variant="danger" @click="onRejectCancel('reject')">Từ chối</BaseButton>
          <BaseButton v-if="canCancel || canCancelAsTenant" variant="secondary" @click="onRejectCancel('cancel')">
            Hủy yêu cầu
          </BaseButton>
        </div>

        <div v-if="canComplete" class="mt-4 rounded-lg border border-slate-200 p-4">
          <h3 class="text-sm font-semibold text-slate-700">Hoàn tất kèm chi phí</h3>
          <div class="mt-3 flex flex-wrap items-end gap-4">
            <BaseInput v-model="cost" label="Chi phí (VND)" type="number" min="0" step="1" placeholder="0" class="w-48" />
            <label class="flex items-center gap-2 pb-2 text-sm text-slate-600">
              <input
                v-model="chargeToTenant"
                type="checkbox"
                class="h-4 w-4 rounded border-slate-300 text-brand-600 focus:ring-brand-500"
              />
              Tính phí cho khách thuê
            </label>
            <BaseButton variant="secondary" :disabled="acting" :loading="acting" @click="onComplete">Hoàn tất</BaseButton>
          </div>
        </div>

        <div v-if="reasonTarget" class="mt-4 rounded-lg border border-slate-200 p-4">
          <BaseTextarea
            v-model="reason"
            label="Lý do (bắt buộc)"
            :rows="3"
            placeholder="Giải thích lý do..."
            maxlength="500"
          />
          <div class="mt-2 flex gap-3">
            <BaseButton :disabled="acting" :loading="acting" @click="confirmReason">Xác nhận</BaseButton>
            <BaseButton variant="ghost" @click="reasonTarget = null">Hủy</BaseButton>
          </div>
        </div>
      </BaseCard>
    </div>
  </div>
</template>