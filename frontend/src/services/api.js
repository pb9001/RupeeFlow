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
const listeners = new Set()

export function observeSessionEnd(listener) {
  listeners.add(listener)
  return () => listeners.delete(listener)
}

export function currentSessionId() {
  return session?.id
}

const channel = typeof BroadcastChannel === 'function' ? new BroadcastChannel('rupeeflow-auth') : null
let restoring
let epoch = 0

function endSession(current, notice) {
  if (session !== current) return
  epoch++
  session = null
  for (const notify of listeners) notify(notice)
}

channel?.addEventListener('message', ({ data }) => {
  if (data.type === 'logout' && (!session || session.key === data.key)) endSession(session, 'Signed out.')
  if (data.type === 'login' && session?.key !== data.key) window.location.reload()
})

// Credential-changing requests share one same-origin lock across tabs.
export function browserRequest(path, body, signal, accessToken) {
  const send = () => publicApi.post('/auth/browser/' + path, body, {
    signal, withCredentials: true, headers: { 'X-RupeeFlow-Session': '1', ...(accessToken && { Authorization: 'Bearer ' + accessToken }) },
  }).then(response => response.data)
  return navigator.locks ? navigator.locks.request('rupeeflow-session', send) : send()
}

function applyTokens(current, data) {
  if (!data?.accessToken || !data.sessionId || data.tokenType !== 'Bearer' || current.key !== data.sessionId)
    throw new Error('Session changed. Sign in again.')
  current.accessToken = data.accessToken
  current.rotation++
}

export function startSession(data, announce = true) {
  const current = { id: ++generation, rotation: 0, key: data.sessionId }
  applyTokens(current, data)
  epoch++
  session = current
  if (announce) channel?.postMessage({ type: 'login', key: current.key })
}

export function restoreBrowserSession() {
  if (session) return Promise.resolve(session.id)
  if (!restoring) {
    const started = epoch
    restoring = browserRequest('refresh').then(data => {
      if (epoch === started) startSession(data, false)
      return currentSessionId()
    }).catch(error => {
      if (error.status !== 401 && error.status !== 403) throw error
      return currentSessionId()
    }).finally(() => { restoring = null })
  }
  return restoring
}

function refresh(current) {
  if (!current.pending) {
    current.pending = browserRequest('refresh').then(data => {
      if (session !== current || current.closing) throw new Error('Session changed.')
      applyTokens(current, data)
    }).catch(error => {
      if (!current.closing && (error.status === 401 || error.status === 403)) {
        endSession(current, 'Your session has expired. Sign in again.')
      }
      throw error
    }).finally(() => { current.pending = null })
  }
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
  if (!['get', 'head', 'options'].includes(config.method) || config.retryUnauthorized === false) throw apiError(error)
  return api.request(config)
})

export function closeSession() {
  const current = session
  if (!current) return browserRequest('logout').then(() => endSession(null, 'Signed out.'))
  current.closing ??= revokeSession(current)
  return current.closing
}

async function revokeSession(current) {
  try {
    await browserRequest('logout?sessionId=' + encodeURIComponent(current.key), undefined, undefined, current.accessToken)
    channel?.postMessage({ type: 'logout', key: current.key })
    endSession(current, 'Signed out.')
  } catch {
    current.closing = null
    for (const notify of listeners) notify('Sign-out could not be confirmed. Retry sign-out.', true)
  }
}
