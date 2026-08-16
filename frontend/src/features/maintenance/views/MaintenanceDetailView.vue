<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { useRoute } from 'vue-router'
import { useAuthStore } from '@/features/auth/authStore'
import { useMaintenanceStore } from '../store'
import type { MaintenanceStatus } from '../types'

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

function formatVnd(value: string | null): string {
  return value === null ? '—' : `${Number(value).toLocaleString('en-US')} VND`
}

function categoryLabel(value: string): string {
  return value.split('_').map((word) => word.charAt(0) + word.slice(1).toLowerCase()).join(' ')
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
    store.currentError = 'A reason is required.'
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
</script>

<template>
  <main class="min-h-screen bg-slate-50">
    <div class="mx-auto max-w-3xl px-4 py-8">
      <div class="flex items-center justify-between">
        <div>
          <h1 class="text-2xl font-bold text-slate-800">Maintenance request #{{ id }}</h1>
        </div>
        <RouterLink
          to="/maintenance"
          class="rounded bg-slate-800 px-4 py-2 text-sm font-medium text-white hover:bg-slate-700"
        >
          Back to list
        </RouterLink>
      </div>

      <p v-if="store.currentError" class="mt-4 p-3 bg-red-50 text-red-700 rounded">{{ store.currentError }}</p>
      <p v-else-if="loadFailed" class="mt-4 p-3 bg-red-50 text-red-700 rounded">Unable to load this request.</p>
      <p v-else-if="store.currentLoading" class="mt-6 text-slate-500">Loading...</p>

      <div v-else-if="request" class="mt-6 space-y-6">
        <section class="overflow-hidden rounded-lg bg-white shadow">
          <div class="flex items-center justify-between border-b border-slate-200 px-4 py-3">
            <span class="text-sm font-semibold text-slate-800">Details</span>
            <span class="inline-block rounded bg-slate-100 px-2 py-0.5 text-xs font-medium text-slate-600 uppercase">
              {{ request.status }}
            </span>
          </div>
          <dl class="divide-y divide-slate-100 text-sm">
            <div class="flex justify-between px-4 py-3">
              <dt class="text-slate-500">Room</dt>
              <dd class="font-medium text-slate-800">Room #{{ request.roomId }}</dd>
            </div>
            <div class="flex justify-between px-4 py-3">
              <dt class="text-slate-500">Category</dt>
              <dd class="text-slate-800">{{ categoryLabel(request.category) }}</dd>
            </div>
            <div class="flex justify-between px-4 py-3">
              <dt class="text-slate-500">Priority</dt>
              <dd class="uppercase text-slate-800">{{ request.priority }}</dd>
            </div>
            <div class="flex justify-between px-4 py-3">
              <dt class="text-slate-500">Description</dt>
              <dd class="text-right text-slate-800">{{ request.description }}</dd>
            </div>
            <div class="flex justify-between px-4 py-3">
              <dt class="text-slate-500">Cost</dt>
              <dd class="text-slate-800">{{ formatVnd(request.cost) }}</dd>
            </div>
            <div class="flex justify-between px-4 py-3">
              <dt class="text-slate-500">Charge to tenant</dt>
              <dd class="text-slate-800">{{ request.chargeToTenant ? 'Yes' : 'No' }}</dd>
            </div>
            <div class="flex justify-between px-4 py-3">
              <dt class="text-slate-500">Status reason</dt>
              <dd class="text-right text-slate-800">{{ request.statusReason ?? '—' }}</dd>
            </div>
            <div class="flex justify-between px-4 py-3">
              <dt class="text-slate-500">Resolved at</dt>
              <dd class="text-slate-800">{{ request.resolvedAt ?? '—' }}</dd>
            </div>
            <div class="flex justify-between px-4 py-3">
              <dt class="text-slate-500">Created</dt>
              <dd class="text-slate-800">{{ request.createdAt }}</dd>
            </div>
          </dl>
        </section>

        <section v-if="canAssign || canStart || canComplete || canReject || canCancel || canCancelAsTenant" class="rounded-lg bg-white p-6 shadow">
          <h2 class="text-sm font-semibold text-slate-800">Actions</h2>

          <div class="mt-4 flex flex-wrap gap-3">
            <button v-if="canAssign" type="button" class="rounded bg-slate-800 px-4 py-2 text-sm font-medium text-white hover:bg-slate-700 disabled:opacity-50" :disabled="acting" @click="onAssign">
              {{ acting ? 'Working...' : 'Assign to me' }}
            </button>
            <button v-if="canStart" type="button" class="rounded bg-slate-800 px-4 py-2 text-sm font-medium text-white hover:bg-slate-700 disabled:opacity-50" :disabled="acting" @click="onStart">
              {{ acting ? 'Working...' : 'Start work' }}
            </button>
            <button v-if="canReject" type="button" class="rounded bg-red-600 px-4 py-2 text-sm font-medium text-white hover:bg-red-700" @click="onRejectCancel('reject')">
              Reject
            </button>
            <button v-if="canCancel || canCancelAsTenant" type="button" class="rounded bg-slate-500 px-4 py-2 text-sm font-medium text-white hover:bg-slate-600" @click="onRejectCancel('cancel')">
              Cancel request
            </button>
          </div>

          <div v-if="canComplete" class="mt-4 rounded border border-slate-200 p-4">
            <h3 class="text-sm font-semibold text-slate-700">Complete with cost</h3>
            <div class="mt-2 flex flex-wrap items-end gap-4">
              <div>
                <label class="block text-sm text-slate-600">Cost (VND)</label>
                <input v-model="cost" type="number" min="0" step="1" class="mt-1 rounded border border-slate-300 px-3 py-2 text-sm" placeholder="0" />
              </div>
              <label class="flex items-center gap-2 pb-2 text-sm text-slate-600">
                <input v-model="chargeToTenant" type="checkbox" class="h-4 w-4" />
                Charge to tenant
              </label>
              <button type="button" class="rounded bg-emerald-700 px-4 py-2 text-sm font-medium text-white hover:bg-emerald-600 disabled:opacity-50" :disabled="acting" @click="onComplete">
                {{ acting ? 'Working...' : 'Complete' }}
              </button>
            </div>
          </div>

          <div v-if="reasonTarget" class="mt-4 rounded border border-slate-200 p-4">
            <label class="block text-sm text-slate-600">Reason (required)</label>
            <textarea v-model="reason" rows="3" class="mt-1 w-full rounded border border-slate-300 px-3 py-2 text-sm" placeholder="Explain why..."></textarea>
            <div class="mt-2 flex gap-3">
              <button type="button" class="rounded bg-slate-800 px-4 py-2 text-sm font-medium text-white hover:bg-slate-700 disabled:opacity-50" :disabled="acting" @click="confirmReason">
                Confirm
              </button>
              <button type="button" class="rounded bg-slate-200 px-4 py-2 text-sm font-medium text-slate-700 hover:bg-slate-300" @click="reasonTarget = null">
                Cancel
              </button>
            </div>
          </div>
        </section>
      </div>
    </div>
  </main>
</template>