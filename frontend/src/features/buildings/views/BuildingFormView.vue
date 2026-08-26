<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { getBuilding } from '../api'
import { useBuildingsStore } from '../store'
import type { SaveBuildingPayload } from '../types'
import PageHeader from '@/core/ui/PageHeader.vue'
import BaseCard from '@/core/ui/BaseCard.vue'
import BaseInput from '@/core/ui/BaseInput.vue'
import BaseButton from '@/core/ui/BaseButton.vue'

const route = useRoute()
const router = useRouter()
const store = useBuildingsStore()

const editingId = computed(() => (typeof route.params.id === 'string' ? Number(route.params.id) : undefined))
const isEdit = computed(() => editingId.value !== undefined)

const form = ref<SaveBuildingPayload>({
  name: '',
  addressLine1: '',
  ward: '',
  district: '',
  city: ''
})
const submitted = ref(false)
const loadFailed = ref(false)

onMounted(async () => {
  if (!isEdit.value) return
  try {
    const building = await getBuilding(editingId.value as number)
    form.value = {
      name: building.name,
      addressLine1: building.addressLine1,
      ward: building.ward,
      district: building.district,
      city: building.city,
      status: building.status
    }
  } catch {
    loadFailed.value = true
  }
})

async function onSubmit(): Promise<void> {
  if (submitted.value) return
  submitted.value = true
  try {
    await store.save(form.value, editingId.value)
    await router.replace({ name: 'buildings' })
  } catch {
    // error surfaced through store.errorMessage
  } finally {
    submitted.value = false
  }
}
</script>

<template>
  <div class="mx-auto max-w-lg space-y-6">
    <PageHeader
      :title="isEdit ? 'Sửa tòa nhà' : 'Thêm tòa nhà'"
      description="Quyền sở hữu tòa nhà được gán tự động cho tài khoản của bạn."
    />

    <p v-if="loadFailed" class="rounded-lg bg-red-50 p-4 text-sm text-red-700">Không thể tải thông tin tòa nhà.</p>
    <p v-else-if="store.errorMessage" class="rounded-lg bg-red-50 p-4 text-sm text-red-700">{{ store.errorMessage }}</p>

    <BaseCard v-else>
      <form class="space-y-4" @submit.prevent="onSubmit">
        <BaseInput id="name" v-model="form.name" label="Tên" required maxlength="255" />
        <BaseInput id="addressLine1" v-model="form.addressLine1" label="Địa chỉ" required maxlength="255" />
        <div class="grid grid-cols-1 gap-4 sm:grid-cols-3">
          <BaseInput id="ward" v-model="form.ward" label="Phường/Xã" required maxlength="100" />
          <BaseInput id="district" v-model="form.district" label="Quận/Huyện" required maxlength="100" />
          <BaseInput id="city" v-model="form.city" label="Thành phố" required maxlength="100" />
        </div>
        <div class="flex items-center justify-between pt-2">
          <RouterLink :to="{ name: 'buildings' }" class="text-sm font-medium text-slate-500 hover:text-slate-700">
            Hủy
          </RouterLink>
          <BaseButton type="submit" :loading="submitted" icon="check">
            {{ isEdit ? 'Lưu thay đổi' : 'Tạo tòa nhà' }}
          </BaseButton>
        </div>
      </form>
    </BaseCard>
  </div>
</template>