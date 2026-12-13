import { useEffect, useId, useRef, useState } from 'react'
import { Link, Outlet, useLocation } from 'react-router-dom'
import { ChevronDown } from 'lucide-react'
import { useAuth } from '../hooks/useAuth'
import { ThemeToggle } from '../components/common/ThemeToggle'
import { NotificationBell } from '../components/navigation/NotificationBell'
import { Sidebar, MobileNavigation } from '../components/navigation/UserNavigation'
import { userLinks } from '../components/navigation/userLinks'
import { QuickTransaction } from '../components/forms/QuickTransaction'
import { occupations } from '../pages/user/onboarding/occupations'
import '../styles/workspace.css'

function Workspace({ user, profile, logout }) {
  const { pathname } = useLocation()
  const [compact, setCompact] = useState(false)
  const [more, setMore] = useState(false)
  const [transactionType, openTransaction] = useState(null)
  const [revision, setRevision] = useState(0)
  const popupId = useId()
  const popup = useRef(null)
  const main = useRef(null)
  const title = userLinks.find(([path]) => '/' + path === pathname.replace(/\/$/, ''))?.[1]
  const initials = user.fullName.trim().split(/\s+/).slice(0, 2).map(s => [...s][0]).join('').toUpperCase()
  const occupation = profile.occupation === 'OTHER' && profile.customOccupation || occupations[profile.occupation]?.label

  useEffect(() => {
    main.current?.focus({ preventScroll: true })
    window.scrollTo(0, 0)
  }, [pathname])

  const refresh = () => setRevision(n => n + 1)
  const dismiss = () => popup.current?.hidePopover()
  return <div className={`user-workspace${compact ? ' sidebar-compact' : ''}`}>
    <a href="#workspace-main" className="skip">Skip to content</a>
    <Sidebar compact={compact} toggle={() => setCompact(!compact)} name={user.fullName} initials={initials} occupation={occupation} onLogout={logout} />
    <div className="workspace-column"><header className="workspace-top"><strong>{title}</strong>
      <div className="workspace-tools"><ThemeToggle compact /><NotificationBell />
        <button className="account-trigger" aria-label="Account options" popoverTarget={popupId}><span className="avatar">{initials}</span><ChevronDown size={14} /></button>
        <nav ref={popup} id={popupId} popover="auto" className="user-popover account-pop" aria-label="Account options">
          <Link to="/profile" onClick={dismiss}>Profile</Link><Link to="/settings" onClick={dismiss}>Settings</Link>
          <button onClick={() => { dismiss(); void logout() }}>Sign out</button></nav>
      </div></header>
      <main id="workspace-main" tabIndex={-1} ref={main}><Outlet context={{ revision, openTransaction }} /></main>
    </div>
    <MobileNavigation more={more} setMore={setMore} add={() => openTransaction('EXPENSE')} />
    {transactionType && <QuickTransaction initialType={transactionType} close={() => openTransaction(null)} refresh={refresh} />}
  </div>
}

export function UserLayout() {
  const { user, profile, logout } = useAuth()
  return <Workspace key={user.id} user={user} profile={profile} logout={logout} />
}
