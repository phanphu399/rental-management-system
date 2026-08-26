import { describe, expect, it } from 'vitest'
import { formatVnd, formatVndWithSymbol } from '../money'

describe('formatVnd', () => {
  it('formats integer amounts with vi-VN grouping', () => {
    expect(formatVnd('2500000')).toBe('2.500.000')
  })

  it('formats fractional amounts by rounding to whole number', () => {
    expect(formatVnd('2500000.5')).toBe('2.500.001')
  })

  it('keeps invalid strings as-is', () => {
    expect(formatVnd('abc')).toBe('abc')
  })

  it('formats zero', () => {
    expect(formatVnd('0')).toBe('0')
  })
})

describe('formatVndWithSymbol', () => {
  it('formats with dong sign', () => {
    expect(formatVndWithSymbol('3500000')).toBe('3.500.000 \u20ab')
  })

  it('keeps invalid strings as-is', () => {
    expect(formatVndWithSymbol('abc')).toBe('abc')
  })

  it('formats zero with dong sign', () => {
    expect(formatVndWithSymbol('0')).toBe('0 \u20ab')
  })
})
