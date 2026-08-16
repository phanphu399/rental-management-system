<script setup lang="ts">
import { useReportsStore } from '../store'
</script>

<template>
  <main class="min-h-screen bg-slate-50">
    <div class="mx-auto max-w-5xl px-4 py-8">
      <div>
        <h1 class="text-2xl font-bold text-slate-800">Reports</h1>
        <p class="mt-1 text-sm text-slate-500">
          Landlord-only read-model reports (revenue, occupancy, debt).
        </p>
      </div>

      <RouterLink to="/me" class="mt-4 inline-block text-sm text-slate-600 hover:underline">&larr; Back to account</RouterLink>

      <div class="mt-6 grid gap-4 sm:grid-cols-3">
        <RouterLink
          :to="{ name: 'report-revenue' }"
          class="rounded-lg bg-white p-5 shadow hover:shadow-md"
        >
          <h2 class="text-lg font-semibold text-slate-800">Revenue</h2>
          <p class="mt-1 text-sm text-slate-500">
            Accrued revenue per billing period, plus a separate collected KPI.
          </p>
        </RouterLink>
        <RouterLink
          :to="{ name: 'report-occupancy' }"
          class="rounded-lg bg-white p-5 shadow hover:shadow-md"
        >
          <h2 class="text-lg font-semibold text-slate-800">Occupancy</h2>
          <p class="mt-1 text-sm text-slate-500">
            Monthly occupied rooms and occupancy rate.
          </p>
        </RouterLink>
        <RouterLink
          :to="{ name: 'report-debt' }"
          class="rounded-lg bg-white p-5 shadow hover:shadow-md"
        >
          <h2 class="text-lg font-semibold text-slate-800">Debt</h2>
          <p class="mt-1 text-sm text-slate-500">
            Derived outstanding and overdue amounts per building.
          </p>
        </RouterLink>
      </div>
    </div>
  </main>
</template>