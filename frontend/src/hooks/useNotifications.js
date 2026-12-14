import { useSyncExternalStore } from 'react'
import { useResource } from './useResource'
import { getNotifications, notificationRevision, subscribeNotifications } from '../services/notificationApi'

export function useNotifications() {
  const revision = useSyncExternalStore(subscribeNotifications, notificationRevision)
  return useResource(getNotifications, revision)
}
