import { api } from './api'
export const getMoneyObligations = () => api.get('/money-obligations').then(({data})=>data)
export const getMoneyReminders = () => api.get('/money-obligations/reminders').then(({data})=>data)
export const createMoneyObligation = fields => api.post('/money-obligations',fields).then(({data})=>data)
export const updateMoneyObligation = (id,fields) => api.put(`/money-obligations/${id}`,fields).then(({data})=>data)
export const settleMoneyObligation = id => api.post(`/money-obligations/${id}/settle`).then(({data})=>data)
