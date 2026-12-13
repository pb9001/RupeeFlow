import { Navigate, Outlet, useLocation, useNavigate } from 'react-router-dom'
import { useAuth } from '../hooks/useAuth'
import { Loader } from '../components/common/Loader'
import { Button } from '../components/common/Button'
import { ErrorState } from '../components/common/ErrorState'

export function SessionBoundary() {
  const auth = useAuth()
  const navigate = useNavigate()
  if (auth.status === 'restoring') return <main className="session-screen"><Loader label="Checking your session…" /></main>
  if (auth.status === 'unavailable') return <main className="session-screen">
    <ErrorState title="Could not load your account" onRetry={auth.restore}>{auth.message}</ErrorState>
    <Button variant="secondary" onClick={async () => { await auth.logout(); navigate('/login', { replace: true }) }}>Sign out</Button></main>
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
