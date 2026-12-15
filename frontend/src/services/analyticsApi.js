import { listReader } from './financialReads'
import { api } from './api'

export const getInsights = listReader('/analytics/insights/personalized')

function rangeParams(from, to) {
  return from && to ? { from, to } : undefined
}

async function getList(path, signal, from, to) {
  const { data } = await api.get(path, { signal, params: rangeParams(from, to) })
  if (!Array.isArray(data)) throw new Error('RupeeFlow returned an unreadable list.')
  return data
}

export const getMonthly = (signal, from, to) => getList('/analytics/monthly', signal, from, to)
export const getAnalyticsOverview = async (signal, from, to) =>
  (await api.get('/analytics/overview', { signal, params: rangeParams(from, to) })).data
export const getAnalyticsCategories = (signal, from, to) => getList('/analytics/categories', signal, from, to)
export const getAnalyticsTrends = (signal, from, to) => getList('/analytics/trends', signal, from, to)
