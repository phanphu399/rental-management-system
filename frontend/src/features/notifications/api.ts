import http from '@/core/http/api'
import type { AppNotification, Paged, UnreadCount } from './types'

export async function listNotifications(page = 0, size = 20): Promise<Paged<AppNotification>> {
  const { data } = await http.get<Paged<AppNotification>>('/notifications', {
    params: { page, size, sort: 'id' }
  })
  return data
}

export async function fetchUnreadCount(): Promise<UnreadCount> {
  const { data } = await http.get<UnreadCount>('/notifications/unread-count')
  return data
}

export async function markNotificationRead(id: number): Promise<void> {
  await http.post(`/notifications/${id}/read`)
}