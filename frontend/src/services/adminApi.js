import { api } from './api'

export const getAdminDashboard = () => api.get('/admin/dashboard').then(({data}) => data)
export const getAdminUsers = () => api.get('/admin/users').then(({data}) => data)
export const setAdminUserStatus = (id, status) =>
  api.patch(`/admin/users/${id}/status`, null, {params: {status}}).then(({data}) => data)
export const getAdminCategories = () => api.get('/admin/categories').then(({data}) => data)
export const createAdminCategory = fields => api.post('/admin/categories', fields).then(({data}) => data)
export const updateAdminCategory = (id, fields) => api.put(`/admin/categories/${id}`, fields).then(({data}) => data)
export const archiveAdminCategory = id => api.delete(`/admin/categories/${id}`)
export const getAdminStatistics = () => api.get('/admin/statistics').then(({data}) => data)
export const getAdminHealth = () => api.get('/admin/health').then(({data}) => data)
