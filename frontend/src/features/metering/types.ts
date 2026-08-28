export type MeterType = 'ELECTRICITY' | 'WATER'
export type MeterStatus = 'ACTIVE' | 'RETIRED'
export type ReadingSource = 'MANUAL' | 'IMPORTED' | 'ESTIMATED'
export type MeterReadingStatus = 'DRAFT' | 'FINAL'

export interface Meter {
  id: number
  roomId: number
  meterType: MeterType
  serialNumber: string
  installedAt: string
  removedAt: string | null
  status: MeterStatus
  createdAt: string
  updatedAt: string
}

export interface ReadingCorrection {
  id: number
  originalValue: string
  correctedValue: string
  reason: string
  correctedBy: number
  createdAt: string
}

export interface MeterReading {
  id: number
  meterId: number
  readingDate: string
  billingPeriod: string
  value: string
  previousValue: string
  consumption: string
  source: ReadingSource
  status: MeterReadingStatus
  eligibleForBilling: boolean
  note: string | null
  recordedBy: number
  createdAt: string
  updatedAt: string
  corrections?: ReadingCorrection[]
}

export interface MeterReplacement {
  oldMeter: Meter
  newMeter: Meter
  closingReading: MeterReading
}

export interface CreateMeterPayload {
  roomId: number
  meterType: MeterType
  serialNumber: string
  installedAt: string
  initialReadingValue?: string
  initialReadingDate?: string
  initialReadingSource?: ReadingSource
}

export interface UpdateMeterPayload {
  serialNumber: string
}

export interface ReplaceMeterPayload {
  closingReadingDate: string
  closingReadingValue: string
  closingReadingSource: ReadingSource
  newSerialNumber: string
  newInstalledAt: string
  initialReadingValue?: string
  initialReadingDate?: string
  initialReadingSource?: ReadingSource
}

export interface CreateReadingPayload {
  readingDate: string
  billingPeriod: string
  value: string
  source: ReadingSource
  note?: string | null
}

export interface CorrectReadingPayload {
  correctedValue: string
  reason: string
}

/** One row of the bulk monthly reading grid (created by the backend). */
export interface BulkReadingEntry {
  meterId: number
  roomId: number
  roomCode: string
  floor: number
  roomType: string
  meterType: MeterType
  serialNumber: string
  billingPeriod: string
  lastReadingValue: string | null
  lastReadingPeriod: string | null
  readingId: number | null
  currentValue: string | null
  status: MeterReadingStatus | null
}

export interface Paged<T> {
  content: T[]
  page: {
    size: number
    number: number
    totalElements: number
    totalPages: number
  }
}
