import { useCallback, useEffect, useState } from 'react'
import { AuthContext } from '../hooks/useAuth'
import * as authApi from '../services/authApi'
import { closeSession, currentSessionId, observeSessionEnd, startSession } from '../services/api'

const guest = { status: 'guest', user: null, profile: null, onboardingCompleted: null }

export function AuthProvider({ children }) {
  const [state, setState] = useState(() => currentSessionId() ? { ...guest, status: 'restoring' } : guest)

  function load(id) {
    return authApi.loadAccount().then(account => {
      if (id === currentSessionId()) setState({ ...account, status: 'authenticated' })
    }).catch(error => {
      if (id === currentSessionId()) setState({ ...guest, status: 'unavailable', message: error.message })
    })
  }

  function restore() {
    setState({ ...guest, status: 'restoring' })
    return load(currentSessionId())
  }

  useEffect(() => {
    const stop = observeSessionEnd(notice => setState({ ...guest, notice }))
    const id = currentSessionId()
    if (id) void load(id)
    return stop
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
  return <AuthContext.Provider value={{ ...state, home, restore, updateProfile, logout: closeSession,
    login: (fields, signal) => authenticate(authApi.login, fields, signal),
    register: (fields, signal) => authenticate(authApi.register, fields, signal),
  }}>{children}</AuthContext.Provider>
}
