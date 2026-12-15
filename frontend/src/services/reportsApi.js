import { api } from './api'

export async function downloadReport(type, from, to) {
  const { data, headers } = await api.get(`/reports/${type}`, {
    params: { from, to }, responseType: 'blob',
  })
  const contentType = headers['content-type'] || ''
  if (!(data instanceof Blob)) throw new Error('The report download was not a file.')

  if (type === 'pdf') {
    const signature = await data.slice(0, 5).text()
    if (!contentType.toLowerCase().includes('application/pdf') || !signature.startsWith('%PDF-')) {
      throw new Error('The server did not return a valid PDF report. You can retry the download.')
    }
  } else {
    const header = (await data.slice(0, 256).text()).replace(/^\uFEFF/, '')
    if (!contentType.toLowerCase().includes('text/csv') || !header.startsWith('Date,Type,Category,Description,Amount')) {
      throw new Error('The server did not return a valid CSV report. You can retry the download.')
    }
  }
  return { blob: data, contentType, disposition: headers['content-disposition'] }
}
