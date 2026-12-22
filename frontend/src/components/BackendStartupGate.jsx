import { useCallback, useEffect, useState } from 'react'
import { RefreshCw, WalletCards } from 'lucide-react'

// Five bounded attempts spaced to cover a normal Render Free cold start.
// Each request has its own timeout; total worst-case window is about 75 seconds.
const delays = [0, 5000, 10000, 15000, 20000]

export function BackendStartupGate({ children }) {
  const [attempt, setAttempt] = useState(0)
  const [state, setState] = useState('checking')
  const retry = useCallback(() => { setState('checking'); setAttempt(value => value + 1) }, [])

  useEffect(() => {
    let cancelled = false
    let timer
    const check = async index => {
      if (cancelled) return
      setState('checking')
      const controller = new AbortController()
      const timeout = setTimeout(() => controller.abort(), 5000)
      try {
        const base = import.meta.env.VITE_API_BASE_URL || (import.meta.env.DEV ? 'http://localhost:8080/api' : '/api')
        const response = await fetch(`${base.replace(/\/$/, '')}/health`, { signal: controller.signal, cache: 'no-store' })
        if (response.ok) { if (!cancelled) setState('ready'); return }
      } catch {
        // Network and startup failures share the same bounded retry experience.
      } finally { clearTimeout(timeout) }
      if (cancelled) return
      if (index + 1 < delays.length) timer = setTimeout(() => check(index + 1), delays[index + 1])
      else setState('failed')
    }
    timer = setTimeout(() => check(0), delays[0])
    return () => { cancelled = true; clearTimeout(timer) }
  }, [attempt])

  if (state === 'ready') return children
  return <main className="backend-startup" aria-live="polite" aria-busy={state === 'checking'}>
    <div className="backend-startup-card">
      <span className="backend-startup-mark" aria-hidden="true"><WalletCards size={27}/></span>
      {state === 'checking' ? <><div className="startup-orbit" aria-hidden="true"><span/><span/><span/></div>
        <h1>Starting RupeeFlow...</h1><p>Preparing your financial workspace</p>
        <div className="startup-progress" aria-hidden="true"><span/></div><small>Connecting securely. This can take a moment.</small></> : <>
        <h1>We couldn’t connect just yet</h1><p>Your financial workspace is safe. Check your connection and try again.</p>
        <button className="button startup-retry" onClick={retry}><RefreshCw size={16}/>Retry connection</button>
      </>}
    </div>
  </main>
}
