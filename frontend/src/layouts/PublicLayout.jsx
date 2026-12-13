import { useLayoutEffect, useRef } from 'react'
import { Link, Outlet, useLocation } from 'react-router-dom'
import { PublicNavbar } from '../components/navigation/PublicNavbar'
import { Logo } from '../components/common/Logo'
import '../styles/public.css'

export function PublicLayout() {
  const location = useLocation()
  const navigated = useRef(false)
  useLayoutEffect(() => {
    const section = location.pathname.replace(/^\/|\/$/g, '')
    const target = document.getElementById(section) || document.getElementById('content')
    if (navigated.current || section) target.focus({ preventScroll: true })
    if (target.id === 'content') window.scrollTo(0, 0)
    else target.scrollIntoView({ block: 'start' })
    navigated.current = true
  }, [location.key, location.pathname])

  return <div className="public-site">
    <a className="skip" href="#content">Skip to content</a>
    <PublicNavbar key={location.key} />
    <main id="content" tabIndex={-1}><Outlet /></main>
    <footer className="public-footer"><div className="public-width footer-row">
      <div><Link className="brand" to="/"><Logo /></Link><p>Every rupee matters.</p></div>
      <nav aria-label="Footer">{[['/', 'Home'], ['/features', 'Features'], ['/about', 'About'], ['/privacy', 'Privacy']].map(([to, name]) => <Link to={to} key={to}>{name}</Link>)}</nav>
      <small>© {new Date().getFullYear()} RupeeFlow</small>
    </div></footer>
  </div>
}
