/** Closed whitelist of AI intents for V1 (Phase 9, spec section 26). */
export type AiIntent =
  | 'ROOM_DEBTORS'
  | 'BUILDING_REVENUE'
  | 'ROOM_CONSUMPTION'
  | 'CONSUMPTION_ANOMALY'
  | 'OCCUPANCY'

export type MeterType = 'ELECTRICITY' | 'WATER'

/** One authoritative contract-debt row enriched for AI display. */
export interface AiDebtorRow {
  contractId: number
  roomId: number | null
  roomCode: string | null
  totalOutstanding: string
  overdueAmount: string
  invoiceCount: number
}

/** Consumption read-model row for a room; consumption values are strings. */
export interface AiConsumptionRow {
  roomId: number
  roomCode: string | null
  from: string
  to: string
  totalConsumption: string
  readingCount: number
}

/** Deterministic consumption-anomaly suggestion (always advisory). */
export interface AiAnomalyRow {
  roomId: number
  roomCode: string | null
  period: string
  consumption: string
  baselineAverage: string
  ratio: number
  confidence: string
  isSuggestion: boolean
  reason: string
}

/** Revenue read-model row reused inside AI answers. */
export interface AiRevenueRow {
  billingPeriod: string
  totalInvoiced: string
  totalCollected: string
}

/** Occupancy read-model row reused inside AI answers. */
export interface AiOccupancyRow {
  billingPeriod: string
  occupiedRooms: number
  totalRooms: number
  occupancyRate: number
}

/** AI chat response (approved Phase 9 shape). */
export interface AiQueryResponse {
  intent: AiIntent | null
  answer: string
  data: AiDebtorRow[] | AiConsumptionRow[] | AiAnomalyRow[] | AiRevenueRow[] | AiOccupancyRow[]
  aiGenerated: boolean
  needsClarification: boolean
}

/** A rendered chat message. */
export interface AiChatMessage {
  role: 'user' | 'assistant'
  text: string
}