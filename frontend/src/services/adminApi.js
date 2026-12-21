import { api } from './api'

const read = path => signal => api.get('/admin/' + path, { signal }).then(response => response.data)
const write = { retryUnauthorized: false }

export const getAdminDashboard = read('dashboard')
export const getAdminUsers = read('users')
export const getAdminCategories = read('categories')
export const getAdminStatistics = read('statistics')
export const getAdminHealth = read('health')

export const setAdminUserStatus = (id, status) =>
  api.patch(`/admin/users/${id}/status`, null, { ...write, params: { status } })
export const getAdminUserDependencies = id => api.get(`/admin/users/${id}/dependencies`, write).then(response => response.data)
export const deleteAdminUser = id => api.delete(`/admin/users/${id}`, write).then(response => response.data)
export const createAdminCategory = fields => api.post('/admin/categories', fields, write)
export const updateAdminCategory = (id, fields) => api.put(`/admin/categories/${id}`, fields, write)
export const archiveAdminCategory = id => api.delete(`/admin/categories/${id}`, write)
export const updateAdminAccount = fields => api.put('/users/me', fields, write).then(response => response.data)
export const changeAdminPassword = fields => api.patch('/users/me/password', fields, write)
