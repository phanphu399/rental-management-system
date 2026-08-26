<script setup lang="ts">
import PageHeader from '@/core/ui/PageHeader.vue'
import AppIcon, { type IconName } from '@/core/ui/AppIcon.vue'

interface ReportCard {
  to: string
  title: string
  description: string
  icon: IconName
  tone: string
}

const reports: ReportCard[] = [
  {
    to: '/reports/revenue',
    title: 'Doanh thu',
    description: 'Doanh thu cộng dồn theo từng kỳ hóa đơn, cùng KPI đã thu riêng biệt.',
    icon: 'trending-up',
    tone: 'bg-emerald-50 text-emerald-600'
  },
  {
    to: '/reports/occupancy',
    title: 'Công suất',
    description: 'Số phòng đã thuê và tỷ lệ lấp đầy theo tháng.',
    icon: 'home',
    tone: 'bg-sky-50 text-sky-600'
  },
  {
    to: '/reports/debt',
    title: 'Công nợ',
    description: 'Số tiền còn thiếu và quá hạn tổng hợp theo từng tòa nhà.',
    icon: 'trending-down',
    tone: 'bg-red-50 text-red-600'
  }
]
</script>

<template>
  <div class="space-y-6">
    <PageHeader
      title="Báo cáo"
      description="Báo cáo mô hình đọc chỉ dành cho chủ nhà (doanh thu, công suất, công nợ)."
    />

    <div class="grid gap-4 sm:grid-cols-3">
      <RouterLink
        v-for="report in reports"
        :key="report.title"
        :to="report.to"
        class="group rounded-xl border border-slate-200 bg-white p-6 shadow-card transition hover:border-brand-300 hover:shadow-card-hover"
      >
        <span
          class="inline-flex h-11 w-11 items-center justify-center rounded-lg"
          :class="report.tone"
        >
          <AppIcon :name="report.icon" :size="22" />
        </span>
        <h2 class="mt-4 text-lg font-bold text-slate-900">{{ report.title }}</h2>
        <p class="mt-1 text-sm leading-relaxed text-slate-500">{{ report.description }}</p>
        <p class="mt-4 inline-flex items-center gap-1 text-sm font-medium text-brand-600 transition group-hover:text-brand-700">
          Mở báo cáo <AppIcon name="arrow-right" :size="14" />
        </p>
      </RouterLink>
    </div>
  </div>
</template>