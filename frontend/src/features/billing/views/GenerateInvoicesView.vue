<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { formatVndWithSymbol } from '@/core/money'
import { listBuildings } from '@/features/buildings/api'
import { useBillingStore } from '../store'
import type { Building } from '@/features/buildings/types'
import PageHeader from '@/core/ui/PageHeader.vue'
import BaseCard from '@/core/ui/BaseCard.vue'
import BaseButton from '@/core/ui/BaseButton.vue'
import BaseInput from '@/core/ui/BaseInput.vue'
import BaseSelect from '@/core/ui/BaseSelect.vue'

const store = useBillingStore()

const now = new Date()
const defaultMonth = `${now.getFullYear()}-${String(now.getMonth() + 1).padStart(2, '0')}`
const billingPeriod = ref(defaultMonth)
const buildingId = ref<number | undefined>(undefined)
const buildings = ref<Building[]>([])
const submitted = ref(false)

const result = computed(() => store.lastGenerate)
const hasFailures = computed(() => (result.value?.failed.length ?? 0) > 0)

function currentMonthLabel(): string {
  const d = new Date()
  return `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}`
}

onMounted(() => {
  listBuildings(0, 100)
    .then((page) => {
      buildings.value = page.content
    })
    .catch(() => {
      // building options are non-fatal
    })
})

async function onSubmit(): Promise<void> {
  if (submitted.value) return
  submitted.value = true
  try {
    await store.generate({
      billingPeriod: billingPeriod.value,
      buildingId: buildingId.value
    })
  } catch {
    // error surfaced through store.errorMessage
  } finally {
    submitted.value = false
  }
}
</script>

<template>
  <div class="mx-auto max-w-4xl space-y-6">
    <PageHeader title="Tạo hóa đơn" description="Lập hóa đơn hàng tháng (idempotent) cho các hợp đồng đang hoạt động.">
      <template #actions>
        <RouterLink to="/invoices">
          <BaseButton variant="secondary" icon="arrow-left">Hóa đơn</BaseButton>
        </RouterLink>
      </template>
    </PageHeader>

    <p v-if="store.errorMessage" class="rounded-lg bg-red-50 p-4 text-sm text-red-700">{{ store.errorMessage }}</p>

    <BaseCard>
      <form class="space-y-4" @submit.prevent="onSubmit">
        <div class="grid grid-cols-1 gap-4 sm:grid-cols-2">
          <BaseInput
            id="billingPeriod"
            v-model="billingPeriod"
            label="Kỳ thanh toán"
            type="month"
            :max="currentMonthLabel()"
            required
          />
          <BaseSelect id="buildingId" v-model="buildingId" label="Tòa nhà">
            <option :value="undefined">Tất cả tòa nhà</option>
            <option v-for="building in buildings" :key="building.id" :value="building.id">{{ building.name }}</option>
          </BaseSelect>
        </div>
        <div class="flex items-center justify-end">
          <BaseButton type="submit" icon="zap" :disabled="submitted" :loading="submitted">
            {{ submitted ? 'Đang tạo...' : 'Tạo' }}
          </BaseButton>
        </div>
      </form>
    </BaseCard>

    <template v-if="result">
      <BaseCard :padded="false">
        <h2 class="border-b border-slate-100 px-5 py-4 text-sm font-semibold uppercase tracking-wide text-slate-500">
          Đã tạo — {{ result.billingPeriod }}
        </h2>
        <p v-if="result.generated.length === 0" class="px-5 py-4 text-sm text-slate-500">Không có hóa đơn nào được tạo.</p>
        <div v-else class="overflow-x-auto">
          <table class="min-w-full divide-y divide-slate-200 text-sm">
            <thead class="bg-slate-50 text-left text-xs uppercase tracking-wide text-slate-500">
              <tr>
                <th class="px-5 py-2.5">Hóa đơn</th>
                <th class="px-5 py-2.5">Hợp đồng</th>
                <th class="px-5 py-2.5">Phòng</th>
                <th class="px-5 py-2.5">Tổng</th>
                <th class="px-5 py-2.5"></th>
              </tr>
            </thead>
            <tbody class="divide-y divide-slate-100">
              <tr v-for="summary in result.generated" :key="summary.id" class="hover:bg-slate-50">
                <td class="px-5 py-2.5 font-medium text-slate-800">#{{ summary.id }}</td>
                <td class="px-5 py-2.5 text-slate-600">#{{ summary.contractId }}</td>
                <td class="px-5 py-2.5 text-slate-600">Phòng #{{ summary.roomId }}</td>
                <td class="px-5 py-2.5 text-slate-600">{{ formatVndWithSymbol(summary.total) }}</td>
                <td class="px-5 py-2.5 text-right">
                  <RouterLink
                    :to="{ name: 'invoice-detail', params: { id: summary.id } }"
                    class="font-medium text-brand-600 hover:underline"
                  >
                    Xem
                  </RouterLink>
                </td>
              </tr>
            </tbody>
          </table>
        </div>
      </BaseCard>

      <BaseCard>
        <h2 class="text-sm font-semibold uppercase tracking-wide text-slate-500">Bỏ qua</h2>
        <p v-if="result.skipped.length === 0" class="mt-2 text-sm text-slate-500">Không có hóa đơn nào bị bỏ qua.</p>
        <ul v-else class="mt-2 space-y-1 text-sm text-slate-600">
          <li v-for="(skip, index) in result.skipped" :key="`${skip.contractId}-${index}`">
            Hợp đồng #{{ skip.contractId }}, phòng #{{ skip.roomId }} — {{ skip.reason }}
          </li>
        </ul>
      </BaseCard>

      <BaseCard>
        <h2 class="text-sm font-semibold uppercase tracking-wide text-slate-500">Lỗi</h2>
        <p v-if="result.failed.length === 0" class="mt-2 text-sm text-slate-500">Không có lỗi nào.</p>
        <ul v-else class="mt-2 space-y-1 text-sm">
          <li
            v-for="(fail, index) in result.failed"
            :key="`${fail.contractId}-${index}`"
            class="rounded bg-red-50 p-2 text-red-700"
          >
            <span class="font-medium">Hợp đồng #{{ fail.contractId }}, phòng #{{ fail.roomId }}</span>
            <span v-if="fail.code === 'BILLING_DATA_INCOMPLETE'" class="ml-2 font-semibold">
              — Billing data incomplete
            </span>
            <span v-else class="ml-2">— {{ fail.code }}</span>
            <p class="mt-1 text-red-600">{{ fail.message }}</p>
          </li>
        </ul>
      </BaseCard>
    </template>
  </div>
</template>