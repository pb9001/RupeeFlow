import { api } from './api'

export async function downloadReport(type, from, to) {
  const { data, headers } = await api.get(`/reports/${type}`, {
    params: { from, to }, responseType: 'blob',
  })
  return { blob: data, contentType: headers['content-type'], disposition: headers['content-disposition'] }
}
