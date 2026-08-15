import http from '@/core/http/api'
import type { Tenant } from './types'

export async function listTenants(page = 0, size = 100): Promise<{ content: Tenant[] }> {
  const { data } = await http.get<{ content: Tenant[] }>('/tenants', { params: { page, size, sort: 'id' } })
  return data
}
