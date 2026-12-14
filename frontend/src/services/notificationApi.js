import { api } from './api'
import { listReader } from './financialReads'

export const getNotifications = listReader('/notifications')

const changes = new EventTarget()
let revision = 0
export const notificationRevision = () => revision
export function subscribeNotifications(listener) {
  changes.addEventListener('change', listener)
  return () => changes.removeEventListener('change', listener)
}

async function mark(path) {
  await api.patch(path)
  revision++
  changes.dispatchEvent(new Event('change'))
}

export const markRead = id => mark(`/notifications/${id}/read`)
export const markAllRead = () => mark('/notifications/read-all')
