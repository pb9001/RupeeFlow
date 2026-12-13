import { useEffect, useState } from 'react'

// Each mounted consumer owns its request. Only the latest generation can publish data.
export function useResource(read, revision = 0) {
  const [attempt, setAttempt] = useState(0)
  const [result, setResult] = useState(null)
  useEffect(() => {
    if (!read) return
    const request = new AbortController()
    const publish = value => {
      if (!request.signal.aborted) setResult({ read, revision, attempt, ...value })
    }
    read(request.signal).then(data => publish({ data }), error => publish({ error }))
    return () => request.abort()
  }, [read, revision, attempt])

  const current = result?.read === read && result.revision === revision && result.attempt === attempt ? result : null
  return { data: current?.data, error: current?.error, loading: !current, retry: () => setAttempt(n => n + 1) }
}
