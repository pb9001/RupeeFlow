import { listReader } from './financialReads'
import { api } from './api'

export const getBudgets = listReader('/budgets')

export function createBudget(fields) { return api.post('/budgets', fields).then(({data}) => data) }
export function updateBudget(id, fields) { return api.put(`/budgets/${id}`, fields).then(({data}) => data) }
export function deleteBudget(id) { return api.delete(`/budgets/${id}`) }
