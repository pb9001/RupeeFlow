import { Navigate, Outlet, useLocation, useNavigate } from 'react-router-dom'
import { useAuth } from '../hooks/useAuth'
import { ConnectionState } from '../components/common/ConnectionState'

export function SessionBoundary() {
  const auth = useAuth()
  const navigate = useNavigate()
  if (auth.status === 'restoring') return <ConnectionState key="restoring" />
  if (auth.status === 'unavailable') return <ConnectionState key="unavailable" message={auth.message} onRetry={auth.restore}
    onLogout={async () => { await auth.logout(); navigate('/login', { replace: true }) }} />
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
