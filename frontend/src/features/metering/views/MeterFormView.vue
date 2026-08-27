<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { getMeter } from '../api'
import { useMeteringStore } from '../store'
import type { CreateMeterPayload, MeterType, ReadingSource } from '../types'
import { meterTypeLabel, readingSourceLabel } from '@/core/ui/status'
import PageHeader from '@/core/ui/PageHeader.vue'
import BaseCard from '@/core/ui/BaseCard.vue'
import BaseButton from '@/core/ui/BaseButton.vue'
import BaseInput from '@/core/ui/BaseInput.vue'
import BaseSelect from '@/core/ui/BaseSelect.vue'

const route = useRoute()
const router = useRouter()
const store = useMeteringStore()

const buildingId = computed(() => Number(route.params.buildingId))
const roomId = computed(() => Number(route.params.roomId))
const editingId = computed(() => (typeof route.params.id === 'string' ? Number(route.params.id) : undefined))
const isEdit = computed(() => editingId.value !== undefined)
const backTo = computed(() => ({ name: 'meters', params: { buildingId: buildingId.value, roomId: roomId.value } }))

const meterTypes: MeterType[] = ['ELECTRICITY', 'WATER']
const readingSources: ReadingSource[] = ['MANUAL', 'IMPORTED', 'ESTIMATED']

const form = ref<CreateMeterPayload>({
  roomId: 0,
  meterType: 'ELECTRICITY',
  serialNumber: '',
  installedAt: new Date().toISOString().slice(0, 10),
  initialReadingValue: undefined,
  initialReadingDate: undefined,
  initialReadingSource: 'MANUAL'
})
const submitted = ref(false)
const loadFailed = ref(false)

onMounted(async () => {
  form.value.roomId = roomId.value
  if (!isEdit.value) return
  try {
    const meter = await getMeter(editingId.value as number)
    form.value.serialNumber = meter.serialNumber
    form.value.meterType = meter.meterType
    form.value.installedAt = meter.installedAt
  } catch {
    loadFailed.value = true
  }
})

async function onSubmit(): Promise<void> {
  if (submitted.value) return
  submitted.value = true
  try {
    await store.save(roomId.value, form.value, editingId.value)
    await router.replace(backTo.value)
  } catch {
    // error surfaced through store.errorMessage
  } finally {
    submitted.value = false
  }
}
</script>

<template>
  <div class="mx-auto max-w-xl space-y-6">
    <PageHeader :title="isEdit ? 'Sửa đồng hồ' : 'Thêm đồng hồ'" :description="`Phòng #${roomId}.`" />

    <p v-if="loadFailed" class="rounded-lg bg-red-50 p-4 text-sm text-red-700">Không thể tải thông tin đồng hồ.</p>
    <p v-else-if="store.errorMessage" class="rounded-lg bg-red-50 p-4 text-sm text-red-700">{{ store.errorMessage }}</p>

    <BaseCard v-else>
      <form class="space-y-4" @submit.prevent="onSubmit">
        <div class="grid grid-cols-1 gap-4 sm:grid-cols-2">
          <BaseSelect id="meterType" v-model="form.meterType" label="Loại" required :disabled="isEdit">
            <option v-for="type in meterTypes" :key="type" :value="type">{{ meterTypeLabel[type] }}</option>
          </BaseSelect>
          <BaseInput id="installedAt" v-model="form.installedAt" label="Ngày lắp đặt" type="date" required :disabled="isEdit" />
        </div>
        <BaseInput id="serialNumber" v-model="form.serialNumber" label="Số sê-ri" type="text" required maxlength="100" />

        <fieldset v-if="!isEdit" class="space-y-4 rounded-lg border border-slate-200 p-4">
          <legend class="text-sm font-medium text-slate-700">Chỉ số ban đầu (tùy chọn)</legend>
          <div class="grid grid-cols-1 gap-4 sm:grid-cols-2">
            <BaseInput
              id="initialReadingValue"
              v-model="form.initialReadingValue"
              label="Giá trị"
              type="text"
              inputmode="decimal"
              pattern="\d{1,15}(\.\d{1,3})?"
            />
            <BaseInput id="initialReadingDate" v-model="form.initialReadingDate" label="Ngày ghi chỉ số" type="date" />
          </div>
          <BaseSelect id="initialReadingSource" v-model="form.initialReadingSource" label="Nguồn">
            <option v-for="source in readingSources" :key="source" :value="source">{{ readingSourceLabel[source] }}</option>
          </BaseSelect>
        </fieldset>

        <div class="flex items-center justify-between pt-2">
          <RouterLink :to="backTo" class="text-sm text-slate-600 hover:underline">Hủy</RouterLink>
          <BaseButton type="submit" :disabled="submitted" :loading="submitted">
            {{ submitted ? 'Đang lưu...' : isEdit ? 'Lưu thay đổi' : 'Tạo đồng hồ' }}
          </BaseButton>
        </div>
      </form>
    </BaseCard>
  </div>
</template>