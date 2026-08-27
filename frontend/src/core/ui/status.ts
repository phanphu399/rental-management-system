import type { InvoiceStatus } from '@/features/billing/types'
import type { ContractStatus } from '@/features/contracts/types'
import type { PaymentStatus } from '@/features/payments/types'
import type { MaintenanceStatus, MaintenanceCategory, MaintenancePriority } from '@/features/maintenance/types'
import type { BuildingStatus } from '@/features/buildings/types'
import type { RoomStatus, RoomType } from '@/features/rooms/types'
import type { MeterStatus, MeterReadingStatus, MeterType, ReadingSource } from '@/features/metering/types'
import type { PaymentMethod } from '@/features/payments/types'

export type BadgeTone = 'gray' | 'green' | 'red' | 'amber' | 'blue' | 'violet'

export function invoiceTone(status: InvoiceStatus): BadgeTone {
  switch (status) {
    case 'PAID':
      return 'green'
    case 'ISSUED':
      return 'blue'
    case 'PARTIALLY_PAID':
      return 'amber'
    case 'CANCELLED':
      return 'red'
    default:
      return 'gray'
  }
}

export function contractTone(status: ContractStatus): BadgeTone {
  switch (status) {
    case 'ACTIVE':
      return 'green'
    case 'TERMINATED':
      return 'red'
    default:
      return 'gray'
  }
}

export function paymentTone(status: PaymentStatus): BadgeTone {
  return status === 'RECORDED' ? 'green' : 'red'
}

export function buildingTone(status: BuildingStatus): BadgeTone {
  return status === 'ACTIVE' ? 'green' : 'gray'
}

export function roomTone(status: RoomStatus): BadgeTone {
  switch (status) {
    case 'ACTIVE':
      return 'green'
    case 'MAINTENANCE':
      return 'amber'
    default:
      return 'gray'
  }
}

export function maintenanceTone(status: MaintenanceStatus): BadgeTone {
  switch (status) {
    case 'SUBMITTED':
      return 'blue'
    case 'ASSIGNED':
      return 'violet'
    case 'IN_PROGRESS':
      return 'amber'
    case 'COMPLETED':
      return 'green'
    default:
      return 'gray'
  }
}

// ── Vietnamese labels ──

export const buildingStatusLabel: Record<BuildingStatus, string> = {
  ACTIVE: 'Đang hoạt động',
  RETIRED: 'Ngừng hoạt động'
}

export const maintenanceStatusLabel: Record<MaintenanceStatus, string> = {
  SUBMITTED: 'Đã gửi',
  ASSIGNED: 'Đã phân công',
  IN_PROGRESS: 'Đang xử lý',
  COMPLETED: 'Hoàn thành',
  REJECTED: 'Từ chối',
  CANCELLED: 'Đã hủy'
}

export const maintenanceCategoryLabel: Record<MaintenanceCategory, string> = {
  PLUMBING: 'Sửa chữa hệ thống nước',
  ELECTRICAL: 'Sửa chữa hệ thống điện',
  AIR_CONDITIONING: 'Sửa chữa điều hòa',
  APPLIANCE: 'Sửa chữa thiết bị',
  STRUCTURAL: 'Sửa chữa kết cấu',
  OTHER: 'Khác'
}

export const maintenancePriorityLabel: Record<MaintenancePriority, string> = {
  HIGH: 'Cao',
  MEDIUM: 'Trung bình',
  LOW: 'Thấp'
}

export const invoiceStatusLabel: Record<InvoiceStatus, string> = {
  DRAFT: 'Nháp',
  ISSUED: 'Đã phát hành',
  PARTIALLY_PAID: 'Đã thanh toán một phần',
  PAID: 'Đã thanh toán',
  CANCELLED: 'Đã hủy'
}

export const contractStatusLabel: Record<ContractStatus, string> = {
  ACTIVE: 'Đang hoạt động',
  EXPIRED: 'Đã hết hạn',
  TERMINATED: 'Đã chấm dứt'
}

export const roomStatusLabel: Record<RoomStatus, string> = {
  ACTIVE: 'Đang hoạt động',
  MAINTENANCE: 'Đang bảo trì',
  RETIRED: 'Ngừng hoạt động'
}

export const roomTypeLabel: Record<RoomType, string> = {
  BEDROOM: 'Phòng ngủ',
  STUDIO: 'Studio',
  APARTMENT: 'Căn hộ',
  OFFICE: 'Văn phòng',
  OTHER: 'Khác'
}

export const meterStatusLabel: Record<MeterStatus, string> = {
  ACTIVE: 'Đang hoạt động',
  RETIRED: 'Ngừng hoạt động'
}

export const meterTypeLabel: Record<MeterType, string> = {
  ELECTRICITY: 'Điện',
  WATER: 'Nước'
}

export const meterReadingStatusLabel: Record<MeterReadingStatus, string> = {
  DRAFT: 'Nháp',
  FINAL: 'Đã chốt'
}

export const readingSourceLabel: Record<ReadingSource, string> = {
  MANUAL: 'Thủ công',
  IMPORTED: 'Nhập',
  ESTIMATED: 'Ước tính'
}

export const paymentMethodLabel: Record<PaymentMethod, string> = {
  CASH: 'Tiền mặt',
  BANK_TRANSFER: 'Chuyển khoản',
  E_WALLET: 'Ví điện tử'
}

export const notificationTypeLabel: Record<string, string> = {
  INVOICE_ISSUED: 'Hóa đơn phát hành',
  PAYMENT_RECEIVED: 'Đã nhận thanh toán',
  MAINTENANCE_STATUS: 'Bảo trì'
}

export const invoiceLineTypeLabel: Record<string, string> = {
  RENT: 'Tiền thuê',
  DEPOSIT: 'Tiền cọc',
  WATER: 'Tiền nước',
  ELECTRICITY: 'Tiền điện',
  INTERNET: 'Internet',
  MAINTENANCE: 'Bảo trì',
  OTHER: 'Khác'
}
