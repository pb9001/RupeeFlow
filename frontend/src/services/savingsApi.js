import { listReader } from './financialReads'
import { api } from './api'

export const getSavingsGoals = listReader('/savings-goals')

export function createGoal(fields) { return api.post('/savings-goals', fields).then(({data}) => data) }
export function updateGoal(id, fields) { return api.put(`/savings-goals/${id}`, fields).then(({data}) => data) }
export function deleteGoal(id) { return api.delete(`/savings-goals/${id}`) }
export function getContributions(id) { return api.get(`/savings-goals/${id}/contributions`).then(({data}) => data) }
export function addContribution(id, fields) { return api.post(`/savings-goals/${id}/contributions`, fields).then(({data}) => data) }
export function deleteContribution(goalId, entryId) { return api.delete(`/savings-goals/${goalId}/contributions/${entryId}`) }
