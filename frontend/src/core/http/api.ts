import axios from 'axios'

export interface HealthResponse {
  status: string
  service: string
  time: string
}

const http = axios.create({
  baseURL: '/api/v1'
})

export async function getHealth(): Promise<HealthResponse> {
  const { data } = await http.get<HealthResponse>('/health')
  return data
}

export default http