/**
 * Money helpers (spec section 10). Money is transported as strings and never
 * used in JS arithmetic; Intl.NumberFormat is used for display only.
 */
export function formatVnd(amount: string): string {
  const value = Number(amount)
  if (Number.isNaN(value)) return amount
  return new Intl.NumberFormat('vi-VN', { maximumFractionDigits: 2 }).format(value)
}
