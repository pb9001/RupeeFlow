import { useCallback, useEffect, useState } from 'react'
import { AuthContext } from '../hooks/useAuth'
import * as authApi from '../services/authApi'
import { closeSession, currentSessionId, observeSessionEnd, restoreBrowserSession, startSession } from '../services/api'

const guest = { status: 'guest', user: null, profile: null, onboardingCompleted: null }

export function AuthProvider({ children }) {
  const [state, setState] = useState({ ...guest, status: 'restoring' })

  function load(id) {
    return authApi.loadAccount().then(account => {
      if (id === currentSessionId()) setState({ ...account, status: 'authenticated' })
    }).catch(error => {
      if (id === currentSessionId()) setState({ ...guest, status: 'unavailable', message: error.message })
    })
  }

  function restore() {
    setState({ ...guest, status: 'restoring' })
    return restoreBrowserSession().then(id => {
      if (id) return load(id)
      setState(guest)
    }).catch(error => setState({ ...guest, status: 'unavailable', message: error.message }))
  }

  useEffect(() => {
    let mounted = true
    const stop = observeSessionEnd((notice, unavailable) => setState(unavailable
      ? { ...guest, status: 'unavailable', message: notice } : { ...guest, notice }))
    restoreBrowserSession().then(id => {
      if (!mounted) return
      if (id) void load(id)
      else setState(guest)
    }).catch(error => {
      if (mounted) setState({ ...guest, status: 'unavailable', message: error.message })
    })
    const resume = event => { if (event.persisted) window.location.reload() }
    window.addEventListener('pageshow', resume)
    return () => { mounted = false; stop(); window.removeEventListener('pageshow', resume) }
  }, [])

  async function authenticate(method, fields, signal) {
    const tokens = await method(fields, signal)
    if (signal?.aborted) return
    startSession(tokens)
    await restore()
  }

  const home = state.user?.role === 'ADMIN' ? '/admin/dashboard' :
    state.user?.role === 'USER' ? (state.onboardingCompleted ? '/dashboard' : '/onboarding') : '/403'
  const userId = state.user?.id
  const updateProfile = useCallback(profile => {
    setState(previous => previous.user?.id === userId && previous.user?.role === 'USER'
      ? { ...previous, profile, onboardingCompleted: profile?.onboardingCompleted ?? false } : previous)
  }, [userId])
  function updateAccount(user) {
    setState(previous => previous.user?.id === user.id && previous.user.role === user.role
      ? { ...previous, user } : previous)
  }
  return <AuthContext.Provider value={{ ...state, home, restore, updateProfile, updateAccount, logout: closeSession,
    login: (fields, signal) => authenticate(authApi.login, fields, signal),
    register: (fields, signal) => authenticate(authApi.register, fields, signal),
  }}>{children}</AuthContext.Provider>
}
