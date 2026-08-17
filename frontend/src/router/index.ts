import { createRouter, createWebHistory } from 'vue-router'
import HealthView from '@/features/health/HealthView.vue'
import LoginView from '@/features/auth/LoginView.vue'
import MeView from '@/features/auth/MeView.vue'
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
import ReportsView from '@/features/reports/views/ReportsView.vue'
import RevenueReportView from '@/features/reports/views/RevenueReportView.vue'
import OccupancyReportView from '@/features/reports/views/OccupancyReportView.vue'
import DebtReportView from '@/features/reports/views/DebtReportView.vue'
import AiChatView from '@/features/ai/views/AiChatView.vue'
import AiConsumptionView from '@/features/ai/views/AiConsumptionView.vue'
import AiAnomaliesView from '@/features/ai/views/AiAnomaliesView.vue'
import { useAuthStore } from '@/features/auth/authStore'
import type { Role } from '@/features/auth/types'

declare module 'vue-router' {
  interface RouteMeta {
    requiresAuth?: boolean
    roles?: Role[]
  }
}

const router = createRouter({
  history: createWebHistory(),
  routes: [
    { path: '/', name: 'health', component: HealthView },
    { path: '/login', name: 'login', component: LoginView },
    { path: '/me', name: 'me', component: MeView, meta: { requiresAuth: true } },
    {
      path: '/buildings',
      name: 'buildings',
      component: BuildingListView,
      meta: { requiresAuth: true, roles: ['LANDLORD'] }
    },
    {
      path: '/buildings/new',
      name: 'building-new',
      component: BuildingFormView,
      meta: { requiresAuth: true, roles: ['LANDLORD'] }
    },
    {
      path: '/buildings/:id/edit',
      name: 'building-edit',
      component: BuildingFormView,
      meta: { requiresAuth: true, roles: ['LANDLORD'] }
    },
    {
      path: '/buildings/:buildingId/rooms',
      name: 'rooms',
      component: RoomListView,
      meta: { requiresAuth: true, roles: ['LANDLORD'] }
    },
    {
      path: '/buildings/:buildingId/rooms/new',
      name: 'room-new',
      component: RoomFormView,
      meta: { requiresAuth: true, roles: ['LANDLORD'] }
    },
    {
      path: '/rooms/:id/edit',
      name: 'room-edit',
      component: RoomFormView,
      meta: { requiresAuth: true, roles: ['LANDLORD'] }
    },
    {
      path: '/contracts',
      name: 'contracts',
      component: ContractListView,
      meta: { requiresAuth: true, roles: ['LANDLORD'] }
    },
    {
      path: '/contracts/new',
      name: 'contract-new',
      component: ContractFormView,
      meta: { requiresAuth: true, roles: ['LANDLORD'] }
    },
    {
      path: '/contracts/:id/edit',
      name: 'contract-edit',
      component: ContractFormView,
      meta: { requiresAuth: true, roles: ['LANDLORD'] }
    },
    {
      path: '/contracts/:id/terminate',
      name: 'contract-terminate',
      component: ContractTerminateView,
      meta: { requiresAuth: true, roles: ['LANDLORD'] }
    },
    {
      path: '/buildings/:buildingId/rooms/:roomId/meters',
      name: 'meters',
      component: MetersView,
      meta: { requiresAuth: true, roles: ['LANDLORD'] }
    },
    {
      path: '/buildings/:buildingId/rooms/:roomId/meters/new',
      name: 'meter-new',
      component: MeterFormView,
      meta: { requiresAuth: true, roles: ['LANDLORD'] }
    },
    {
      path: '/buildings/:buildingId/rooms/:roomId/meters/:id/edit',
      name: 'meter-edit',
      component: MeterFormView,
      meta: { requiresAuth: true, roles: ['LANDLORD'] }
    },
    {
      path: '/buildings/:buildingId/rooms/:roomId/meters/:id/replace',
      name: 'meter-replace',
      component: ReplaceMeterView,
      meta: { requiresAuth: true, roles: ['LANDLORD'] }
    },
    {
      path: '/buildings/:buildingId/rooms/:roomId/meters/:id/readings',
      name: 'readings',
      component: ReadingsView,
      meta: { requiresAuth: true, roles: ['LANDLORD'] }
    },
    {
      path: '/buildings/:buildingId/rooms/:roomId/meters/:meterId/readings/new',
      name: 'reading-new',
      component: ReadingFormView,
      meta: { requiresAuth: true, roles: ['LANDLORD'] }
    },
    {
      path: '/buildings/:buildingId/rooms/:roomId/meters/:meterId/readings/:id/edit',
      name: 'reading-edit',
      component: ReadingFormView,
      meta: { requiresAuth: true, roles: ['LANDLORD'] }
    },
    {
      path: '/buildings/:buildingId/rooms/:roomId/meters/:meterId/readings/:id/correct',
      name: 'reading-correct',
      component: CorrectReadingView,
      meta: { requiresAuth: true, roles: ['LANDLORD'] }
    },
    {
      path: '/my-readings',
      name: 'my-readings',
      component: MyReadingsView,
      meta: { requiresAuth: true, roles: ['TENANT'] }
    },
    {
      path: '/invoices',
      name: 'invoices',
      component: InvoiceListView,
      meta: { requiresAuth: true, roles: ['LANDLORD'] }
    },
    {
      path: '/invoices/new',
      name: 'invoice-new',
      component: GenerateInvoicesView,
      meta: { requiresAuth: true, roles: ['LANDLORD'] }
    },
    {
      path: '/invoices/:id',
      name: 'invoice-detail',
      component: InvoiceDetailView,
      meta: { requiresAuth: true }
    },
    {
      path: '/invoices/:id/payments',
      name: 'invoice-payments',
      component: InvoicePaymentsView,
      meta: { requiresAuth: true }
    },
    {
      path: '/utility-rates',
      name: 'utility-rates',
      component: UtilityRatesView,
      meta: { requiresAuth: true, roles: ['LANDLORD'] }
    },
    {
      path: '/my-invoices',
      name: 'my-invoices',
      component: MyInvoicesView,
      meta: { requiresAuth: true, roles: ['TENANT'] }
    },
    {
      path: '/payments',
      name: 'payments',
      component: PaymentsView,
      meta: { requiresAuth: true, roles: ['LANDLORD'] }
    },
    {
      path: '/payments/new',
      name: 'payment-new',
      component: RecordPaymentView,
      meta: { requiresAuth: true, roles: ['LANDLORD'] }
    },
    {
      path: '/payments/:id',
      name: 'payment-detail',
      component: PaymentDetailView,
      meta: { requiresAuth: true }
    },
    {
      path: '/debt',
      name: 'debt',
      component: DebtView,
      meta: { requiresAuth: true, roles: ['LANDLORD'] }
    },
    {
      path: '/my-payments',
      name: 'my-payments',
      component: MyPaymentsView,
      meta: { requiresAuth: true, roles: ['TENANT'] }
    },
    {
      path: '/maintenance',
      name: 'maintenance',
      component: MaintenanceListView,
      meta: { requiresAuth: true, roles: ['LANDLORD', 'TENANT'] }
    },
    {
      path: '/maintenance/new',
      name: 'maintenance-new',
      component: MaintenanceFormView,
      meta: { requiresAuth: true, roles: ['LANDLORD', 'TENANT'] }
    },
    {
      path: '/maintenance/:id',
      name: 'maintenance-detail',
      component: MaintenanceDetailView,
      meta: { requiresAuth: true, roles: ['LANDLORD', 'TENANT'] }
    },
    {
      path: '/notifications',
      name: 'notifications',
      component: NotificationsView,
      meta: { requiresAuth: true, roles: ['LANDLORD', 'TENANT'] }
    },
    {
      path: '/reports',
      name: 'reports',
      component: ReportsView,
      meta: { requiresAuth: true, roles: ['LANDLORD'] }
    },
    {
      path: '/reports/revenue',
      name: 'report-revenue',
      component: RevenueReportView,
      meta: { requiresAuth: true, roles: ['LANDLORD'] }
    },
    {
      path: '/reports/occupancy',
      name: 'report-occupancy',
      component: OccupancyReportView,
      meta: { requiresAuth: true, roles: ['LANDLORD'] }
    },
    {
      path: '/reports/debt',
      name: 'report-debt',
      component: DebtReportView,
      meta: { requiresAuth: true, roles: ['LANDLORD'] }
    },
    {
      path: '/ai',
      name: 'ai',
      component: AiChatView,
      meta: { requiresAuth: true, roles: ['LANDLORD', 'TENANT'] }
    },
    {
      path: '/ai/consumption',
      name: 'ai-consumption',
      component: AiConsumptionView,
      meta: { requiresAuth: true, roles: ['LANDLORD'] }
    },
    {
      path: '/ai/anomalies',
      name: 'ai-anomalies',
      component: AiAnomaliesView,
      meta: { requiresAuth: true, roles: ['LANDLORD'] }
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
