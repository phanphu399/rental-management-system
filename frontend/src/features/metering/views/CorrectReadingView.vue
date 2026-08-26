<script setup lang="ts">
import { computed, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { correctReading } from '../api'
import type { CorrectReadingPayload } from '../types'
import PageHeader from '@/core/ui/PageHeader.vue'
import BaseCard from '@/core/ui/BaseCard.vue'
import BaseButton from '@/core/ui/BaseButton.vue'
import BaseInput from '@/core/ui/BaseInput.vue'
import BaseTextarea from '@/core/ui/BaseTextarea.vue'

const route = useRoute()
const router = useRouter()

const buildingId = computed(() => Number(route.params.buildingId))
const roomId = computed(() => Number(route.params.roomId))
const meterId = computed(() => Number(route.params.meterId))
const readingId = computed(() => Number(route.params.id))
const backTo = computed(() => ({
  name: 'readings',
  params: { buildingId: buildingId.value, roomId: roomId.value, id: meterId.value }
}))

const form = ref<CorrectReadingPayload>({ correctedValue: '', reason: '' })
const submitted = ref(false)
const errorMessage = ref<string | null>(null)

async function onSubmit(): Promise<void> {
  if (submitted.value) return
  submitted.value = true
  errorMessage.value = null
  try {
    await correctReading(meterId.value, readingId.value, form.value)
    await router.replace(backTo.value)
  } catch (error) {
    errorMessage.value = error instanceof Error ? error.message : 'Không thể hiệu chỉnh chỉ số.'
  } finally {
    submitted.value = false
  }
}
</script>

<template>
  <div class="mx-auto max-w-xl space-y-6">
    <PageHeader title="Hiệu chỉnh chỉ số" :description="`Chỉ số #${readingId}.`" />

    <p v-if="errorMessage" class="rounded-lg bg-red-50 p-4 text-sm text-red-700">{{ errorMessage }}</p>

    <BaseCard>
      <form class="space-y-4" @submit.prevent="onSubmit">
        <BaseInput
          id="correctedValue"
          v-model="form.correctedValue"
          label="Giá trị đã hiệu chỉnh"
          type="text"
          inputmode="decimal"
          required
          pattern="\d{1,15}(\.\d{1,3})?"
        />
        <BaseTextarea id="reason" v-model="form.reason" label="Lý do" required maxlength="500" :rows="3" />

        <div class="flex items-center justify-between pt-2">
          <RouterLink :to="backTo" class="text-sm text-slate-600 hover:underline">Hủy</RouterLink>
          <BaseButton type="submit" :disabled="submitted" :loading="submitted">
            {{ submitted ? 'Đang lưu...' : 'Lưu hiệu chỉnh' }}
          </BaseButton>
        </div>
      </form>
    </BaseCard>
  </div>
</template>