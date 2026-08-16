export type NotificationType = 'INVOICE_ISSUED' | 'PAYMENT_RECEIVED' | 'MAINTENANCE_STATUS'

export interface AppNotification {
  id: number
  type: NotificationType
  title: string
  body: string
  refType: string
  refId: number | null
  readAt: string | null
  createdAt: string
}

export interface UnreadCount {
  unreadCount: number
}

export interface Paged<T> {
  content: T[]
  page: {
    size: number
    number: number
    totalElements: number
    totalPages: number
  }
}