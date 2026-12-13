import { Loader } from './Loader'
import { ErrorState } from './ErrorState'

export function ResourceView({ resource, label, children }) {
  if (resource.error) return <ErrorState title={`Could not load ${label}`} onRetry={resource.retry}>{resource.error.message}</ErrorState>
  if (resource.loading) return <Loader label={`Loading ${label}…`} />
  return children(resource.data)
}
