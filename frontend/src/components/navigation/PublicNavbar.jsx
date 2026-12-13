import { useRef, useState } from 'react'
import { Link, NavLink } from 'react-router-dom'
import { Menu, X } from 'lucide-react'
import { Logo } from '../common/Logo'
import { ThemeToggle } from '../common/ThemeToggle'
import { Button } from '../common/Button'
import { useAuth } from '../../hooks/useAuth'

export const PublicNavbar = () => {
  const [open, setOpen] = useState(false)
  const trigger = useRef(null)
  const close = () => setOpen(false)
  const { user, home } = useAuth()
  const accountLinks = user ? <Link className="button button--primary" to={home} onClick={close}>My account</Link> :
    <><Link to="/login" onClick={close}>Login</Link><Link className="button button--primary" to="/register" onClick={close}>Get Started</Link></>
  function handleKey(event) {
    if (event.key === 'Escape' && open) {
      close()
      trigger.current?.focus()
    }
  }
  return <header className="public-header" onKeyDown={handleKey}>
    <div className="public-width nav-row">
      <Link to="/" onClick={close} className="brand"><Logo /></Link>
      <nav id="public-menu" className={open ? 'site-menu expanded' : 'site-menu'} aria-label="Primary">
        {[['/', 'Home'], ['/features', 'Features'], ['/about', 'About']].map(([to, label]) =>
          <NavLink end key={to} to={to} onClick={close}>{label}</NavLink>)}
        <div className="mobile-auth">{accountLinks}</div>
      </nav>
      <div className="nav-tools"><ThemeToggle compact />
        <div className="desktop-auth">{accountLinks}</div>
        <Button ref={trigger} className="menu-trigger" variant="secondary" aria-controls="public-menu" aria-expanded={open} aria-label={open ? 'Close navigation' : 'Open navigation'} onClick={() => setOpen(!open)}>{open ? <X size={20} /> : <Menu size={20} />}</Button>
      </div>
    </div>
  </header>
}
