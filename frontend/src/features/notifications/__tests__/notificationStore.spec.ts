import { beforeEach, describe, expect, it, vi } from 'vitest'
import { createPinia, setActivePinia } from 'pinia'
import { useNotificationStore } from '../store'
import { fetchUnreadCount, listNotifications, markNotificationRead } from '../api'
import type { AppNotification } from '../types'

vi.mock('@/features/notifications/api', () => ({
  listNotifications: vi.fn(),
  fetchUnreadCount: vi.fn(),
  markNotificationRead: vi.fn()
}))

const notification: AppNotification = {
  id: 1,
  type: 'MAINTENANCE_STATUS',
  title: 'Maintenance request status',
  body: 'Maintenance request #5 moved to COMPLETED for room 101.',
  refType: 'MAINTENANCE_REQUEST',
  refId: 5,
  readAt: null,
  createdAt: '2026-08-16T00:00:00Z'
}

function paged(content: AppNotification[]) {
  return {
    content,
    page: { size: 20, number: 0, totalElements: content.length, totalPages: 1 }
  }
}

describe('notificationStore', () => {
  beforeEach(() => {
    setActivePinia(createPinia())
    vi.clearAllMocks()
  })

  it('fetchList stores notifications and refreshes the unread badge', async () => {
    vi.mocked(listNotifications).mockResolvedValue(paged([notification]))
    vi.mocked(fetchUnreadCount).mockResolvedValue({ unreadCount: 1 })
    const store = useNotificationStore()

    await store.fetchList()

    expect(listNotifications).toHaveBeenCalledWith()
    expect(store.notifications).toEqual([notification])
    expect(store.unreadCount).toBe(1)
  })

  it('markRead posts the read endpoint, updates the badge and local state', async () => {
    vi.mocked(markNotificationRead).mockResolvedValue(undefined)
    vi.mocked(fetchUnreadCount).mockResolvedValue({ unreadCount: 0 })
    const store = useNotificationStore()
    store.notifications = [notification]

    await store.markRead(1)

    expect(markNotificationRead).toHaveBeenCalledWith(1)
    expect(store.notifications[0].readAt).not.toBeNull()
    expect(store.unreadCount).toBe(0)
  })

  it('markRead surfaces a failure message', async () => {
    vi.mocked(markNotificationRead).mockRejectedValue({
      isAxiosError: true,
      response: { status: 404, data: { code: 'NOTIFICATION_NOT_FOUND', message: 'Notification not found', errors: [] } }
    })
    const store = useNotificationStore()

    await expect(store.markRead(99)).rejects.toBeDefined()
    expect(store.errorMessage).toBe('Notification not found')
  })
})