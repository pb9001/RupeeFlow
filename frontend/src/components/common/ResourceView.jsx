import { ErrorState } from './ErrorState'

export function ResourceView({ resource, label, children }) {
  if (resource.data) return <>{resource.error ? <div className="resource-refresh-error" role="status">Could not update {label}. <button type="button" onClick={resource.retry}>Retry</button></div> : resource.stale ? <span className="resource-refreshing" role="status">Updating…</span> : null}{children(resource.data)}</>
  if (resource.error) return <ErrorState title={`Could not load ${label}`} onRetry={resource.retry}>{resource.error.message}</ErrorState>
  if (resource.loading) return <span className="inline-loading" role="status" aria-label={`Loading ${label}`} />
  return children(resource.data)
}
