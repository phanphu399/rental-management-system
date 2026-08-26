<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { getContract } from '../api'
import { listRooms } from '@/features/rooms/api'
import { listBuildings } from '@/features/buildings/api'
import { listTenants } from '@/features/tenants/api'
import { useContractsStore } from '../store'
import type { Room } from '@/features/rooms/types'
import type { Building } from '@/features/buildings/types'
import type { Tenant } from '@/features/tenants/types'
import type { Contract, CreateContractPayload, SaveContractTenant } from '../types'
import PageHeader from '@/core/ui/PageHeader.vue'
import BaseCard from '@/core/ui/BaseCard.vue'
import BaseButton from '@/core/ui/BaseButton.vue'
import BaseInput from '@/core/ui/BaseInput.vue'
import BaseSelect from '@/core/ui/BaseSelect.vue'

const route = useRoute()
const router = useRouter()
const store = useContractsStore()

const editingId = computed(() => (typeof route.params.id === 'string' ? Number(route.params.id) : undefined))
const isEdit = computed(() => editingId.value !== undefined)
const backTo = computed(() => ({ name: 'contracts' }))

const roomId = ref<number | undefined>(undefined)
const buildingId = ref<number | undefined>(undefined)
const startDate = ref('')
const endDate = ref('')
const rentAmount = ref('')
const agreedDeposit = ref('')
const paymentDay = ref(5)
const tenants = ref<SaveContractTenant[]>([])
const submitted = ref(false)
const loadFailed = ref(false)

const rooms = ref<Room[]>([])
const buildings = ref<Building[]>([])
const tenantOptions = ref<Tenant[]>([])
const tenantIds = computed(() => tenants.value.map((t) => t.tenantId))

function onBuildingChange(): void {
  roomId.value = undefined
  rooms.value = []
  if (buildingId.value === undefined) return
  listRooms(buildingId.value, 0, 100)
    .then((page) => {
      rooms.value = page.content
    })
    .catch(() => {
      rooms.value = []
    })
}

function toggleTenant(id: number): void {
  const index = tenants.value.findIndex((t) => t.tenantId === id)
  if (index >= 0) {
    tenants.value.splice(index, 1)
    return
  }
  tenants.value.push({ tenantId: id, lead: tenants.value.length === 0 })
}

function toggleLead(id: number): void {
  tenants.value = tenants.value.map((t) => ({ tenantId: t.tenantId, lead: t.tenantId === id }))
}

onMounted(async () => {
  try {
    const [buildingPage, tenantPage] = await Promise.all([listBuildings(0, 100), listTenants(0, 100)])
    buildings.value = buildingPage.content
    tenantOptions.value = tenantPage.content
  } catch {
    // building/tenant options are non-fatal; the create payload still validates server-side
  }
  if (!isEdit.value) return
  try {
    const contract = await getContract(editingId.value as number)
    roomId.value = contract.roomId
    startDate.value = contract.startDate
    endDate.value = contract.endDate
    rentAmount.value = contract.rentAmount
    agreedDeposit.value = contract.agreedDeposit
    paymentDay.value = contract.paymentDay
    tenants.value = contract.tenants.map((t) => ({ tenantId: t.tenantId, lead: t.lead }))
  } catch {
    loadFailed.value = true
  }
})

