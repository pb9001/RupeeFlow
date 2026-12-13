export function Skeleton({ width = '100%', height = '0.75rem' }) {
  return <span className="skeleton" aria-hidden="true" style={{ width, height }} />
}
