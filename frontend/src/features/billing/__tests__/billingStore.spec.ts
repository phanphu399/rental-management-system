import { beforeEach, describe, expect, it, vi } from 'vitest'
import { createPinia, setActivePinia } from 'pinia'
import { useBillingStore } from '../store'
import {
  addLineItem,
  cancelInvoice,
  createUtilityRate,
  deleteLineItem,
  generateInvoices,
  getInvoice,
  issueInvoice,
  listInvoices,
  listUtilityRates,
  regenerateInvoice,
  updateLineItem
} from '../api'
import type { Invoice, UtilityRate } from '../types'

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

const invoice: Invoice = {
  id: 1,
  contractId: 10,
  roomId: 5,
  buildingId: 2,
  buildingName: 'Sky Tower',
  buildingAddress: '123 Nguyễn Huệ, P. Bến Nghé, Q.1, TP.HCM',
  roomCode: '101',
  billingPeriod: '2026-08',
  issueDate: null,
  dueDate: null,
  status: 'DRAFT',
  subtotal: '2500000',
  total: '2500000',
  paid: '0',
  outstanding: '2500000',
  finalizedAt: null,
  cancelledAt: null,
  cancellationReason: null,
  lineItems: [],
  createdAt: '2026-08-01T00:00:00Z',
  updatedAt: '2026-08-01T00:00:00Z'
}

const issued: Invoice = { ...invoice, status: 'ISSUED', issueDate: '2026-08-02', dueDate: '2026-09-05' }

const rate: UtilityRate = {
  id: 1,
  buildingId: 2,
  meterType: 'ELECTRICITY',
  rate: '3500',
  effectiveFrom: '2026-08',
  createdBy: 1,
  createdAt: '2026-08-01T00:00:00Z'
}

