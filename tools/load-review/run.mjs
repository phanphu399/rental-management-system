/**
 * Phase 10 — bounded load review for representative read endpoints.
 *
 * Seeds a small dataset through the public API, then measures p50/p95/p99/max
 * latency per read endpoint. Produces JSON on stdout. Deliberately bounded and
 * non-destructive: it creates uniquely-tagged buildings and never asserts on
 * latency (no CI-blocking checks).
 *
 * Usage:
 *   node tools/load-review/run.mjs
 * Env:
 *   BASE      backend base URL             (default http://localhost:8080)
 *   EMAIL     landlord email               (default landlord@e2e.test)
 *   PASSWORD  landlord password            (default Password1)
 *   BUILDINGS number of buildings to seed  (default 5)
 *   ROOMS     rooms per building           (default 6)
 *   ITERATIONS requests per endpoint       (default 150)
 *   WARMUP    warm-up requests per endpoint(default 5)
 */
import crypto from 'node:crypto'

const BASE = process.env.BASE ?? 'http://localhost:8080'
const EMAIL = process.env.EMAIL ?? 'landlord@e2e.test'
const PASSWORD = process.env.PASSWORD ?? 'Password1'
const BUILDINGS = Number(process.env.BUILDINGS ?? 5)
const ROOMS = Number(process.env.ROOMS ?? 6)
const ITERATIONS = Number(process.env.ITERATIONS ?? 150)
const WARMUP = Number(process.env.WARMUP ?? 5)

const period = currentPeriod()

function currentPeriod() {
  const now = new Date()
  return `${now.getFullYear()}-${String(now.getMonth() + 1).padStart(2, '0')}`
}

function tag() {
  return `lr-${Date.now().toString(36)}${crypto.randomBytes(3).toString('hex')}`
}

let token = null
const headers = () => ({ Authorization: `Bearer ${token}`, 'Content-Type': 'application/json' })

async function api(method, path, body, extraHeaders = {}) {
  const res = await fetch(`${BASE}/api/v1${path}`, {
    method,
    headers: { ...headers(), ...extraHeaders },
    body: body === undefined ? undefined : JSON.stringify(body)
  })
  if (!res.ok) {
    throw new Error(`${method} ${path} -> ${res.status} ${await res.text()}`)
  }
  return res.status === 204 ? null : res.json()
}

async function login() {
  const res = await fetch(`${BASE}/api/v1/auth/login`, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ email: EMAIL, password: PASSWORD })
  })
  if (!res.ok) throw new Error(`login -> ${res.status} ${await res.text()}`)
  const data = await res.json()
  token = data.accessToken
}

async function seed() {
  const run = tag()
  const buildingIds = []
  const contractIds = []
  const invoices = []

  for (let b = 0; b < BUILDINGS; b++) {
    const building = await api('POST', '/buildings', {
      name: `${run} B${b}`,
      addressLine1: `Addr ${b}`,
      ward: 'Ward 1',
      district: 'District 1',
      city: 'HCM'
    })
    buildingIds.push(building.id)

    for (let r = 0; r < ROOMS; r++) {
      const room = await api('POST', `/buildings/${building.id}/rooms`, {
        roomCode: `${run}-${b}-${r}`,
        floor: 1,
        roomType: 'BEDROOM',
        area: 20,
        basePrice: '2000000',
        hasWater: false,
        hasElectricity: false,
        hasInternet: false
      })
      const tenant = await api('POST', '/tenants', {
        fullName: `LR Tenant ${b}-${r}`,
        phone: `0900${String(b).padStart(2, '0')}${String(r).padStart(2, '0')}00`
      })
      const contract = await api('POST', '/contracts', {
        roomId: room.id,
        startDate: `${period}-01`,
        endDate: `${Number(period.slice(0, 4)) + 1}-06-30`,
        rentAmount: '2000000',
        agreedDeposit: '2000000',
        paymentDay: 5,
        tenants: [{ tenantId: tenant.id, lead: true }]
      })
      contractIds.push(contract.id)
    }

    const gen = await api('POST', '/invoices/generate', { billingPeriod: period, buildingId: building.id })
    for (const inv of gen.generated) {
      invoices.push(inv)
      await api('POST', `/invoices/${inv.id}/issue`, {})
    }
  }

  for (let i = 0; i < contractIds.length; i += 2) {
    const inv = invoices[i]
    if (!inv) continue
    await api('POST', '/payments', {
      contractId: contractIds[i],
      amount: '2000000',
      method: 'CASH',
      paymentDate: new Date().toISOString().slice(0, 10),
      invoiceIds: [inv.id]
    }, { 'Idempotency-Key': crypto.randomUUID() })
  }

  return { buildingIds, contractIds, invoices }
}

function percentile(sorted, p) {
  if (sorted.length === 0) return 0
  const idx = Math.min(sorted.length - 1, Math.ceil((p / 100) * sorted.length) - 1)
  return sorted[idx]
}

function summarize(samples) {
  const sorted = [...samples].sort((a, b) => a - b)
  const sum = sorted.reduce((a, b) => a + b, 0)
  return {
    n: sorted.length,
    meanMs: round(sum / sorted.length),
    p50Ms: round(percentile(sorted, 50)),
    p95Ms: round(percentile(sorted, 95)),
    p99Ms: round(percentile(sorted, 99)),
    maxMs: round(sorted[sorted.length - 1])
  }
}

const round = (v) => Math.round(v * 10) / 10

async function measure(name, path) {
  for (let i = 0; i < WARMUP; i++) {
    try {
      await api('GET', path)
    } catch {
      // warmup errors tolerated
    }
  }
  const samples = []
  let errors = 0
  for (let i = 0; i < ITERATIONS; i++) {
    const start = process.hrtime.bigint()
    try {
      await api('GET', path)
      const end = process.hrtime.bigint()
      samples.push(Number(end - start) / 1e6)
    } catch (error) {
      errors++
    }
  }
  return { endpoint: path, errors, ...summarize(samples) }
}

async function main() {
  await login()
  const seedStart = process.hrtime.bigint()
  const { buildingIds, invoices } = await seed()
  const seedMs = Number(process.hrtime.bigint() - seedStart) / 1e6

  const firstBuilding = buildingIds[0]
  const paidInvoice = invoices[0]

  const results = []
  results.push(await measure('buildings (page size 20)', '/buildings?page=0&size=20'))
  results.push(await measure('buildings (page size 100)', '/buildings?page=0&size=100'))
  results.push(await measure('rooms of building', `/buildings/${firstBuilding}/rooms`))
  results.push(await measure('invoices (page size 100)', '/invoices?page=0&size=100'))
  results.push(
    await measure('invoices (filtered by period+building)', `/invoices?billingPeriod=${period}&buildingId=${firstBuilding}&page=0&size=100`)
  )
  results.push(await measure('debt overview', '/debt'))
  results.push(await measure('invoice detail', `/invoices/${paidInvoice.id}`))
  results.push(await measure('reports/revenue (one period)', `/reports/revenue?from=${period}&to=${period}&size=20`))
  results.push(await measure('reports/debt', '/reports/debt?size=100'))

  const report = {
    environment: {
      base: BASE,
      landlord: EMAIL,
      java: process.version,
      node: process.version
    },
    seed: { buildings: BUILDINGS, roomsPerBuilding: ROOMS, contracts: BUILDINGS * ROOMS, seedMs: round(seedMs) },
    results
  }
  console.log(JSON.stringify(report, null, 2))
}

main().catch((error) => {
  console.error(error)
  process.exit(1)
})