import { getAccessToken } from './api'

async function fetchPdfBlob(url: string): Promise<Blob> {
  const token = getAccessToken()
  const headers: Record<string, string> = {}
  if (token) headers['Authorization'] = `Bearer ${token}`

  const response = await fetch(url, { headers, credentials: 'include' })
  if (!response.ok) {
    let detail = ''
    try {
      const body = await response.json()
      detail = body?.message || body?.error || ''
    } catch {
      // response was not JSON
    }
    throw new Error(detail || `PDF request failed: ${response.status}`)
  }
  return response.blob()
}

export async function exportPdf(url: string, filename: string): Promise<void> {
  const blob = await fetchPdfBlob(url)
  const blobUrl = URL.createObjectURL(blob)
  try {
    const a = document.createElement('a')
    a.href = blobUrl
    a.download = filename
    document.body.appendChild(a)
    a.click()
    document.body.removeChild(a)
  } finally {
    setTimeout(() => URL.revokeObjectURL(blobUrl), 30_000)
  }
}

export async function viewPdf(url: string): Promise<void> {
  const blob = await fetchPdfBlob(url)
  const blobUrl = URL.createObjectURL(blob)
  try {
    const newWindow = window.open('', '_blank')
    if (newWindow) {
      newWindow.document.write(
        `<html><head><title>PDF Viewer</title></head>` +
        `<body style="margin:0"><embed width="100%" height="100%" src="${blobUrl}" type="application/pdf"/></body></html>`
      )
    } else {
      window.location.href = blobUrl
    }
  } finally {
    setTimeout(() => URL.revokeObjectURL(blobUrl), 60_000)
  }
}