describe('billingStore', () => {
  beforeEach(() => {
    setActivePinia(createPinia())
    vi.clearAllMocks()
  })

  it('fetchInvoices stores the page and keeps money as strings', async () => {
    vi.mocked(listInvoices).mockResolvedValue({
      content: [invoice],
      page: { size: 20, number: 0, totalElements: 1, totalPages: 1 }
    })
    const store = useBillingStore()
    await store.fetchInvoices({ billingPeriod: '2026-08' })

    expect(listInvoices).toHaveBeenCalledWith({ billingPeriod: '2026-08' }, 0)
    expect(store.invoices).toEqual([invoice])
    expect(store.totalElements).toBe(1)
    expect(store.invoices[0].total).toBe('2500000')
  })

  it('fetchInvoice returns a single invoice', async () => {
    vi.mocked(getInvoice).mockResolvedValue({ ...invoice, lineItems: [] })
    const store = useBillingStore()

    await expect(store.fetchInvoice(1)).resolves.toEqual(invoice)
    expect(getInvoice).toHaveBeenCalledWith(1)
  })

  it('generate stores the result on success', async () => {
    vi.mocked(generateInvoices).mockResolvedValue({
      billingPeriod: '2026-08',
      generated: [{ id: 1, contractId: 10, roomId: 5, billingPeriod: '2026-08', total: '3090000' }],
      skipped: [],
      failed: []
    })
    const store = useBillingStore()

    await store.generate({ billingPeriod: '2026-08' })
    expect(generateInvoices).toHaveBeenCalledWith({ billingPeriod: '2026-08' })
    expect(store.lastGenerate?.generated).toHaveLength(1)
    expect(store.lastGenerate?.failed).toHaveLength(0)
  })

  it('generate surfaces a partial failure without throwing', async () => {
    vi.mocked(generateInvoices).mockResolvedValue({
      billingPeriod: '2026-08',
      generated: [{ id: 1, contractId: 10, roomId: 5, billingPeriod: '2026-08', total: '3090000' }],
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
    const store = useBillingStore()

    await expect(store.generate({ billingPeriod: '2026-08' })).resolves.toBeDefined()
    expect(store.lastGenerate?.failed[0].code).toBe('BILLING_DATA_INCOMPLETE')
    expect(store.lastGenerate?.skipped[0].reason).toContain('already exists')
    expect(store.errorMessage).toBeNull()
  })

  it('generate surfaces an error message when the API call fails', async () => {
    vi.mocked(generateInvoices).mockRejectedValue({
      isAxiosError: true,
      response: { status: 400, data: { code: 'VALIDATION_FAILED', message: 'billingPeriod must be provided', errors: [] } }
    })
    const store = useBillingStore()

    await expect(store.generate({ billingPeriod: '' })).rejects.toBeDefined()
    expect(store.errorMessage).toBe('billingPeriod must be provided')
  })

  it('issue delegates and returns the issued invoice', async () => {
    vi.mocked(issueInvoice).mockResolvedValue(issued)
    const store = useBillingStore()

    await expect(store.issue(1)).resolves.toEqual(issued)
    expect(issueInvoice).toHaveBeenCalledWith(1)
  })

  it('cancel delegates with the reason', async () => {
    vi.mocked(cancelInvoice).mockResolvedValue({ ...invoice, status: 'CANCELLED', cancellationReason: 'Duplicate' })
    const store = useBillingStore()

    await expect(store.cancel(1, 'Duplicate')).resolves.toMatchObject({ status: 'CANCELLED' })
    expect(cancelInvoice).toHaveBeenCalledWith(1, 'Duplicate')
  })

  it('regenerate delegates', async () => {
    vi.mocked(regenerateInvoice).mockResolvedValue(invoice)
    const store = useBillingStore()

    await store.regenerate(1)
    expect(regenerateInvoice).toHaveBeenCalledWith(1)
  })

  it('addLine delegates and preserves the string amount', async () => {
    vi.mocked(addLineItem).mockResolvedValue({
      ...invoice,
      subtotal: '2701000',
      total: '2701000',
      lineItems: [
        {
          id: 20,
          type: 'INTERNET',
          description: 'Internet',
          quantity: '1',
          unit: 'month',
          unitPrice: '201000',
          rawAmount: '201000',
          amount: '201000',
          sourceMeterReadingId: null,
          sourceUtilityRateId: null
        }
      ]
    })
    const store = useBillingStore()

    await store.addLine(1, { type: 'INTERNET', description: 'Internet', amount: '201000' })
    expect(addLineItem).toHaveBeenCalledWith(1, { type: 'INTERNET', description: 'Internet', amount: '201000' })
  })

  it('updateLine delegates with the manual line payload', async () => {
    vi.mocked(updateLineItem).mockResolvedValue(invoice)
    const store = useBillingStore()

    await store.updateLine(1, 20, { description: 'Internet 2', amount: '202000' })
    expect(updateLineItem).toHaveBeenCalledWith(1, 20, { description: 'Internet 2', amount: '202000' })
  })

  it('removeLine delegates', async () => {
    vi.mocked(deleteLineItem).mockResolvedValue(invoice)
    const store = useBillingStore()

    await store.removeLine(1, 20)
    expect(deleteLineItem).toHaveBeenCalledWith(1, 20)
  })

  it('fetchUtilityRates stores the page', async () => {
    vi.mocked(listUtilityRates).mockResolvedValue({
      content: [rate],
      page: { size: 20, number: 0, totalElements: 1, totalPages: 1 }
    })
    const store = useBillingStore()

    await store.fetchUtilityRates(2, 'ELECTRICITY')
    expect(listUtilityRates).toHaveBeenCalledWith(2, 'ELECTRICITY')
    expect(store.utilityRates).toEqual([rate])
  })

  it('createRate delegates and keeps the rate as a string', async () => {
    vi.mocked(createUtilityRate).mockResolvedValue(rate)
    const store = useBillingStore()

    await expect(
      store.createRate({ buildingId: 2, meterType: 'ELECTRICITY', rate: '3500', effectiveFrom: '2026-08' })
    ).resolves.toEqual(rate)
    expect(createUtilityRate).toHaveBeenCalledWith({
      buildingId: 2,
      meterType: 'ELECTRICITY',
      rate: '3500',
      effectiveFrom: '2026-08'
    })
  })
})