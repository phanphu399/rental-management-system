import type { APIRequestContext } from '@playwright/test'

const BASE = 'http://localhost:5173/api/v1'

async function post(request: APIRequestContext, token: string, path: string, body: unknown): Promise<any> {
  const res = await request.post(`${BASE}${path}`, {
    headers: { Authorization: `Bearer ${token}` },
    data: body
  })
  if (!res.ok()) {
    throw new Error(`POST ${path} -> ${res.status()} ${await res.text()}`)
  }
  return res.json()
}

function rand(): string {
  return Date.now().toString(36) + Math.random().toString(36).slice(2, 6)
}

export interface BillingSeed {
  buildingId: number
  roomId: number
  tenantId: number
  contractId: number
  invoiceId: number
  invoiceTotal: number
}

/**
 * Seeds a RENT-only billing flow (room has no utilities, no meter readings so
 * the generated invoice is a single rent line) and returns the created ids.
 */
export async function seedBillingFlow(
  request: APIRequestContext,
  token: string,
  period: string
): Promise<BillingSeed> {
  const tag = rand()

  const building = await post(request, token, '/buildings', {
    name: `E2E Building ${tag}`,
    addressLine1: '123 Test St',
    ward: 'Ward 1',
    district: 'District 1',
    city: 'HCM'
  })
  const buildingId = building.id

  const room = await post(request, token, `/buildings/${buildingId}/rooms`, {
    roomCode: `E2E-${tag}`,
    floor: 1,
    roomType: 'BEDROOM',
    area: 20,
    basePrice: '2000000',
    hasWater: false,
    hasElectricity: false,
    hasInternet: false
  })
  const roomId = room.id

  const tenant = await post(request, token, '/tenants', {
    fullName: 'E2E Tenant',
    phone: '0900000000'
  })
  const tenantId = tenant.id

  const contract = await post(request, token, '/contracts', {
    roomId,
    startDate: `${period}-01`,
    endDate: `${Number(period.slice(0, 4)) + 1}-06-30`,
    rentAmount: '2000000',
    agreedDeposit: '2000000',
    paymentDay: 5,
    tenants: [{ tenantId, lead: true }]
  })
  const contractId = contract.id

  const generated = await post(request, token, '/invoices/generate', {
    billingPeriod: period,
    buildingId
  })
  const invoiceId = generated.generated[0].id

  const issued = await post(request, token, `/invoices/${invoiceId}/issue`, {})
  return {
    buildingId,
    roomId,
    tenantId,
    contractId,
    invoiceId,
    invoiceTotal: Number(issued.total)
  }
}

export async function currentBillingPeriod(): Promise<string> {
  const now = new Date()
  return `${now.getFullYear()}-${String(now.getMonth() + 1).padStart(2, '0')}`
}