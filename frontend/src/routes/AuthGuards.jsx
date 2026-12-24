import { Navigate, Outlet, useLocation } from 'react-router-dom'
import { useAuth } from '../hooks/useAuth'

export function SessionBoundary() {
  const auth = useAuth()
  const { pathname } = useLocation()
  const publicPath = pathname === '/' || pathname.startsWith('/features') || pathname.startsWith('/about') || pathname.startsWith('/privacy') || pathname.startsWith('/login') || pathname.startsWith('/register') || pathname.startsWith('/forgot-password') || pathname.startsWith('/reset-password') || pathname.startsWith('/403')
  if ((auth.status === 'restoring' || auth.status === 'unavailable') && !publicPath) return <main className="route-status" role="status"><span className="inline-loading" />{auth.status === 'unavailable' ? <><span>{auth.message || 'Could not connect.'}</span><button className="button button-secondary" onClick={auth.restore}>Retry</button></> : <span>Loading your workspace…</span>}</main>
  return <Outlet />
}

export function GuestOnly() {
  const auth = useAuth()
  return auth.user ? <Navigate to={auth.home} replace /> : <Outlet />
}

export function RequireRole({ role }) {
  const auth = useAuth()
  const { pathname } = useLocation()
  if (!auth.user) return <Navigate to="/login" replace />
  if (auth.user.role !== role) return <Navigate to="/403" replace />
  if (role === 'USER') {
    const inOnboarding = pathname.replace(/\/$/, '') === '/onboarding'
    if (!auth.onboardingCompleted && !inOnboarding) return <Navigate to="/onboarding" replace />
    if (auth.onboardingCompleted && inOnboarding) return <Navigate to="/dashboard" replace />
  }
  return <Outlet />
}
