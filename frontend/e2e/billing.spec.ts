import { expect, test } from '@playwright/test'
import { currentBillingPeriod, seedBillingFlow } from './helpers/seed'

const EMAIL = process.env.E2E_LANDLORD_EMAIL ?? 'landlord@e2e.test'
const PASSWORD = process.env.E2E_LANDLORD_PASSWORD ?? 'Password1'

test.describe('billing hardening e2e', () => {
  test('landlord generates, issues and settles an invoice end-to-end', async ({ page, request }) => {
    await page.goto('/login')
    await page.locator('#email').fill(EMAIL)
    await page.locator('#password').fill(PASSWORD)
    await page.getByRole('button', { name: 'Đăng nhập' }).click()
    await expect(page).toHaveURL(/\/me/)

    const token = await page.evaluate(() => localStorage.getItem('rental-management.accessToken'))
    expect(token).toBeTruthy()

    const period = await currentBillingPeriod()
    const seed = await seedBillingFlow(request, token!, period)
    const formattedTotal = new Intl.NumberFormat('vi-VN').format(seed.invoiceTotal)

    await page.goto(`/invoices/${seed.invoiceId}`)
    await expect(page.getByText('ISSUED')).toBeVisible()
    await expect(page.getByText(`${formattedTotal} VND`, { exact: true }).first()).toBeVisible()

    await page.goto('/payments/new')
    await page.locator('select').first().selectOption(String(seed.contractId))
    await expect(page.locator('label', { hasText: `#${seed.invoiceId}` })).toBeVisible()
    await page.locator('input[placeholder="2500000"]').fill(String(seed.invoiceTotal))
    await page.getByRole('button', { name: 'Ghi nhận thanh toán' }).click()

    await page.waitForURL(/\/payments\/\d+/)
    await expect(page.getByText('RECORDED', { exact: true })).toBeVisible()
    await expect(page.getByText(`${formattedTotal} VND`, { exact: true }).first()).toBeVisible()

    await page.goto(`/invoices/${seed.invoiceId}`)
    await expect(page.getByText('PAID', { exact: true })).toBeVisible()
    await expect(page.getByText('0 VND', { exact: true })).toBeVisible()
  })
})