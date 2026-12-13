import { useState } from 'react'
import { Link, useNavigate } from 'react-router-dom'
import { Button } from '../../components/common/Button'
import { useAuth } from '../../hooks/useAuth'

const copy = {
  admin: ['Admin dashboard', 'Administration portal access is available for authenticated administrator accounts.'],
  forbidden: ['Access denied', 'Your account does not have access to this page.'],
}

export function AccountPage({ page }) {
  const { user, logout, home } = useAuth()
  const navigate = useNavigate()
  const [busy, setBusy] = useState(false)
  const [title, description] = copy[page]
  async function signOut() {
    setBusy(true)
    await logout()
    navigate('/login', { replace: true })
  }
  return <><h1 id="auth-title">{title}</h1><p>{description}</p>
    {user && <p className="auth-status">Signed in as {user.fullName}</p>}
    <div className="auth-links">{page === 'forbidden' && home !== '/403' && <Link to={home}>Return to my account</Link>}
      {user ? <Button variant="secondary" disabled={busy} onClick={signOut}>{busy ? 'Signing out…' : 'Sign out'}</Button> :
        <Link to="/login">Sign in</Link>}</div>
  </>
}
