import http from '@/core/http/api'

export async function sendEmail(to: string, subject: string, body: string): Promise<void> {
  await http.post('/emails/send', { to, subject, body })
}
