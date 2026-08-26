const ACCESS_TOKEN_KEY = 'rental-management.accessToken'

function getToken(): string | null {
  try {
    return localStorage.getItem(ACCESS_TOKEN_KEY)
  } catch {
    return null
  }
}

async function fetchPdfBlob(url: string): Promise<Blob> {
  const token = getToken()
  const headers: Record<string, string> = {}
  if (token) headers['Authorization'] = `Bearer ${token}`

  const response = await fetch(url, { headers, credentials: 'include' })
  if (!response.ok) {
    throw new Error(`PDF request failed: ${response.status}`)
  }
  return response.blob()
}

export async function exportPdf(url: string, filename: string): Promise<void> {
  const blob = await fetchPdfBlob(url)
  const blobUrl = URL.createObjectURL(blob)
  window.open(blobUrl, '_blank')
  const a = document.createElement('a')
  a.href = blobUrl
  a.download = filename
  document.body.appendChild(a)
  a.click()
  document.body.removeChild(a)
  setTimeout(() => URL.revokeObjectURL(blobUrl), 100)
}

export async function viewPdf(url: string): Promise<void> {
  const blob = await fetchPdfBlob(url)
  const blobUrl = URL.createObjectURL(blob)
  window.open(blobUrl, '_blank')
  setTimeout(() => URL.revokeObjectURL(blobUrl), 100)
}

export async function downloadPdf(url: string, filename: string): Promise<void> {
  const blob = await fetchPdfBlob(url)
  const blobUrl = URL.createObjectURL(blob)
  const a = document.createElement('a')
  a.href = blobUrl
  a.download = filename
  document.body.appendChild(a)
  a.click()
  document.body.removeChild(a)
  setTimeout(() => URL.revokeObjectURL(blobUrl), 100)
}
