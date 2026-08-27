<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { getRoom } from '../api'
import { useRoomsStore } from '../store'
import type { RoomType, SaveRoomPayload } from '../types'
import { roomTypeLabel } from '@/core/ui/status'
import PageHeader from '@/core/ui/PageHeader.vue'
import BaseCard from '@/core/ui/BaseCard.vue'
import BaseInput from '@/core/ui/BaseInput.vue'
import BaseSelect from '@/core/ui/BaseSelect.vue'
import BaseButton from '@/core/ui/BaseButton.vue'

const route = useRoute()
const router = useRouter()
const store = useRoomsStore()

const editingId = computed(() => (typeof route.params.id === 'string' ? Number(route.params.id) : undefined))
const isEdit = computed(() => editingId.value !== undefined)
const buildingId = ref<number | null>(null)
const backTo = computed(() =>
  buildingId.value !== null
    ? { name: 'rooms', params: { buildingId: buildingId.value } }
    : { name: 'buildings' }
)

const roomTypes: RoomType[] = ['BEDROOM', 'STUDIO', 'APARTMENT', 'OFFICE', 'OTHER']

const form = ref<SaveRoomPayload>({
  roomCode: '',
  floor: 1,
  roomType: 'BEDROOM',
  area: null,
  basePrice: '',
  hasWater: false,
  hasElectricity: false,
  hasInternet: false
})
const submitted = ref(false)
const loadFailed = ref(false)

onMounted(async () => {
  const routeBuildingId = Number(route.params.buildingId)
  buildingId.value = Number.isFinite(routeBuildingId) && routeBuildingId > 0 ? routeBuildingId : null
  if (!isEdit.value) return
  try {
    const room = await getRoom(editingId.value as number)
    buildingId.value = room.buildingId
    form.value = {
      roomCode: room.roomCode,
      floor: room.floor,
      roomType: room.roomType,
      area: room.area,
      basePrice: room.basePrice,
      hasWater: room.hasWater,
      hasElectricity: room.hasElectricity,
      hasInternet: room.hasInternet,
      roomStatus: room.status
    }
  } catch {
    loadFailed.value = true
  }
})

async function onSubmit(): Promise<void> {
  if (submitted.value) return
  if (buildingId.value === null) return
  submitted.value = true
  try {
    await store.save(buildingId.value, form.value, editingId.value)
    await router.replace(backTo.value)
  } catch {
    // error surfaced through store.errorMessage
  } finally {
    submitted.value = false
  }
}
</script>

<template>
  <div class="mx-auto max-w-lg space-y-6">
    <PageHeader :title="isEdit ? 'Sửa phòng' : 'Thêm phòng'" :description="`Tòa nhà #${buildingId ?? '…'}.`" />

    <p v-if="loadFailed" class="rounded-lg bg-red-50 p-4 text-sm text-red-700">Không thể tải thông tin phòng.</p>
    <p v-else-if="store.errorMessage" class="rounded-lg bg-red-50 p-4 text-sm text-red-700">{{ store.errorMessage }}</p>

    <BaseCard v-else>
      <form class="space-y-4" @submit.prevent="onSubmit">
        <div class="grid grid-cols-1 gap-4 sm:grid-cols-2">
          <BaseInput id="roomCode" v-model="form.roomCode" label="Mã phòng" required maxlength="50" />
          <BaseInput
            id="floor"
            v-model.number="form.floor"
            label="Tầng"
            type="number"
            required
            min="0"
            max="200"
          />
        </div>
        <div class="grid grid-cols-1 gap-4 sm:grid-cols-2">
          <BaseSelect id="roomType" v-model="form.roomType" label="Loại phòng" required>
            <option v-for="type in roomTypes" :key="type" :value="type">{{ roomTypeLabel[type] ?? type }}</option>
          </BaseSelect>
          <BaseInput
            id="basePrice"
            v-model="form.basePrice"
            label="Giá cơ sở (VND)"
            required
            inputmode="numeric"
            pattern="\d{1,12}(\.\d{1,2})?"
          />
        </div>
        <BaseInput
          id="area"
          v-model.number="form.area"
          label="Diện tích (m², tùy chọn)"
          type="number"
          min="0.01"
          step="0.01"
        />
        <fieldset class="space-y-2 rounded-lg border border-slate-200 p-4">
          <legend class="px-1 text-xs font-semibold uppercase tracking-wide text-slate-500">Tiện ích</legend>
          <label class="flex items-center gap-2.5 text-sm text-slate-700">
            <input v-model="form.hasWater" type="checkbox" class="h-4 w-4 rounded border-slate-300 text-brand-600 focus:ring-brand-500" />
            Nước
          </label>
          <label class="flex items-center gap-2.5 text-sm text-slate-700">
            <input v-model="form.hasElectricity" type="checkbox" class="h-4 w-4 rounded border-slate-300 text-brand-600 focus:ring-brand-500" />
            Điện
          </label>
          <label class="flex items-center gap-2.5 text-sm text-slate-700">
            <input v-model="form.hasInternet" type="checkbox" class="h-4 w-4 rounded border-slate-300 text-brand-600 focus:ring-brand-500" />
            Internet
          </label>
        </fieldset>
        <div class="flex items-center justify-between pt-2">
          <RouterLink :to="backTo" class="text-sm font-medium text-slate-500 hover:text-slate-700">Hủy</RouterLink>
          <BaseButton type="submit" :loading="submitted" icon="check">
            {{ isEdit ? 'Lưu thay đổi' : 'Tạo phòng' }}
          </BaseButton>
        </div>
      </form>
    </BaseCard>
  </div>
</template>