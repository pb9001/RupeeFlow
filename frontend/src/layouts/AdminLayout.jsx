import { useEffect, useId, useRef, useState } from 'react'
import { Link, NavLink, Outlet, useLocation } from 'react-router-dom'
import { ChevronDown, ChevronRight, LayoutDashboard, Users, Tags, ChartColumn, HeartPulse, UserRound, LogOut, PanelLeftClose, PanelLeftOpen, Menu, X } from 'lucide-react'
import { Logo } from '../components/common/Logo'
import { ThemeToggle } from '../components/common/ThemeToggle'
import { useAuth } from '../hooks/useAuth'
import '../styles/admin.css'

const links = [
  ['dashboard', 'Dashboard', LayoutDashboard], ['users', 'Manage users', Users],
  ['categories', 'Default categories', Tags], ['statistics', 'Platform statistics', ChartColumn],
  ['health', 'System health', HeartPulse], ['profile', 'My profile', UserRound],
]

function Navigation({ compact, close }) {
  return <nav className="admin-nav" aria-label="Administration">{links.map(([path, label, Icon]) =>
    <NavLink key={path} to={'/admin/' + path} aria-label={label} title={compact ? label : undefined} onClick={close}>
      <Icon size={18} />{!compact && label}
    </NavLink>)}</nav>
}

export function AdminLayout() {
  const { user, logout } = useAuth()
  const { pathname } = useLocation()
  const [compact, setCompact] = useState(false)
  const [revision, setRevision] = useState(0)
  const drawer = useRef(null)
  const popup = useRef(null)
  const main = useRef(null)
  const popupId = useId()
  const title = links.find(([path]) => pathname.replace(/\/$/, '').endsWith('/' + path))?.[1]
  const initials = user.fullName.trim().split(/\s+/).slice(0, 2).map(word => word[0]).join('')

  useEffect(() => {
    drawer.current?.close()
    main.current?.focus({ preventScroll: true })
    window.scrollTo(0, 0)
  }, [pathname])

  useEffect(() => {
    const desktop = matchMedia('(min-width: 851px)')
    const resize = () => { if (desktop.matches) drawer.current?.close() }
    desktop.addEventListener('change', resize)
    return () => desktop.removeEventListener('change', resize)
  }, [])

  return <div className={'admin-workspace' + (compact ? ' admin-compact' : '')}>
    <a className="skip" href="#admin-main">Skip to content</a>
    <aside className="admin-sidebar">
      <Link to="/admin/dashboard" className="admin-brand" aria-label="RupeeFlow admin dashboard">
        <Logo iconOnly={compact} />{!compact && <small>Admin Workspace</small>}
      </Link>
      <Navigation compact={compact} />
      <button className="admin-toggle" onClick={() => setCompact(!compact)} aria-expanded={!compact}
        aria-label={compact ? 'Expand sidebar' : 'Collapse sidebar'}>
        {compact ? <PanelLeftOpen size={18} /> : <><PanelLeftClose size={18} />Collapse sidebar</>}
      </button>
    </aside>
    <div className="admin-column">
      <header className="admin-top">
        <button className="admin-menu" aria-label="Open navigation" onClick={() => drawer.current.showModal()}><Menu size={20} /></button>
        <nav className="admin-crumb" aria-label="Breadcrumb"><Link to="/admin/dashboard">Workspace</Link><ChevronRight size={14}/><strong aria-current="page">{title}</strong></nav>
        <div className="admin-tools"><ThemeToggle compact />
          <button aria-label="Administrator account options" className="admin-account-trigger" popoverTarget={popupId}>
            <span className="admin-avatar">{initials}</span><ChevronDown size={14} />
          </button>
          <nav className="admin-popover" aria-label="Account options" popover="auto" ref={popup} id={popupId}>
            <strong>{user.fullName}</strong>
            <Link to="/admin/profile" onClick={() => popup.current.hidePopover()}><UserRound size={16}/>My profile</Link>
            <button onClick={logout}><LogOut size={16}/>Sign out</button>
          </nav>
        </div>
      </header>
      <main ref={main} tabIndex={-1} id="admin-main"><Outlet context={{ revision, invalidate: () => setRevision(n => n + 1) }} /></main>
    </div>
    <dialog ref={drawer} className="admin-drawer" aria-label="Admin Workspace navigation"
      onClick={event => { if (event.target === drawer.current && event.clientX >= drawer.current.getBoundingClientRect().right) drawer.current.close() }}>
      <div className="admin-drawer-head"><div className="admin-brand"><Logo/><small>Admin Workspace</small></div>
        <button aria-label="Close navigation" onClick={() => drawer.current.close()}><X size={18}/></button></div>
      <Navigation close={() => drawer.current.close()} />
    </dialog>
  </div>
}
