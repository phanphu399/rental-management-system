import { createRouter, createWebHistory } from 'vue-router'
import HealthView from '@/features/health/HealthView.vue'
import LoginView from '@/features/auth/LoginView.vue'
import MeView from '@/features/auth/MeView.vue'
import MainLayout from '@/layouts/MainLayout.vue'
import DashboardView from '@/features/dashboard/DashboardView.vue'
import BuildingListView from '@/features/buildings/views/BuildingListView.vue'
import BuildingFormView from '@/features/buildings/views/BuildingFormView.vue'
import RoomListView from '@/features/rooms/views/RoomListView.vue'
import RoomFormView from '@/features/rooms/views/RoomFormView.vue'
import ContractListView from '@/features/contracts/views/ContractListView.vue'
import ContractFormView from '@/features/contracts/views/ContractFormView.vue'
import ContractTerminateView from '@/features/contracts/views/ContractTerminateView.vue'
import MetersView from '@/features/metering/views/MetersView.vue'
import MeterFormView from '@/features/metering/views/MeterFormView.vue'
import ReplaceMeterView from '@/features/metering/views/ReplaceMeterView.vue'
import ReadingsView from '@/features/metering/views/ReadingsView.vue'
import ReadingFormView from '@/features/metering/views/ReadingFormView.vue'
import CorrectReadingView from '@/features/metering/views/CorrectReadingView.vue'
import MyReadingsView from '@/features/metering/views/MyReadingsView.vue'
import BulkReadingsView from '@/features/metering/views/BulkReadingsView.vue'
import InvoiceListView from '@/features/billing/views/InvoiceListView.vue'
import InvoiceDetailView from '@/features/billing/views/InvoiceDetailView.vue'
import GenerateInvoicesView from '@/features/billing/views/GenerateInvoicesView.vue'
import UtilityRatesView from '@/features/billing/views/UtilityRatesView.vue'
import MyInvoicesView from '@/features/billing/views/MyInvoicesView.vue'
import PaymentsView from '@/features/payments/views/PaymentsView.vue'
import RecordPaymentView from '@/features/payments/views/RecordPaymentView.vue'
import PaymentDetailView from '@/features/payments/views/PaymentDetailView.vue'
import DebtView from '@/features/payments/views/DebtView.vue'
import MyPaymentsView from '@/features/payments/views/MyPaymentsView.vue'
import InvoicePaymentsView from '@/features/payments/views/InvoicePaymentsView.vue'
import MaintenanceListView from '@/features/maintenance/views/MaintenanceListView.vue'
import MaintenanceFormView from '@/features/maintenance/views/MaintenanceFormView.vue'
import MaintenanceDetailView from '@/features/maintenance/views/MaintenanceDetailView.vue'
import NotificationsView from '@/features/notifications/views/NotificationsView.vue'
import SendEmailView from '@/features/notifications/views/SendEmailView.vue'
import ReportsView from '@/features/reports/views/ReportsView.vue'
import RevenueReportView from '@/features/reports/views/RevenueReportView.vue'
import OccupancyReportView from '@/features/reports/views/OccupancyReportView.vue'
import DebtReportView from '@/features/reports/views/DebtReportView.vue'
import AiChatView from '@/features/ai/views/AiChatView.vue'
import AiConsumptionView from '@/features/ai/views/AiConsumptionView.vue'
import AiAnomaliesView from '@/features/ai/views/AiAnomaliesView.vue'
import { useAuthStore } from '@/features/auth/authStore'
import type { Role } from '@/features/auth/types'

interface BreadcrumbItem {
  label: string
  to?: string
}

declare module 'vue-router' {
  interface RouteMeta {
    requiresAuth?: boolean
    roles?: Role[]
    breadcrumb?: BreadcrumbItem[]
  }
}

