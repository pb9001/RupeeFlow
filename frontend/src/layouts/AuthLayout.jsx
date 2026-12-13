import { useLayoutEffect, useRef } from 'react'
import { Link, Outlet, useLocation } from 'react-router-dom'
import { ArrowLeft } from 'lucide-react'
import { Logo } from '../components/common/Logo'
import { ThemeToggle } from '../components/common/ThemeToggle'
import notes from '../assets/images/ribbon-notes.svg'
import '../styles/auth.css'

export function AuthLayout() {
  const { pathname } = useLocation()
  const panel = useRef(null)
  useLayoutEffect(() => {
    panel.current?.focus({ preventScroll: true })
    window.scrollTo(0, 0)
  }, [pathname])
  return <div className="auth-layout">
    <header className="auth-bar"><Link to="/" className="brand"><Logo /></Link><ThemeToggle compact /></header>
    <main className="auth-frame">
      <aside className="auth-art"><img src={notes} alt="" /><p>Every rupee<br /><em>matters.</em></p></aside>
      <section className="auth-panel" tabIndex={-1} ref={panel} aria-labelledby="auth-title">
        <Link to="/" className="back-link"><ArrowLeft size={15} />Home</Link>
        <Outlet />
      </section>
    </main>
  </div>
}