async function onSubmit(): Promise<void> {
  if (submitted.value) return
  if (!isEdit.value && roomId.value === undefined) return
  if (!isEdit.value && tenants.value.length === 0) return
  submitted.value = true
  try {
    if (isEdit.value) {
      await store.update(editingId.value as number, {
        rentAmount: rentAmount.value,
        agreedDeposit: agreedDeposit.value,
        paymentDay: paymentDay.value,
        endDate: endDate.value
      })
    } else {
      const payload: CreateContractPayload = {
        roomId: roomId.value as number,
        startDate: startDate.value,
        endDate: endDate.value,
        rentAmount: rentAmount.value,
        agreedDeposit: agreedDeposit.value,
        paymentDay: paymentDay.value,
        tenants: tenants.value
      }
      await store.create(payload)
    }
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
    <PageHeader
      :title="isEdit ? 'Sửa hợp đồng' : 'Thêm hợp đồng'"
      description="Phòng và ngày bắt đầu không thể thay đổi sau khi tạo."
    />

    <p v-if="loadFailed" class="rounded-lg bg-red-50 p-4 text-sm text-red-700">Không thể tải thông tin hợp đồng.</p>
    <p v-else-if="store.errorMessage" class="rounded-lg bg-red-50 p-4 text-sm text-red-700">{{ store.errorMessage }}</p>

    <BaseCard v-else>
      <form class="space-y-4" @submit.prevent="onSubmit">
        <div v-if="!isEdit">
          <BaseSelect
            id="buildingId"
            v-model="buildingId"
            label="Tòa nhà"
            :disabled="false"
            @change="onBuildingChange"
          >
            <option :value="undefined" disabled>Chọn tòa nhà</option>
            <option v-for="building in buildings" :key="building.id" :value="building.id">
              {{ building.name }}
            </option>
          </BaseSelect>
        </div>

        <div v-if="!isEdit">
          <BaseSelect id="roomId" v-model="roomId" label="Phòng" required :disabled="buildingId === undefined">
            <option :value="undefined" disabled>Chọn phòng</option>
            <option v-for="room in rooms" :key="room.id" :value="room.id">
              {{ room.roomCode }} (Phòng #{{ room.id }})
            </option>
          </BaseSelect>
        </div>
        <p v-else class="text-sm text-slate-600">Phòng #{{ roomId }}</p>

        <div v-if="!isEdit" class="grid grid-cols-1 gap-4 sm:grid-cols-2">
          <BaseInput id="startDate" v-model="startDate" label="Ngày bắt đầu" type="date" required />
          <BaseInput id="endDate" v-model="endDate" label="Ngày kết thúc" type="date" required />
        </div>
        <div v-else>
          <BaseInput id="endDateEdit" v-model="endDate" label="Ngày kết thúc" type="date" required />
          <p class="mt-1 text-xs text-slate-400">Ngày bắt đầu {{ startDate }} không thể thay đổi.</p>
        </div>

        <div class="grid grid-cols-1 gap-4 sm:grid-cols-2">
          <BaseInput
            id="rentAmount"
            v-model="rentAmount"
            label="Tiền thuê hàng tháng (VND)"
            type="text"
            required
            inputmode="numeric"
            pattern="\d{1,12}(\.\d{1,2})?"
          />
          <BaseInput
            id="agreedDeposit"
            v-model="agreedDeposit"
            label="Tiền cọc đã thỏa thuận (VND)"
            type="text"
            required
            inputmode="numeric"
            pattern="\d{1,12}(\.\d{1,2})?"
          />
        </div>

        <BaseInput
          id="paymentDay"
          v-model.number="paymentDay"
          label="Ngày thanh toán trong tháng"
          type="number"
          required
          min="1"
          max="31"
        />

        <div v-if="!isEdit">
          <span class="text-sm font-medium text-slate-700">Khách thuê (bắt buộc có một người đứng tên)</span>
          <p v-if="tenants.length === 0" class="mt-1 text-xs text-amber-600">Chọn ít nhất một khách thuê.</p>
          <ul class="mt-2 space-y-1 rounded-lg border border-slate-200 p-3">
            <li v-for="tenant in tenantOptions" :key="tenant.id" class="flex items-center gap-3 text-sm text-slate-700">
              <input
                type="checkbox"
                :checked="tenantIds.includes(tenant.id)"
                @change="toggleTenant(tenant.id)"
                class="h-4 w-4 rounded border-slate-300 text-brand-600 focus:ring-brand-500"
              />
              <span>{{ tenant.fullName }}</span>
              <label v-if="tenantIds.includes(tenant.id)" class="ml-auto flex items-center gap-1 text-xs">
                <input
                  type="radio"
                  name="lead"
                  :checked="tenants.find((t) => t.tenantId === tenant.id)?.lead"
                  @change="toggleLead(tenant.id)"
                  class="rounded-full border-slate-300 text-brand-600 focus:ring-brand-500"
                />
                Người đứng tên
              </label>
            </li>
            <li v-if="tenantOptions.length === 0" class="text-xs text-slate-400">
              Không có khách thuê nào. Thêm khách thuê trước khi tạo hợp đồng.
            </li>
          </ul>
        </div>
        <p v-else class="text-sm text-slate-600">
          Khách thuê: {{ tenants.map((t) => `#${t.tenantId}${t.lead ? ' (đứng tên)' : ''}`).join(', ') }}
        </p>

        <div class="flex items-center justify-between pt-2">
          <RouterLink :to="backTo" class="text-sm text-slate-600 hover:underline">Hủy</RouterLink>
          <BaseButton type="submit" :disabled="submitted" :loading="submitted">
            {{ submitted ? 'Đang lưu...' : isEdit ? 'Lưu thay đổi' : 'Tạo hợp đồng' }}
          </BaseButton>
        </div>
      </form>
    </BaseCard>
  </div>
</template>