import { useEffect, useId, useRef, useState } from 'react'
import { Link, NavLink, Outlet, useLocation } from 'react-router-dom'
import { ChevronDown, LayoutDashboard, Users, Tags, ChartColumn, HeartPulse, UserRound, LogOut, PanelLeftClose, PanelLeftOpen, Menu, X } from 'lucide-react'
import { Logo } from '../components/common/Logo'
import { ThemeToggle } from '../components/common/ThemeToggle'
import { useAuth } from '../hooks/useAuth'
import '../styles/admin.css'

const links = [
  ['dashboard', 'Dashboard', LayoutDashboard],
  ['users', 'Manage Users', Users],
  ['categories', 'Default Categories', Tags],
  ['statistics', 'Platform Statistics', ChartColumn],
  ['health', 'System Health', HeartPulse],
  ['profile', 'My Profile', UserRound],
]

const titles = {
  dashboard: 'Admin Dashboard',
  users: 'Manage Users',
  categories: 'Default Categories',
  statistics: 'Platform Statistics',
  health: 'System Health',
  profile: 'My Profile',
}

function AdminNavigation({ compact = false, onSelect }) {
  return <nav className="admin-nav" aria-label="Administration">
    {links.map(([path, label, Icon]) => <NavLink key={path} to={`/admin/${path}`} onClick={onSelect} title={compact ? label : undefined}>
      <Icon size={18} /><span>{label}</span>
    </NavLink>)}
  </nav>
}

export function AdminLayout() {
  const { user, logout } = useAuth()
  const { pathname } = useLocation()
  const [compact, setCompact] = useState(false)
  const [drawer, setDrawer] = useState(false)
  const popupId = useId()
  const main = useRef(null)
  const segment = pathname.split('/').filter(Boolean)[1] || 'dashboard'
  const initials = user.fullName.trim().split(/\s+/).slice(0, 2).map(part => [...part][0]).join('').toUpperCase()

  useEffect(() => {
    main.current?.focus({ preventScroll: true })
    window.scrollTo(0, 0)
  }, [pathname])

  const closeDrawer = () => setDrawer(false)
  return <div className={`admin-workspace${compact ? ' admin-compact' : ''}`}>
    <a className="skip" href="#admin-main">Skip to content</a>
    <aside className="admin-sidebar">
      <div className="admin-brand"><Link to="/admin/dashboard" aria-label="RupeeFlow administration"><Logo iconOnly={compact} /></Link>
        {!compact && <div><strong>Administration Portal</strong><small>Every rupee matters.</small></div>}
      </div>
      <button className="admin-toggle" onClick={() => setCompact(value => !value)} aria-expanded={!compact}>
        {compact ? <PanelLeftOpen size={17} /> : <PanelLeftClose size={17} />}
        {!compact && <span>Collapse sidebar</span>}
      </button>
      <AdminNavigation compact={compact} onSelect={closeDrawer} />
      <div className="admin-side-account"><span className="admin-avatar">{initials}</span>
        {!compact && <span><b>{user.fullName}</b><small>{user.role}</small></span>}
        <button onClick={() => void logout()} aria-label="Sign out"><LogOut size={17} /></button>
      </div>
    </aside>

    <div className="admin-column">
      <header className="admin-top">
        <div className="admin-mobile-title"><button className="admin-menu" onClick={() => setDrawer(true)} aria-label="Open administration menu"><Menu size={20} /></button><strong>{titles[segment]}</strong></div>
        <strong className="admin-desktop-title">{titles[segment]}</strong>
        <div className="admin-tools"><ThemeToggle compact /><button className="admin-account-trigger" popoverTarget={popupId}>
          <span className="admin-avatar">{initials}</span><ChevronDown size={14} />
        </button><nav id={popupId} popover="auto" className="admin-popover" aria-label="Administrator account">
          <Link to="/admin/profile" onClick={() => document.getElementById(popupId)?.hidePopover()}>My Profile</Link>
          <button onClick={() => void logout()}>Sign out</button>
        </nav></div>
      </header>
      <main id="admin-main" ref={main} tabIndex={-1}><Outlet /></main>
    </div>

    {drawer && <div className="admin-drawer-backdrop" onMouseDown={event => event.target === event.currentTarget && closeDrawer()}>
      <aside className="admin-drawer"><div className="admin-drawer-heading"><Logo /><button onClick={closeDrawer} aria-label="Close administration menu"><X size={20} /></button></div><AdminNavigation onSelect={closeDrawer} /></aside>
    </div>}
  </div>
}
