import { NavLink, Link } from 'react-router-dom'
import { LayoutDashboard, ArrowLeftRight, Plus, PiggyBank, Ellipsis, LogOut, PanelLeftClose, PanelLeftOpen } from 'lucide-react'
import { Logo } from '../common/Logo'
import { Modal } from '../common/Modal'
import { navGroups } from './userLinks'

function Groups({ compact = false, onSelect, mobile = false }) {
  return navGroups.map(([group, links]) => {
    const items = mobile ? links.filter(([path]) => !['dashboard', 'transactions', 'savings'].includes(path)) : links
    if (!items.length) return null
    return <div className="nav-group" key={group}><h2>{group}</h2>{items.map(([path, label, Icon]) =>
      <NavLink key={path} to={'/' + path} aria-label={label} title={compact ? label : undefined} onClick={onSelect}>
        <Icon size={18} aria-hidden="true" /><span className="nav-text">{label}</span>
        {compact && <span aria-hidden="true" className="nav-tooltip">{label}</span>}
      </NavLink>)}</div>
  })
}

export function Sidebar({ compact, toggle, name, occupation, initials, onLogout }) {
  const Toggle = compact ? PanelLeftOpen : PanelLeftClose
  return <aside className="user-sidebar">
    <div className="sidebar-brand"><Link to="/dashboard" aria-label="RupeeFlow dashboard"><Logo iconOnly={compact} /></Link>
      {!compact && <p>Every rupee matters.</p>}</div>
    <button className="side-toggle" onClick={toggle} aria-expanded={!compact} aria-label={compact ? 'Expand sidebar' : 'Collapse sidebar'} title={compact ? 'Expand sidebar' : 'Collapse sidebar'}>
      <Toggle size={17} />{!compact && 'Collapse sidebar'}</button>
    <nav aria-label="Workspace"><Groups compact={compact} /></nav>
    <div className="side-account"><Link to="/profile" aria-label={`Profile of ${name}`}><span className="avatar">{initials}</span>
      {!compact && <span><b>{name}</b><small>{occupation}</small></span>}</Link>
      <button onClick={onLogout} aria-label="Sign out" title="Sign out"><LogOut size={17} /></button></div>
  </aside>
}

export function MobileNavigation({ more, setMore, add }) {
  return <><nav className="mobile-dock" aria-label="Mobile workspace">
    <NavLink to="/dashboard"><LayoutDashboard />Dashboard</NavLink>
    <NavLink to="/transactions"><ArrowLeftRight />Transactions</NavLink>
    <button onClick={add}><Plus />Add</button>
    <NavLink to="/savings"><PiggyBank />Savings</NavLink>
    <button onClick={() => setMore(true)} aria-expanded={more}><Ellipsis />More</button>
  </nav>
  {more && <Modal open title="More features" onClose={() => setMore(false)}><nav className="more-menu" aria-label="More features">
    <Groups mobile onSelect={() => setMore(false)} /></nav></Modal>}</>
}
