import { beforeEach, describe, expect, it, vi } from 'vitest'
import { mount, flushPromises } from '@vue/test-utils'
import { createPinia, setActivePinia } from 'pinia'
import GenerateInvoicesView from '../views/GenerateInvoicesView.vue'
import MyInvoicesView from '../views/MyInvoicesView.vue'
import type { Invoice } from '../types'

vi.mock('@/features/buildings/api', () => ({
  listBuildings: vi.fn()
}))

vi.mock('@/features/billing/api', () => ({
  listInvoices: vi.fn(),
  getInvoice: vi.fn(),
  listInvoicesByContract: vi.fn(),
  generateInvoices: vi.fn(),
  issueInvoice: vi.fn(),
  cancelInvoice: vi.fn(),
  regenerateInvoice: vi.fn(),
  addLineItem: vi.fn(),
  updateLineItem: vi.fn(),
  deleteLineItem: vi.fn(),
  listUtilityRates: vi.fn(),
  getUtilityRate: vi.fn(),
  createUtilityRate: vi.fn()
}))

import { listBuildings } from '@/features/buildings/api'
import { generateInvoices, listInvoices } from '@/features/billing/api'

const invoice: Invoice = {
  id: 1,
  contractId: 10,
  roomId: 5,
  buildingId: 2,
  buildingName: 'Sky Tower',
  buildingAddress: '123 Nguyễn Huệ, P. Bến Nghé, Q.1, TP.HCM',
  roomCode: '101',
  billingPeriod: '2026-08',
  issueDate: '2026-08-02',
  dueDate: '2026-09-05',
  status: 'ISSUED',
  subtotal: '2500000',
  total: '2500000',
  paid: '0',
  outstanding: '2500000',
  finalizedAt: '2026-08-02T00:00:00Z',
  cancelledAt: null,
  cancellationReason: null,
  lineItems: [],
  createdAt: '2026-08-01T00:00:00Z',
  updatedAt: '2026-08-01T00:00:00Z'
}

describe('GenerateInvoicesView', () => {
  beforeEach(() => {
    setActivePinia(createPinia())
    vi.clearAllMocks()
    vi.mocked(listBuildings).mockResolvedValue({
      content: [],
      page: { size: 20, number: 0, totalElements: 0, totalPages: 0 }
    })
  })

  it('renders generated invoices with formatted money and links', async () => {
    vi.mocked(generateInvoices).mockResolvedValue({
      billingPeriod: '2026-08',
      generated: [{ id: 1, contractId: 10, roomId: 5, billingPeriod: '2026-08', total: '3090000' }],
      skipped: [],
      failed: []
    })
    const wrapper = mount(GenerateInvoicesView, { global: { plugins: [createPinia()] } })
    await flushPromises()

    await wrapper.find('#billingPeriod').setValue('2026-08')
    await wrapper.find('form').trigger('submit')
    await flushPromises()

    expect(wrapper.text()).toContain('Đã tạo — 2026-08')
    expect(wrapper.text()).toContain('3.090.000')
    expect(wrapper.text()).toContain('Không có hóa đơn nào bị bỏ qua.')
    expect(wrapper.text()).toContain('Không có lỗi nào.')
  })

  it('surfaces BILLING_DATA_INCOMPLETE failures clearly', async () => {
    vi.mocked(generateInvoices).mockResolvedValue({
      billingPeriod: '2026-08',
      generated: [],
      skipped: [{ contractId: 11, roomId: 6, reason: 'Invoice already exists' }],
      failed: [
        {
          contractId: 12,
          roomId: 7,
          code: 'BILLING_DATA_INCOMPLETE',
          message: 'No FINAL reading for meter 3 in 2026-08'
        }
      ]
    })
    const wrapper = mount(GenerateInvoicesView, { global: { plugins: [createPinia()] } })
    await flushPromises()

    await wrapper.find('form').trigger('submit')
    await flushPromises()

    expect(wrapper.text()).toContain('Billing data incomplete')
    expect(wrapper.text()).toContain('No FINAL reading for meter 3 in 2026-08')
    expect(wrapper.text()).toContain('Invoice already exists')
  })
})

describe('MyInvoicesView', () => {
  beforeEach(() => {
    setActivePinia(createPinia())
    vi.clearAllMocks()
  })

  it('renders own invoices read-only with formatted money', async () => {
    vi.mocked(listInvoices).mockResolvedValue({
      content: [invoice],
      page: { size: 20, number: 0, totalElements: 1, totalPages: 1 }
    })
    const wrapper = mount(MyInvoicesView, { global: { plugins: [createPinia()] } })
    await flushPromises()

    expect(wrapper.text()).toContain('Hóa đơn của tôi')
    expect(wrapper.text()).toContain('2026-08')
    expect(wrapper.text()).toContain('2.500.000')
    expect(wrapper.text()).toContain('2026-09-05')
    expect(wrapper.find('button').exists()).toBe(false)
  })

  it('shows an empty state when there are no invoices', async () => {
    vi.mocked(listInvoices).mockResolvedValue({
      content: [],
      page: { size: 20, number: 0, totalElements: 0, totalPages: 0 }
    })
    const wrapper = mount(MyInvoicesView, { global: { plugins: [createPinia()] } })
    await flushPromises()

    expect(wrapper.text()).toContain('Không tìm thấy hóa đơn.')
    expect(wrapper.find('button').exists()).toBe(false)
  })
})