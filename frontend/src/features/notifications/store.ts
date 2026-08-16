import { defineStore } from 'pinia'
import { ref } from 'vue'
import { apiErrorMessage } from '@/core/http/api'
import { fetchUnreadCount, listNotifications, markNotificationRead } from './api'
import type { AppNotification } from './types'

export const useNotificationStore = defineStore('notifications', () => {
  const notifications = ref<AppNotification[]>([])
  const unreadCount = ref(0)
  const loading = ref(false)
  const errorMessage = ref<string | null>(null)

  async function fetchList(): Promise<void> {
    loading.value = true
    errorMessage.value = null
    try {
      notifications.value = (await listNotifications()).content
      await refreshUnread()
    } catch (error) {
      errorMessage.value = apiErrorMessage(error)
      throw error
    } finally {
      loading.value = false
    }
  }

  async function refreshUnread(): Promise<void> {
    try {
      unreadCount.value = (await fetchUnreadCount()).unreadCount
    } catch {
      // badge refresh failure is non-fatal
    }
  }

  async function markRead(id: number): Promise<void> {
    errorMessage.value = null
    try {
      await markNotificationRead(id)
      const notification = notifications.value.find((item) => item.id === id)
      if (notification && notification.readAt === null) {
        notification.readAt = new Date().toISOString()
      }
      await refreshUnread()
    } catch (error) {
      errorMessage.value = apiErrorMessage(error)
      throw error
    }
  }

  return { notifications, unreadCount, loading, errorMessage, fetchList, refreshUnread, markRead }
})