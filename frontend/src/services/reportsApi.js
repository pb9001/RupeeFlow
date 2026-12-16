import { validateReportBlob } from './validateReportBlob'
import { api } from './api'

export async function downloadReport(type, from, to) {
  const { data, headers } = await api.get(`/reports/${type}`, {
    params: { from, to }, responseType: 'blob',
  })
  const contentType = headers['content-type'] || ''
  await validateReportBlob(type, data, contentType)
  return { blob: data, contentType, disposition: headers['content-disposition'] }
}
