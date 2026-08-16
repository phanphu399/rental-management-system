import { beforeEach, describe, expect, it, vi } from 'vitest'
import { createPinia, setActivePinia } from 'pinia'
import { useAiStore } from '../store'
import { fetchAnomalies, fetchConsumptionAnalysis, queryAi } from '../api'
import type { AiAnomalyRow, AiConsumptionRow } from '../types'

vi.mock('@/features/ai/api', () => ({
  queryAi: vi.fn(),
  fetchConsumptionAnalysis: vi.fn(),
  fetchAnomalies: vi.fn()
}))

const consumption: AiConsumptionRow = {
  roomId: 5,
  roomCode: 'A-101',
  from: '2026-08',
  to: '2026-08',
  totalConsumption: '100',
  readingCount: 1
}

const anomaly: AiAnomalyRow = {
  roomId: 5,
  roomCode: 'A-101',
  period: '2026-08',
  consumption: '600',
  baselineAverage: '200',
  ratio: 3.0,
  confidence: 'HIGH',
  isSuggestion: true,
  reason: 'Consumption is 3.00x the trailing 3-month average.'
}

describe('aiStore', () => {
  beforeEach(() => {
    setActivePinia(createPinia())
    vi.clearAllMocks()
  })

  it('sendQuery appends the user message and the assistant answer', async () => {
    vi.mocked(queryAi).mockResolvedValue({
      intent: 'ROOM_CONSUMPTION',
      answer: 'Room A-101 consumed 100 kWh in 2026-08.',
      data: [consumption],
      aiGenerated: true,
      needsClarification: false
    })
    const store = useAiStore()
    await store.sendQuery('tieu thu dien phong 1')
    expect(queryAi).toHaveBeenCalledWith('tieu thu dien phong 1')
    expect(store.chatMessages).toEqual([
      { role: 'user', text: 'tieu thu dien phong 1' },
      { role: 'assistant', text: 'Room A-101 consumed 100 kWh in 2026-08.' }
    ])
    expect(store.querying).toBe(false)
  })

  it('sendQuery surfaces a failure message on error', async () => {
    vi.mocked(queryAi).mockRejectedValue({
      isAxiosError: true,
      response: { status: 422, data: { code: 'AI_INTENT_UNSUPPORTED', message: 'Intent not supported', errors: [] } }
    })
    const store = useAiStore()
    await expect(store.sendQuery('xin chao')).rejects.toBeDefined()
    expect(store.errorMessage).toBe('Intent not supported')
  })

  it('loadConsumption stores rows for the given building and range', async () => {
    vi.mocked(fetchConsumptionAnalysis).mockResolvedValue([consumption])
    const store = useAiStore()
    await store.loadConsumption(7, '2026-08', '2026-11', 'ELECTRICITY')
    expect(fetchConsumptionAnalysis).toHaveBeenCalledWith(7, '2026-08', '2026-11', 'ELECTRICITY')
    expect(store.consumptionRows).toEqual([consumption])
    expect(store.loading).toBe(false)
  })

  it('loadAnomalies stores rows for the given building and period', async () => {
    vi.mocked(fetchAnomalies).mockResolvedValue([anomaly])
    const store = useAiStore()
    await store.loadAnomalies(7, '2026-08', 'ELECTRICITY')
    expect(fetchAnomalies).toHaveBeenCalledWith(7, '2026-08', 'ELECTRICITY')
    expect(store.anomalyRows).toEqual([anomaly])
    expect(store.loading).toBe(false)
  })
})