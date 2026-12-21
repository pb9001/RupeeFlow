import { api, publicApi, browserRequest } from './api'
import { getProfile } from './profileApi'

export async function login({ email, password, role = 'USER' }, signal) {
  return browserRequest('login', { email, password, role }, signal)
}

export async function register({ fullName, email, password }, signal) {
  return browserRequest('register', { fullName, email, password }, signal)
}

export async function requestReset({ email, role = 'USER' }, signal) {
  await publicApi.post('/auth/forgot-password', { email, role }, { signal })
}

export async function resetPassword({ token, newPassword }, signal) {
  await publicApi.post('/auth/reset-password', { token, newPassword }, { signal })
}

export async function loadAccount(signal) {
  const { data: user } = await api.get('/users/me', { signal })
  if (!user?.id || !['USER', 'ADMIN'].includes(user.role)) throw new Error('Could not read your account details.')
  if (user.role !== 'USER') return { user, profile: null, onboardingCompleted: null }
  const profile = await getProfile(signal)
  return { user, profile, onboardingCompleted: profile?.onboardingCompleted ?? false }
}
