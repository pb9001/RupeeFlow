import { api, publicApi } from './api'
import { getProfile } from './profileApi'

export async function login({ email, password }, signal) {
  return (await publicApi.post('/auth/login', { email, password }, { signal })).data
}

export async function register({ fullName, email, password }, signal) {
  return (await publicApi.post('/auth/register', { fullName, email, password }, { signal })).data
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
