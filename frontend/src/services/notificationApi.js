import { api } from './api'
import { listReader } from './financialReads'

export const getNotifications = listReader('/notifications')

export function markRead(id) {
  return api.patch(`/notifications/${id}/read`)
}

export function markAllRead() {
  return api.patch('/notifications/read-all')
}
