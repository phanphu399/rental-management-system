import { defineStore } from 'pinia'
import { ref } from 'vue'
import { apiErrorMessage } from '@/core/http/api'
import { createRoom, listRooms, updateRoom } from './api'
import type { Room, SaveRoomPayload } from './types'

export const useRoomsStore = defineStore('rooms', () => {
  const rooms = ref<Room[]>([])
  const totalElements = ref(0)
  const loading = ref(false)
  const errorMessage = ref<string | null>(null)

  async function fetchRooms(buildingId: number, page = 0): Promise<void> {
    loading.value = true
    errorMessage.value = null
    try {
      const result = await listRooms(buildingId, page)
      rooms.value = result.content
      totalElements.value = result.page.totalElements
    } catch (error) {
      errorMessage.value = apiErrorMessage(error)
      throw error
    } finally {
      loading.value = false
    }
  }

  async function save(buildingId: number, payload: SaveRoomPayload, id?: number): Promise<Room> {
    errorMessage.value = null
    try {
      return id ? await updateRoom(id, payload) : await createRoom(buildingId, payload)
    } catch (error) {
      errorMessage.value = apiErrorMessage(error)
      throw error
    }
  }

  return { rooms, totalElements, loading, errorMessage, fetchRooms, save }
})
