import { useEffect, useState } from 'react'
import { ArrowRight, LoaderCircle, ShieldCheck, WifiOff } from 'lucide-react'
import { ThemeToggle } from './ThemeToggle'
import '../../styles/connection.css'

export function ConnectionState({ compact = false, message, onRetry, onLogout }) {
  const [slow, setSlow] = useState(false)
  useEffect(() => {
    if (message) return
    const timer = setTimeout(() => setSlow(true), 6000)
    return () => clearTimeout(timer)
  }, [message])
  const text = message || (slow ? 'The service may be waking up. Thanks for your patience — this connection attempt has a time limit.' : compact ? 'Connecting to your workspace securely…' : 'Connecting securely and checking your session…')
  if (compact) return <div className="rf-connection-inline" role="status"><LoaderCircle className="rf-connection-spinner" size={18} aria-hidden="true" /><span>{text}</span></div>
  return <main className="rf-connection-screen">
    <div className="rf-connection-theme"><ThemeToggle compact /></div>
    <section className="rf-connection-card" aria-labelledby="connection-title">
      <div className="rf-connection-brand"><span aria-hidden="true">₹</span>RupeeFlow</div>
      <div className="rf-connection-symbol" aria-hidden="true">{message ? <WifiOff size={30} /> : <LoaderCircle className="rf-connection-spinner" size={30} />}</div>
      <h1 id="connection-title">{message ? 'Let’s reconnect.' : 'Your workspace is on its way.'}</h1>
      <p role={message ? 'alert' : 'status'}>{text}</p>
      {!message && <p className="rf-connection-detail">We’ll let you know if the connection can’t be completed. No need to refresh the page.</p>}
      {message && <div className="rf-connection-actions"><button className="button button--primary" type="button" onClick={onRetry}>Try connection again<ArrowRight size={16} aria-hidden="true" /></button>{onLogout && <button className="button button--quiet" type="button" onClick={onLogout}>Sign out</button>}</div>}
      <span className="rf-connection-footer"><ShieldCheck size={15} aria-hidden="true" />Every rupee matters. Your privacy does too.</span>
    </section>
  </main>
}
