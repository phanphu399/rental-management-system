<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { getMeter } from '../api'
import { useMeteringStore } from '../store'
import type { ReadingSource, ReplaceMeterPayload } from '../types'
import { readingSourceLabel } from '@/core/ui/status'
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
const meterId = computed(() => Number(route.params.id))
const backTo = computed(() => ({ name: 'meters', params: { buildingId: buildingId.value, roomId: roomId.value } }))

const readingSources: ReadingSource[] = ['MANUAL', 'IMPORTED', 'ESTIMATED']

const form = ref<ReplaceMeterPayload>({
  closingReadingDate: new Date().toISOString().slice(0, 10),
  closingReadingValue: '',
  closingReadingSource: 'MANUAL',
  newSerialNumber: '',
  newInstalledAt: new Date().toISOString().slice(0, 10),
  initialReadingValue: undefined,
  initialReadingDate: undefined,
  initialReadingSource: 'MANUAL'
})
const submitted = ref(false)
const loadFailed = ref(false)
const replaced = ref(false)

onMounted(() => {
  getMeter(meterId.value).catch(() => {
    loadFailed.value = true
  })
})

async function onSubmit(): Promise<void> {
  if (submitted.value) return
  submitted.value = true
  try {
    await store.replace(roomId.value, meterId.value, form.value)
    replaced.value = true
  } catch {
    // error surfaced through store.errorMessage
  } finally {
    submitted.value = false
  }
}
</script>

<template>
  <div class="mx-auto max-w-xl space-y-6">
    <PageHeader title="Thay đồng hồ" :description="`Phòng #${roomId}, đồng hồ #${meterId}.`" />

    <p v-if="loadFailed" class="rounded-lg bg-red-50 p-4 text-sm text-red-700">Không thể tải thông tin đồng hồ.</p>
    <p v-else-if="replaced" class="rounded-lg bg-emerald-50 p-4 text-sm text-emerald-800">
      Đã thay đồng hồ thành công.
      <RouterLink :to="backTo" class="ml-1 font-medium text-emerald-700 hover:underline">Quay lại danh sách đồng hồ</RouterLink>
    </p>
    <p v-else-if="store.errorMessage" class="rounded-lg bg-red-50 p-4 text-sm text-red-700">{{ store.errorMessage }}</p>

    <BaseCard v-else>
      <form class="space-y-5" @submit.prevent="onSubmit">
        <fieldset class="space-y-4 rounded-lg border border-slate-200 p-4">
          <legend class="px-1 text-sm font-medium text-slate-700">Chỉ số chốt (đồng hồ cũ, bắt buộc)</legend>
          <div class="grid grid-cols-1 gap-4 sm:grid-cols-2">
            <BaseInput id="closingReadingDate" v-model="form.closingReadingDate" label="Ngày" type="date" required />
            <BaseInput
              id="closingReadingValue"
              v-model="form.closingReadingValue"
              label="Giá trị"
              type="text"
              inputmode="decimal"
              required
              pattern="\d{1,15}(\.\d{1,3})?"
            />
          </div>
          <BaseSelect id="closingReadingSource" v-model="form.closingReadingSource" label="Nguồn" required>
            <option v-for="source in readingSources" :key="source" :value="source">{{ readingSourceLabel[source] }}</option>
          </BaseSelect>
        </fieldset>

        <div class="grid grid-cols-1 gap-4 sm:grid-cols-2">
          <BaseInput id="newSerialNumber" v-model="form.newSerialNumber" label="Số sê-ri mới" type="text" required maxlength="100" />
          <BaseInput id="newInstalledAt" v-model="form.newInstalledAt" label="Ngày lắp đặt" type="date" required />
        </div>

        <fieldset class="space-y-4 rounded-lg border border-slate-200 p-4">
          <legend class="px-1 text-sm font-medium text-slate-700">Chỉ số khởi đầu (đồng hồ mới, tùy chọn)</legend>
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
            {{ submitted ? 'Đang thay...' : 'Thay đồng hồ' }}
          </BaseButton>
        </div>
      </form>
    </BaseCard>
  </div>
</template>