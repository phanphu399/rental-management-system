import { describe, expect, it } from 'vitest'
import { formatVnd } from '../money'

describe('formatVnd', () => {
  it('formats integer amounts with vi-VN grouping', () => {
    expect(formatVnd('2500000')).toBe('2.500.000')
  })

  it('formats fractional amounts without changing the value', () => {
    expect(formatVnd('2500000.5')).toContain('2.500.000')
    expect(formatVnd('2500000.5')).toContain('5')
  })

  it('keeps invalid strings as-is', () => {
    expect(formatVnd('abc')).toBe('abc')
  })

  it('formats zero', () => {
    expect(formatVnd('0')).toBe('0')
  })
})
