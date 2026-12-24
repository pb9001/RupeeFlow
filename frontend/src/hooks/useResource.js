import { useEffect, useState } from 'react'

// Each mounted consumer owns its request. Only the latest generation can publish data.
export function useResource(read, revision = 0) {
  const [attempt, setAttempt] = useState(0)
  const [result, setResult] = useState(null)
  useEffect(() => {
    if (!read) return
    const request = new AbortController()
    const publish = value => {
      if (!request.signal.aborted) setResult(previous => ({ read, revision, attempt,
        ...(value.error && previous?.read === read && previous.data ? { data: previous.data } : {}), ...value }))
    }
    read(request.signal).then(data => publish({ data }), error => publish({ error }))
    return () => request.abort()
  }, [read, revision, attempt])

  const current = result?.read === read ? result : null
  const fresh = current?.revision === revision && current?.attempt === attempt
  return { data: current?.data, error: fresh ? current?.error : undefined, loading: !current?.data && !fresh, refreshing: !!current?.data && !fresh, stale: !!current?.data && !fresh, retry: () => setAttempt(n => n + 1) }
}
