<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { formatVndWithSymbol } from '@/core/money'
import { getContract } from '../api'
import { useContractsStore } from '../store'
import type { Contract } from '../types'
import PageHeader from '@/core/ui/PageHeader.vue'
import BaseCard from '@/core/ui/BaseCard.vue'
import BaseButton from '@/core/ui/BaseButton.vue'
import BaseInput from '@/core/ui/BaseInput.vue'
import BaseTextarea from '@/core/ui/BaseTextarea.vue'

const route = useRoute()
const router = useRouter()
const store = useContractsStore()

const contractId = computed(() => Number(route.params.id))
const backTo = computed(() => ({ name: 'contracts' }))

const contract = ref<Contract | null>(null)
const terminationDate = ref('')
const reason = ref('')
const loadFailed = ref(false)
const submitted = ref(false)

onMounted(async () => {
  try {
    contract.value = await getContract(contractId.value)
    terminationDate.value = new Date().toISOString().slice(0, 10)
  } catch {
    loadFailed.value = true
  }
})

async function onSubmit(): Promise<void> {
  if (submitted.value) return
  if (!terminationDate.value || !reason.value.trim()) return
  submitted.value = true
  try {
    await store.terminate(contractId.value, {
      terminationDate: terminationDate.value,
      reason: reason.value.trim()
    })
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
    <PageHeader title="Chấm dứt hợp đồng" />

    <p v-if="loadFailed" class="rounded-lg bg-red-50 p-4 text-sm text-red-700">Không thể tải thông tin hợp đồng.</p>
    <p v-else-if="store.errorMessage" class="rounded-lg bg-red-50 p-4 text-sm text-red-700">{{ store.errorMessage }}</p>

    <BaseCard v-else-if="contract">
      <form class="space-y-4" @submit.prevent="onSubmit">
        <div class="rounded-lg bg-slate-50 p-3 text-sm text-slate-700">
          Phòng #{{ contract.roomId }} &middot; {{ contract.startDate }} &rarr; {{ contract.endDate }} &middot;
          {{ formatVndWithSymbol(contract.rentAmount) }}/tháng
        </div>

        <BaseInput id="terminationDate" v-model="terminationDate" label="Ngày chấm dứt" type="date" required />
        <p class="-mt-2 text-xs text-slate-400">Phải nằm trong thời hạn hợp đồng.</p>

        <BaseTextarea id="reason" v-model="reason" label="Lý do" required maxlength="500" :rows="3" />

        <div class="flex items-center justify-between pt-2">
          <RouterLink :to="backTo" class="text-sm text-slate-600 hover:underline">Hủy</RouterLink>
          <BaseButton type="submit" variant="danger" :disabled="submitted" :loading="submitted">
            {{ submitted ? 'Đang chấm dứt...' : 'Chấm dứt hợp đồng' }}
          </BaseButton>
        </div>
      </form>
    </BaseCard>
  </div>
</template>