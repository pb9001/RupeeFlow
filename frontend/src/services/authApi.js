import { api, publicApi, browserRequest } from './api'
import { getProfile } from './profileApi'

export async function login({ email, password }, signal) {
  return browserRequest('login', { email, password }, signal)
}

export async function register({ fullName, email, password }, signal) {
  return browserRequest('register', { fullName, email, password }, signal)
}

export async function requestReset({ email }, signal) {
  await publicApi.post('/auth/forgot-password', { email }, { signal })
}

export async function resetPassword({ token, newPassword }, signal) {
  await publicApi.post('/auth/reset-password', { token, newPassword }, { signal })
}

export async function loadAccount() {
  const { data: user } = await api.get('/users/me')
  if (!user?.id || !user.role) throw new Error('Could not read your account details.')
  if (user.role !== 'USER') return { user, profile: null, onboardingCompleted: null }
  const profile = await getProfile()
  return { user, profile, onboardingCompleted: profile?.onboardingCompleted ?? false }
}
