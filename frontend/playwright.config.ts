import { defineConfig, devices } from '@playwright/test'
import fs from 'node:fs'
import path from 'node:path'
import { fileURLToPath } from 'node:url'

const isWindows = process.platform === 'win32'
const CI = Boolean(process.env.CI)

const configDir = path.dirname(fileURLToPath(import.meta.url))

/**
 * Loads docker/.env (gitignored, local-only) so the e2e backend connects to the
 * same Postgres the app uses locally. CI passes explicit DB_* / APP_BOOTSTRAP_*
 * variables instead.
 */
function loadDockerEnv(): Record<string, string> {
  const envFile = path.resolve(configDir, '../docker/.env')
  const vars: Record<string, string> = {}
  if (fs.existsSync(envFile)) {
    for (const line of fs.readFileSync(envFile, 'utf8').split(/\r?\n/)) {
      const match = line.match(/^\s*([A-Z0-9_]+)\s*=\s*(.*)\s*$/)
      if (match) vars[match[1]] = match[2].replace(/^["']|["']$/g, '').trim()
    }
  }
  return vars
}

const docker = loadDockerEnv()
const landlordEmail = process.env.E2E_LANDLORD_EMAIL ?? 'landlord@e2e.test'
const landlordPassword = process.env.E2E_LANDLORD_PASSWORD ?? 'Password1'

const backendEnv = {
  ...process.env,
  DB_URL:
    process.env.DB_URL ??
    `jdbc:postgresql://localhost:${docker.POSTGRES_PORT ?? '5432'}/${docker.POSTGRES_DB ?? 'rental_management'}`,
  DB_USERNAME: process.env.DB_USERNAME ?? docker.POSTGRES_USER ?? 'rental',
  DB_PASSWORD: process.env.DB_PASSWORD ?? docker.POSTGRES_PASSWORD ?? 'change-me-strong-password',
  APP_BOOTSTRAP_EMAIL: landlordEmail,
  APP_BOOTSTRAP_PASSWORD: landlordPassword
}

export default defineConfig({
  testDir: './e2e',
  fullyParallel: false,
  workers: 1,
  retries: CI ? 2 : 0,
  reporter: CI ? 'github' : 'list',
  use: {
    baseURL: 'http://localhost:5173',
    trace: 'on-first-retry'
  },
  projects: [{ name: 'chromium', use: { ...devices['Desktop Chrome'] } }],
  webServer: [
    {
      command: isWindows ? 'mvnw.cmd spring-boot:run' : './mvnw spring-boot:run',
      cwd: '../backend',
      url: 'http://localhost:8080/api/v1/health',
      timeout: 300_000,
      reuseExistingServer: !CI,
      env: backendEnv
    },
    {
      command: 'npm run dev',
      url: 'http://localhost:5173',
      timeout: 120_000,
      reuseExistingServer: !CI
    }
  ]
})