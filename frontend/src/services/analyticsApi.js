import { listReader } from './financialReads'
import { api } from './api'

export const getMonthly = listReader('/analytics/monthly')
export const getInsights = listReader('/analytics/insights')
export const getAnalyticsOverview = async () => (await api.get('/analytics/overview')).data
export const getAnalyticsCategories = listReader('/analytics/categories')
export const getAnalyticsTrends = listReader('/analytics/trends')
