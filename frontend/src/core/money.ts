export function formatVnd(amount: string): string {
  const value = Number(amount)
  if (Number.isNaN(value)) return amount
  return new Intl.NumberFormat('vi-VN', { maximumFractionDigits: 0 }).format(value)
}

export function formatVndWithSymbol(amount: string): string {
  const value = Number(amount)
  if (Number.isNaN(value)) return amount
  const formatted = new Intl.NumberFormat('vi-VN', { maximumFractionDigits: 0 }).format(value)
  return `${formatted} \u20ab`
}

export function sumVnd(amounts: (string | null | undefined)[]): string {
  let total = 0
  for (const amount of amounts) {
    if (amount == null || amount === '') continue
    const value = Number(amount)
    if (!Number.isNaN(value)) total += Math.round(value * 100)
  }
  return String(total / 100)
}