const router = createRouter({
  history: createWebHistory(),
  routes: [
    { path: '/', name: 'health', component: HealthView },
    { path: '/login', name: 'login', component: LoginView },
    {
      path: '/',
      component: MainLayout,
      meta: { requiresAuth: true },
      children: [
        {
          path: 'dashboard',
          name: 'dashboard',
          component: DashboardView,
          meta: { breadcrumb: [{ label: 'Bảng điều khiển' }] }
        },
        {
          path: 'me',
          name: 'me',
          component: MeView,
          meta: { breadcrumb: [{ label: 'Hồ sơ' }] }
        },
        {
          path: 'buildings',
          name: 'buildings',
          component: BuildingListView,
          meta: { roles: ['LANDLORD'], breadcrumb: [{ label: 'Tòa nhà' }] }
        },
        {
          path: 'buildings/new',
          name: 'building-new',
          component: BuildingFormView,
          meta: { roles: ['LANDLORD'], breadcrumb: [{ label: 'Tòa nhà', to: '/buildings' }, { label: 'Thêm mới' }] }
        },
        {
          path: 'buildings/:id/edit',
          name: 'building-edit',
          component: BuildingFormView,
          meta: { roles: ['LANDLORD'], breadcrumb: [{ label: 'Tòa nhà', to: '/buildings' }, { label: 'Sửa' }] }
        },
        {
          path: 'buildings/:buildingId/rooms',
          name: 'rooms',
          component: RoomListView,
          meta: { roles: ['LANDLORD'], breadcrumb: [{ label: 'Tòa nhà', to: '/buildings' }, { label: 'Phòng' }] }
        },
        {
          path: 'buildings/:buildingId/rooms/new',
          name: 'room-new',
          component: RoomFormView,
          meta: { roles: ['LANDLORD'], breadcrumb: [{ label: 'Tòa nhà', to: '/buildings' }, { label: 'Phòng', to: '/buildings/:buildingId/rooms' }, { label: 'Thêm mới' }] }
        },
        {
          path: 'rooms/:id/edit',
          name: 'room-edit',
          component: RoomFormView,
          meta: { roles: ['LANDLORD'], breadcrumb: [{ label: 'Tòa nhà', to: '/buildings' }, { label: 'Phòng' }, { label: 'Sửa' }] }
        },
        {
          path: 'contracts',
          name: 'contracts',
          component: ContractListView,
          meta: { roles: ['LANDLORD'], breadcrumb: [{ label: 'Hợp đồng' }] }
        },
        {
          path: 'contracts/new',
          name: 'contract-new',
          component: ContractFormView,
          meta: { roles: ['LANDLORD'], breadcrumb: [{ label: 'Hợp đồng', to: '/contracts' }, { label: 'Thêm mới' }] }
        },
        {
          path: 'contracts/:id/edit',
          name: 'contract-edit',
          component: ContractFormView,
          meta: { roles: ['LANDLORD'], breadcrumb: [{ label: 'Hợp đồng', to: '/contracts' }, { label: 'Sửa' }] }
        },
        {
          path: 'contracts/:id/terminate',
          name: 'contract-terminate',
          component: ContractTerminateView,
          meta: { roles: ['LANDLORD'], breadcrumb: [{ label: 'Hợp đồng', to: '/contracts' }, { label: 'Chấm dứt' }] }
        },
        {
          path: 'buildings/:buildingId/rooms/:roomId/meters',
          name: 'meters',
          component: MetersView,
          meta: { roles: ['LANDLORD'], breadcrumb: [{ label: 'Tòa nhà', to: '/buildings' }, { label: 'Phòng' }, { label: 'Đồng hồ' }] }
        },
        {
          path: 'buildings/:buildingId/rooms/:roomId/meters/new',
          name: 'meter-new',
          component: MeterFormView,
          meta: { roles: ['LANDLORD'], breadcrumb: [{ label: 'Tòa nhà', to: '/buildings' }, { label: 'Phòng' }, { label: 'Đồng hồ', to: '/buildings/:buildingId/rooms/:roomId/meters' }, { label: 'Thêm mới' }] }
        },
        {
          path: 'buildings/:buildingId/rooms/:roomId/meters/:id/edit',
          name: 'meter-edit',
          component: MeterFormView,
          meta: { roles: ['LANDLORD'], breadcrumb: [{ label: 'Tòa nhà', to: '/buildings' }, { label: 'Phòng' }, { label: 'Đồng hồ' }, { label: 'Sửa' }] }
        },
        {
          path: 'buildings/:buildingId/rooms/:roomId/meters/:id/replace',
          name: 'meter-replace',
          component: ReplaceMeterView,
          meta: { roles: ['LANDLORD'], breadcrumb: [{ label: 'Tòa nhà', to: '/buildings' }, { label: 'Phòng' }, { label: 'Đồng hồ' }, { label: 'Thay thế' }] }
        },
        {
          path: 'buildings/:buildingId/rooms/:roomId/meters/:id/readings',
          name: 'readings',
          component: ReadingsView,
          meta: { roles: ['LANDLORD'], breadcrumb: [{ label: 'Tòa nhà', to: '/buildings' }, { label: 'Phòng' }, { label: 'Đồng hồ' }, { label: 'Chỉ số' }] }
        },
        {
          path: 'buildings/:buildingId/rooms/:roomId/meters/:meterId/readings/new',
          name: 'reading-new',
          component: ReadingFormView,
          meta: { roles: ['LANDLORD'], breadcrumb: [{ label: 'Tòa nhà', to: '/buildings' }, { label: 'Phòng' }, { label: 'Đồng hồ' }, { label: 'Chỉ số' }, { label: 'Thêm mới' }] }
        },
        {
          path: 'buildings/:buildingId/rooms/:roomId/meters/:meterId/readings/:id/edit',
          name: 'reading-edit',
          component: ReadingFormView,
          meta: { roles: ['LANDLORD'], breadcrumb: [{ label: 'Tòa nhà', to: '/buildings' }, { label: 'Phòng' }, { label: 'Đồng hồ' }, { label: 'Chỉ số' }, { label: 'Sửa' }] }
        },
        {
          path: 'buildings/:buildingId/rooms/:roomId/meters/:meterId/readings/:id/correct',
          name: 'reading-correct',
          component: CorrectReadingView,
          meta: { roles: ['LANDLORD'], breadcrumb: [{ label: 'Tòa nhà', to: '/buildings' }, { label: 'Phòng' }, { label: 'Đồng hồ' }, { label: 'Chỉ số' }, { label: 'Hiệu chỉnh' }] }
        },
        {
          path: 'my-readings',
          name: 'my-readings',
          component: MyReadingsView,
          meta: { roles: ['TENANT'], breadcrumb: [{ label: 'Chỉ số của tôi' }] }
        },
        {
          path: 'metering/bulk',
          name: 'metering-bulk',
          component: BulkReadingsView,
          meta: { roles: ['LANDLORD'], breadcrumb: [{ label: 'Ghi chỉ số hàng loạt' }] }
        },
        {
          path: 'invoices',
          name: 'invoices',
          component: InvoiceListView,
          meta: { roles: ['LANDLORD'], breadcrumb: [{ label: 'Hóa đơn' }] }
        },
        {
          path: 'invoices/new',
          name: 'invoice-new',
          component: GenerateInvoicesView,
          meta: { roles: ['LANDLORD'], breadcrumb: [{ label: 'Hóa đơn', to: '/invoices' }, { label: 'Tạo hóa đơn' }] }
        },
        {
          path: 'invoices/:id',
          name: 'invoice-detail',
          component: InvoiceDetailView,
          meta: { breadcrumb: [{ label: 'Hóa đơn', to: '/invoices' }, { label: 'Chi tiết' }] }
        },
        {
          path: 'invoices/:id/payments',
          name: 'invoice-payments',
          component: InvoicePaymentsView,
          meta: { breadcrumb: [{ label: 'Hóa đơn', to: '/invoices' }, { label: 'Thanh toán' }] }
        },
        {
          path: 'utility-rates',
          name: 'utility-rates',
          component: UtilityRatesView,
          meta: { roles: ['LANDLORD'], breadcrumb: [{ label: 'Biểu giá tiện ích' }] }
        },
        {
          path: 'my-invoices',
          name: 'my-invoices',
          component: MyInvoicesView,
          meta: { roles: ['TENANT'], breadcrumb: [{ label: 'Hóa đơn của tôi' }] }
        },
        {
          path: 'payments',
          name: 'payments',
          component: PaymentsView,
          meta: { roles: ['LANDLORD'], breadcrumb: [{ label: 'Thanh toán' }] }
        },
        {
          path: 'payments/new',
          name: 'payment-new',
          component: RecordPaymentView,
          meta: { roles: ['LANDLORD'], breadcrumb: [{ label: 'Thanh toán', to: '/payments' }, { label: 'Ghi nhận' }] }
        },
        {
          path: 'payments/:id',
          name: 'payment-detail',
          component: PaymentDetailView,
          meta: { breadcrumb: [{ label: 'Thanh toán', to: '/payments' }, { label: 'Chi tiết' }] }
        },
        {
          path: 'debt',
          name: 'debt',
          component: DebtView,
          meta: { roles: ['LANDLORD'], breadcrumb: [{ label: 'Công nợ' }] }
        },
        {
          path: 'my-payments',
          name: 'my-payments',
          component: MyPaymentsView,
          meta: { roles: ['TENANT'], breadcrumb: [{ label: 'Thanh toán của tôi' }] }
        },
        {
          path: 'maintenance',
          name: 'maintenance',
          component: MaintenanceListView,
          meta: { roles: ['LANDLORD', 'TENANT'], breadcrumb: [{ label: 'Bảo trì' }] }
        },
        {
          path: 'maintenance/new',
          name: 'maintenance-new',
          component: MaintenanceFormView,
          meta: { roles: ['LANDLORD', 'TENANT'], breadcrumb: [{ label: 'Bảo trì', to: '/maintenance' }, { label: 'Yêu cầu mới' }] }
        },
        {
          path: 'maintenance/:id',
          name: 'maintenance-detail',
          component: MaintenanceDetailView,
          meta: { roles: ['LANDLORD', 'TENANT'], breadcrumb: [{ label: 'Bảo trì', to: '/maintenance' }, { label: 'Chi tiết' }] }
        },
        {
          path: 'notifications',
          name: 'notifications',
          component: NotificationsView,
          meta: { roles: ['LANDLORD', 'TENANT'], breadcrumb: [{ label: 'Thông báo' }] }
        },
        {
          path: 'notifications/send-email',
          name: 'send-email',
          component: SendEmailView,
          meta: { roles: ['LANDLORD'], breadcrumb: [{ label: 'Thông báo', to: '/notifications' }, { label: 'Gửi email' }] }
        },
        {
          path: 'reports',
          name: 'reports',
          component: ReportsView,
          meta: { roles: ['LANDLORD'], breadcrumb: [{ label: 'Báo cáo' }] }
        },
        {
          path: 'reports/revenue',
          name: 'report-revenue',
          component: RevenueReportView,
          meta: { roles: ['LANDLORD'], breadcrumb: [{ label: 'Báo cáo', to: '/reports' }, { label: 'Doanh thu' }] }
        },
        {
          path: 'reports/occupancy',
          name: 'report-occupancy',
          component: OccupancyReportView,
          meta: { roles: ['LANDLORD'], breadcrumb: [{ label: 'Báo cáo', to: '/reports' }, { label: 'Công suất' }] }
        },
        {
          path: 'reports/debt',
          name: 'report-debt',
          component: DebtReportView,
          meta: { roles: ['LANDLORD'], breadcrumb: [{ label: 'Báo cáo', to: '/reports' }, { label: 'Công nợ' }] }
        },
        {
          path: 'ai',
          name: 'ai',
          component: AiChatView,
          meta: { roles: ['LANDLORD', 'TENANT'], breadcrumb: [{ label: 'Trợ lý AI' }] }
        },
        {
          path: 'ai/consumption',
          name: 'ai-consumption',
          component: AiConsumptionView,
          meta: { roles: ['LANDLORD'], breadcrumb: [{ label: 'Trợ lý AI', to: '/ai' }, { label: 'Phân tích tiêu thụ' }] }
        },
        {
          path: 'ai/anomalies',
          name: 'ai-anomalies',
          component: AiAnomaliesView,
          meta: { roles: ['LANDLORD'], breadcrumb: [{ label: 'Trợ lý AI', to: '/ai' }, { label: 'Phát hiện bất thường' }] }
        }
      ]
    }
  ]
})

export async function authGuard(to: {
  meta: { requiresAuth?: boolean; roles?: string[] }
  fullPath: string
  name?: string | symbol | null
}): Promise<true | { name: string; query?: { redirect: string } }> {
  const auth = useAuthStore()

  if (to.meta.requiresAuth && !auth.isAuthenticated) {
    return { name: 'login', query: { redirect: to.fullPath } }
  }

  if (to.meta.requiresAuth && auth.isAuthenticated && !auth.user) {
    try {
      await auth.fetchMe()
    } catch {
      return { name: 'login', query: { redirect: to.fullPath } }
    }
  }

  if (to.meta.roles && auth.user && !to.meta.roles.includes(auth.user.role)) {
    return { name: 'me' }
  }

  if (to.name === 'login' && auth.isAuthenticated) {
    return { name: 'me' }
  }

  return true
}

router.beforeEach(authGuard)

export default router
