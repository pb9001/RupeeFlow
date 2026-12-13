import axios from 'axios'

const options = {
  baseURL: import.meta.env.VITE_API_BASE_URL || (import.meta.env.DEV ? 'http://localhost:8080/api' : '/api'),
  timeout: 15000,
  allowAbsoluteUrls: false,
}

function apiError(error) {
  const response = error.response
  const body = response?.data
  const message = typeof body?.message === 'string' ? body.message :
    response ? 'The request could not be completed.' : 'Could not reach RupeeFlow. Check your connection and try again.'
  return Object.assign(new Error(message), { status: response?.status, fieldErrors: body?.fieldErrors || {} })
}

// Public auth calls never enter the bearer-token retry interceptor.
export const publicApi = axios.create(options)
publicApi.interceptors.response.use(undefined, error => Promise.reject(apiError(error)))
export const api = axios.create(options)

let session = null
let generation = 0
let expiryTimer
const listeners = new Set()

export function observeSessionEnd(listener) {
  listeners.add(listener)
  return () => listeners.delete(listener)
}

export function currentSessionId() {
  return session?.id
}

function endSession(current, notice) {
  if (session !== current) return
  clearTimeout(expiryTimer)
  session = null
  for (const notify of listeners) notify(notice)
}

function setTokens(current, data) {
  if (!data?.accessToken || !data.refreshToken || data.tokenType !== 'Bearer' ||
      !(Number.isFinite(data.expiresInMinutes) && data.expiresInMinutes > 0)) {
    throw new Error('RupeeFlow returned an incomplete session. Sign in again.')
  }
  current.accessToken = data.accessToken
  current.refreshToken = data.refreshToken
  current.rotation += 1
  clearTimeout(expiryTimer)
  expiryTimer = setTimeout(() => {
    if (session === current && !current.closing) refresh(current).catch(() => { /* Session end is published by refresh. */ })
  }, data.expiresInMinutes * 60000)
}

export function startSession(data) {
  const current = { id: ++generation, rotation: 0 }
  setTokens(current, data)
  session = current
}

function refresh(current) {
  if (current.pending) return current.pending
  current.pending = publicApi.post('/auth/refresh', { refreshToken: current.refreshToken })
    .then(({ data }) => {
      if (session !== current) throw new Error('Session changed. Sign in again.')
      setTokens(current, data)
    })
    .catch(error => {
      if (!current.closing) endSession(current, error.status === 401 ?
        'Your session has expired. Sign in again.' : 'Your session could not be renewed. Sign in again.')
      throw error
    })
    .finally(() => { current.pending = null })
  return current.pending
}

api.interceptors.request.use(config => {
  if (!session || session.closing || (config.sessionId && config.sessionId !== session.id)) {
    throw new Error('Sign in to continue.')
  }
  config.sessionId = session.id
  config.rotation = session.rotation
  config.headers.Authorization = `Bearer ${session.accessToken}`
  return config
})

api.interceptors.response.use(response => {
  if (response.config.sessionId !== currentSessionId()) throw new Error('Session changed.')
  return response
}, async error => {
  const config = error.config
  const current = session
  if (!current || current.closing || current.id !== config?.sessionId || error.response?.status !== 401) {
    throw error.isAxiosError ? apiError(error) : error
  }
  if (config.retried) {
    endSession(current, 'Your session has expired. Sign in again.')
    throw apiError(error)
  }
  config.retried = true
  if (config.rotation === current.rotation) await refresh(current)
  return api.request(config)
})

export function closeSession() {
  const current = session
  if (!current) return Promise.resolve()
  current.closing ??= revokeSession(current)
  return current.closing
}

async function revokeSession(current) {
  clearTimeout(expiryTimer)
  const revoke = () => publicApi.post('/auth/logout', { refreshToken: current.refreshToken }, {
    headers: { Authorization: `Bearer ${current.accessToken}` },
  })
  let notice = 'Signed out.'
  try {
    await current.pending
    try {
      await revoke()
    } catch (error) {
      if (error.status !== 401) throw error
      await refresh(current)
      await revoke()
    }
  } catch {
    notice = 'Signed out on this device. Server-side sign-out could not be confirmed.'
  } finally {
    endSession(current, notice)
  }
}
