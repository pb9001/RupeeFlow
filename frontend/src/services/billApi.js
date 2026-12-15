import { listReader } from './financialReads'
import { api } from './api'

export const getUpcomingBills = listReader('/bills/upcoming')
export const getBills = listReader('/bills')
export const getBillPaymentHistory = (id, signal) =>
  api.get(`/bills/${id}/payments`, { signal }).then(({ data }) => data)

export function createBill(fields) { return api.post('/bills', fields).then(({data}) => data) }
export function updateBill(id, fields) { return api.put(`/bills/${id}`, fields).then(({data}) => data) }
export function deactivateBill(id) { return api.delete(`/bills/${id}`) }
export function payBill(id, fields) { return api.post(`/bills/${id}/payments`, fields).then(({data}) => data) }
