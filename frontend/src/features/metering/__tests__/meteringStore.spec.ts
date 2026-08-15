import { beforeEach, describe, expect, it, vi } from 'vitest'
import { createPinia, setActivePinia } from 'pinia'
import { useMeteringStore } from '../store'
import { createMeter, deleteMeter, listMeters, replaceMeter, updateMeter } from '../api'
import type { Meter, MeterReplacement } from '../types'

vi.mock('@/features/metering/api', () => ({
  listMeters: vi.fn(),
  getMeter: vi.fn(),
  createMeter: vi.fn(),
  updateMeter: vi.fn(),
  deleteMeter: vi.fn(),
  replaceMeter: vi.fn(),
  listReadings: vi.fn(),
  getReading: vi.fn(),
  createReading: vi.fn(),
  updateReading: vi.fn(),
  finalizeReading: vi.fn(),
  correctReading: vi.fn(),
  deleteReading: vi.fn(),
  listCorrections: vi.fn(),
  listRoomMeters: vi.fn(),
  listRoomReadings: vi.fn()
}))

const meter: Meter = {
  id: 1,
  roomId: 1,
  meterType: 'ELECTRICITY',
  serialNumber: 'EL-1001',
  installedAt: '2026-08-01',
  removedAt: null,
  status: 'ACTIVE',
  createdAt: '2026-08-01T00:00:00Z',
  updatedAt: '2026-08-01T00:00:00Z'
}

describe('meteringStore', () => {
  beforeEach(() => {
    setActivePinia(createPinia())
    vi.clearAllMocks()
  })

  it('fetchMeters stores the meters for a room', async () => {
    vi.mocked(listMeters).mockResolvedValue([meter])
    const store = useMeteringStore()
    await store.fetchMeters(1)

    expect(listMeters).toHaveBeenCalledWith(1)
    expect(store.meters).toEqual([meter])
  })

  it('save creates a meter and refreshes the room list', async () => {
    const payload = {
      roomId: 1,
      meterType: 'ELECTRICITY' as const,
      serialNumber: 'EL-1002',
      installedAt: '2026-08-02'
    }
    vi.mocked(createMeter).mockResolvedValue({ ...meter, id: 2, serialNumber: 'EL-1002' })
    vi.mocked(listMeters).mockResolvedValue([meter, { ...meter, id: 2, serialNumber: 'EL-1002' }])
    const store = useMeteringStore()

    await expect(store.save(1, payload)).resolves.toMatchObject({ id: 2 })
    expect(createMeter).toHaveBeenCalledWith(payload)
    expect(store.meters).toHaveLength(2)
  })

  it('save updates only the serial number when an id is given', async () => {
    const payload = {
      roomId: 1,
      meterType: 'ELECTRICITY' as const,
      serialNumber: 'EL-9999',
      installedAt: '2026-08-01'
    }
    vi.mocked(updateMeter).mockResolvedValue({ ...meter, serialNumber: 'EL-9999' })
    vi.mocked(listMeters).mockResolvedValue([{ ...meter, serialNumber: 'EL-9999' }])
    const store = useMeteringStore()

    await store.save(1, payload, 1)
    expect(updateMeter).toHaveBeenCalledWith(1, { serialNumber: 'EL-9999' })
    expect(store.meters[0].serialNumber).toBe('EL-9999')
  })

  it('remove deletes the meter', async () => {
    vi.mocked(deleteMeter).mockResolvedValue(undefined)
    const store = useMeteringStore()

    await store.remove(1)
    expect(deleteMeter).toHaveBeenCalledWith(1)
  })

  it('replace delegates and refreshes the room list', async () => {
    const replacement: MeterReplacement = {
      oldMeter: meter,
      newMeter: { ...meter, id: 3, serialNumber: 'EL-2001' },
      closingReading: {
        id: 5,
        meterId: 1,
        readingDate: '2026-08-31',
        billingPeriod: '2026-08',
        value: '1500',
        previousValue: '1000',
        consumption: '500',
        source: 'MANUAL',
        status: 'FINAL',
        eligibleForBilling: true,
        note: null,
        recordedBy: 1,
        createdAt: '2026-08-31T00:00:00Z',
        updatedAt: '2026-08-31T00:00:00Z'
      }
    }
    const payload = {
      closingReadingDate: '2026-08-31',
      closingReadingValue: '1500',
      closingReadingSource: 'MANUAL' as const,
      newSerialNumber: 'EL-2001',
      newInstalledAt: '2026-08-31'
    }
    vi.mocked(replaceMeter).mockResolvedValue(replacement)
    vi.mocked(listMeters).mockResolvedValue([replacement.newMeter])
    const store = useMeteringStore()

    await expect(store.replace(1, 1, payload)).resolves.toEqual(replacement)
    expect(replaceMeter).toHaveBeenCalledWith(1, payload)
    expect(store.meters).toEqual([replacement.newMeter])
  })

  it('save surfaces a serial-conflict message', async () => {
    const payload = {
      roomId: 1,
      meterType: 'ELECTRICITY' as const,
      serialNumber: 'EL-1001',
      installedAt: '2026-08-02'
    }
    vi.mocked(createMeter).mockRejectedValue({
      isAxiosError: true,
      response: { status: 409, data: { code: 'METER_SERIAL_ALREADY_USED', message: 'A meter with this serial number already exists', errors: [] } }
    })
    const store = useMeteringStore()

    await expect(store.save(1, payload)).rejects.toBeDefined()
    expect(store.errorMessage).toBe('A meter with this serial number already exists')
  })
})
