import { api } from './api'

export function listReader(path) {
  return async signal => {
    const { data } = await api.get(path, { signal })
    if (!Array.isArray(data)) throw new Error('RupeeFlow returned an unreadable list.')
    return data
  }
}

export function amountReader(path, fields) {
  return async signal => {
    const { data } = await api.get(path, { signal })
    if (!fields.every(key => Number.isFinite(data?.[key]))) throw new Error('Financial amounts are unavailable.')
    return data
  }
}
