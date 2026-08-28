<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { createReading, getMeter, getReading, listReadings, updateReading } from '../api'
import type { CreateReadingPayload, Meter, MeterReading, ReadingSource } from '../types'
import { readingSourceLabel, meterTypeLabel } from '@/core/ui/status'
import PageHeader from '@/core/ui/PageHeader.vue'
import BaseCard from '@/core/ui/BaseCard.vue'
import BaseButton from '@/core/ui/BaseButton.vue'
import BaseInput from '@/core/ui/BaseInput.vue'
import BaseSelect from '@/core/ui/BaseSelect.vue'
import BaseTextarea from '@/core/ui/BaseTextarea.vue'

const route = useRoute()
const router = useRouter()

const buildingId = computed(() => Number(route.params.buildingId))
const roomId = computed(() => Number(route.params.roomId))
const meterId = computed(() => Number(route.params.meterId))
const editingId = computed(() => (typeof route.params.id === 'string' ? Number(route.params.id) : undefined))
const isEdit = computed(() => editingId.value !== undefined)
const backTo = computed(() => ({
  name: 'readings',
  params: { buildingId: buildingId.value, roomId: roomId.value, id: meterId.value }
}))

const readingSources: ReadingSource[] = ['MANUAL', 'IMPORTED', 'ESTIMATED']

const form = ref<CreateReadingPayload>({
  readingDate: new Date().toISOString().slice(0, 10),
  billingPeriod: new Date().toISOString().slice(0, 7),
  value: '',
  source: 'MANUAL',
  note: null
})
const meter = ref<Meter | null>(null)
const latestReading = ref<MeterReading | null>(null)
const submitted = ref(false)
const loadFailed = ref(false)
const errorMessage = ref<string | null>(null)

/** The most recent reading known for this meter, used as context for the new value. */
function pickLatest(readings: MeterReading[]): MeterReading | null {
  if (readings.length === 0) return null
  return readings.reduce((best, r) =>
    r.billingPeriod > best.billingPeriod ||
    (r.billingPeriod === best.billingPeriod && r.readingDate > best.readingDate)
      ? r
      : best
  )
}

onMounted(async () => {
  try {
    const [meterResult, readings] = await Promise.all([getMeter(meterId.value), listReadings(meterId.value)])
    meter.value = meterResult
    latestReading.value = pickLatest(readings)

    if (isEdit.value) {
      const reading = await getReading(meterId.value, editingId.value as number)
      form.value = {
        readingDate: reading.readingDate,
        billingPeriod: reading.billingPeriod,
        value: reading.value,
        source: reading.source,
        note: reading.note
      }
    }
  } catch {
    loadFailed.value = true
  }
})

const previousValue = computed(() => (latestReading.value ? latestReading.value.value : null))
const previousPeriod = computed(() => latestReading.value?.billingPeriod ?? null)
const previousReadingDate = computed(() => latestReading.value?.readingDate ?? null)

const valueErrors = computed<string[]>(() => {
  const errors: string[] = []
  const raw = (form.value.value ?? '').trim()
  if (raw === '') return errors
  const normalized = raw.replace(/,/g, '.')
  if (!/^\d{1,15}(\.\d{1,3})?$/.test(normalized)) {
    errors.push('Giá trị không hợp lệ: tối đa 15 chữ số nguyên và 3 chữ số thập phân.')
    return errors
  }
  if (previousValue.value !== null) {
    const prev = Number(previousValue.value)
    const cur = Number(normalized)
    if (!Number.isNaN(prev) && !Number.isNaN(cur) && cur < prev) {
      errors.push(`Giá trị mới (${normalized}) nhỏ hơn chỉ số kỳ trước (${previousValue.value}).`)
    }
  }
  return errors
})

const canSubmit = computed(() => valueErrors.value.length === 0)

async function onSubmit(): Promise<void> {
  if (submitted.value || !canSubmit.value) return
  submitted.value = true
  errorMessage.value = null
  try {
    if (editingId.value !== undefined) {
      await updateReading(meterId.value, editingId.value, form.value)
    } else {
      await createReading(meterId.value, form.value)
    }
    await router.replace(backTo.value)
  } catch (error) {
    errorMessage.value = error instanceof Error ? error.message : 'Không thể lưu chỉ số.'
  } finally {
    submitted.value = false
  }
}
</script>

<template>
  <div class="mx-auto max-w-xl space-y-6">
    <PageHeader
      :title="isEdit ? 'Sửa chỉ số' : 'Thêm chỉ số'"
      :description="meter ? `${meterTypeLabel[meter.meterType]} · Số ${meter.serialNumber}` : `Đồng hồ #${meterId}.`"
    />

    <p v-if="loadFailed" class="rounded-lg bg-red-50 p-4 text-sm text-red-700">Không thể tải thông tin chỉ số.</p>
    <p v-else-if="errorMessage" class="rounded-lg bg-red-50 p-4 text-sm text-red-700">{{ errorMessage }}</p>

    <BaseCard v-else>
      <form class="space-y-4" @submit.prevent="onSubmit">
        <div class="grid grid-cols-1 gap-4 sm:grid-cols-2">
          <BaseInput id="readingDate" v-model="form.readingDate" label="Ngày ghi chỉ số" type="date" required />
          <BaseInput id="billingPeriod" v-model="form.billingPeriod" label="Kỳ thanh toán" type="month" required />
        </div>
        <div class="grid grid-cols-1 gap-4 sm:grid-cols-2">
          <div>
            <BaseInput
              id="value"
              v-model="form.value"
              label="Giá trị đồng hồ"
              type="text"
              inputmode="decimal"
              required
              pattern="\d{1,15}(\.\d{1,3})?"
            />
            <div
              v-if="previousValue !== null"
              class="mt-2 rounded-lg border border-slate-200 bg-slate-50 px-3 py-2 text-sm text-slate-600"
            >
              Chỉ số kỳ trước ở mức
              <strong class="text-slate-800">{{ previousValue }}</strong>
              <span v-if="previousPeriod" class="text-slate-400">(kỳ {{ previousPeriod }}{{ previousReadingDate ? ` · ${previousReadingDate}` : '' }})</span>
            </div>
            <p v-for="err in valueErrors" :key="err" class="mt-2 text-sm text-red-600">{{ err }}</p>
          </div>
          <BaseSelect id="source" v-model="form.source" label="Nguồn" required>
            <option v-for="source in readingSources" :key="source" :value="source">{{ readingSourceLabel[source] }}</option>
          </BaseSelect>
        </div>
        <BaseTextarea id="note" v-model="form.note" label="Ghi chú (tùy chọn)" :rows="3" maxlength="500" />

        <div class="flex items-center justify-between pt-2">
          <RouterLink :to="backTo" class="text-sm text-slate-600 hover:underline">Hủy</RouterLink>
          <BaseButton type="submit" :disabled="submitted || !canSubmit" :loading="submitted">
            {{ submitted ? 'Đang lưu...' : isEdit ? 'Lưu thay đổi' : 'Tạo chỉ số' }}
          </BaseButton>
        </div>
      </form>
    </BaseCard>
  </div>
</template>