import { expect, test } from '@playwright/test'

const EMAIL = process.env.E2E_LANDLORD_EMAIL ?? 'landlord@e2e.test'
const PASSWORD = process.env.E2E_LANDLORD_PASSWORD ?? 'Password1'

test.describe('authentication hardening', () => {
  test('landlord signs in, sees profile, then signs out', async ({ page }) => {
    await page.goto('/login')
    await page.locator('#email').fill(EMAIL)
    await page.locator('#password').fill(PASSWORD)
    await page.getByRole('button', { name: 'Đăng nhập' }).click()

    await expect(page).toHaveURL(/\/me/)
    await expect(page.getByText(EMAIL)).toBeVisible()
    await expect(page.getByText('LANDLORD', { exact: true })).toBeVisible()

    await page.getByRole('button', { name: 'Đăng xuất' }).click()
    await expect(page).toHaveURL(/\/login/)
    await expect(page.locator('#email')).toBeVisible()
  })

  test('wrong password is rejected with the generic message', async ({ page }) => {
    await page.goto('/login')
    await page.locator('#email').fill(EMAIL)
    await page.locator('#password').fill('WrongPass1')
    await page.getByRole('button', { name: 'Đăng nhập' }).click()

    await expect(page).toHaveURL(/\/login/)
    await expect(page.getByText('Invalid email or password')).toBeVisible()
  })

  test('protected routes redirect unauthenticated users to login', async ({ page }) => {
    await page.goto('/invoices')
    await expect(page).toHaveURL(/\/login/)

    await page.goto('/payments/new')
    await expect(page).toHaveURL(/\/login/)
  })
})