import { useEffect, useState } from 'react'
import { RefreshCw } from 'lucide-react'
import { Button } from './common/Button'

export function BackendHealth() {
  const [attempt, setAttempt] = useState(0)
  const [message, setMessage] = useState('Connecting…')
  useEffect(() => {
    const controller = new AbortController()
    fetch('http://localhost:8080/api/health', { signal: controller.signal })
      .then(response => {
        if (!response.ok) throw new Error('Health check failed')
        return response.text()
      })
      .then(data => { if (!controller.signal.aborted) setMessage(data || 'Connected') })
      .catch(() => { if (!controller.signal.aborted) setMessage('Backend connection failed') })
    return () => controller.abort()
  }, [attempt])
  function retry() {
    setMessage('Connecting…')
    setAttempt(current => current + 1)
  }
  return <div className="health"><div><h3>Backend health</h3><p role="status">{message}</p></div>
    <Button variant="secondary" onClick={retry}><RefreshCw size={15} />Check again</Button></div>
}
