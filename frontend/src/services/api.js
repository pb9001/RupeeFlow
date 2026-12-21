import axios from 'axios'

const options = {
  baseURL: import.meta.env.VITE_API_BASE_URL || (import.meta.env.DEV ? 'http://localhost:8080/api' : '/api'),
  timeout: 15000,
  allowAbsoluteUrls: false,
}

function apiError(error) {
  const response = error.response
  const body = response?.data
  if (!response || response.status >= 500 || typeof body === 'string' && /^\s*</.test(body)) {
    return Object.assign(new Error(error.code === 'ECONNABORTED' || error.code === 'ETIMEDOUT'
      ? 'The connection took too long. The service may still be starting. Please try again when you’re ready.'
      : 'RupeeFlow is temporarily unreachable. The service may be starting, or your connection may be interrupted. Please try again.'), { status: response?.status, kind: 'connection' })
  }
  if (error.config?.url?.startsWith('/auth/')) {
    const message = response.status === 401 || response.status === 403 ? 'Your credentials could not be verified.'
      : response.status === 409 ? 'This email is already registered.'
        : response.status === 429 ? 'Too many attempts. Please wait before trying again.'
          : error.config.url === '/auth/reset-password' ? 'The reset token is invalid or expired, or the new password cannot be used.'
            : 'Check your details and try again.'
    return Object.assign(new Error(message), { status: response.status, fieldErrors: {} })
  }
  const message = typeof body?.message === 'string' ? body.message :
    response ? 'The request could not be completed.' : 'Could not reach RupeeFlow. Check your connection and try again.'
  return Object.assign(new Error(message), { status: response?.status, fieldErrors: body?.fieldErrors || {} })
}

// Public auth calls never enter the bearer-token retry interceptor.
export const publicApi = axios.create(options)
function rejectHtml(response) {
  if (typeof response.data === 'string' && (/^\s*</.test(response.data) || response.headers['content-type']?.includes('text/html'))) {
    throw Object.assign(new Error('RupeeFlow returned an unexpected response. Please try connecting again.'), { kind: 'connection' })
  }
  return response
}
publicApi.interceptors.response.use(rejectHtml, error => Promise.reject(apiError(error)))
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
export async function browserRequest(path, body, signal, accessToken) {
  // Bound the cross-tab lock wait as well as the HTTP request. Never replay a login.
  const controller = new AbortController()
  let timedOut = false
  const cancel = () => controller.abort()
  if (signal?.aborted) controller.abort()
  signal?.addEventListener('abort', cancel, { once: true })
  const timer = setTimeout(() => { timedOut = true; controller.abort() }, 15000)
  const send = () => publicApi.post('/auth/browser/' + path, body, {
    signal: controller.signal, withCredentials: true, headers: { 'X-RupeeFlow-Session': '1', ...(accessToken && { Authorization: 'Bearer ' + accessToken }) },
  }).then(response => response.data)
  try {
    return await (navigator.locks ? navigator.locks.request('rupeeflow-session', { signal: controller.signal }, send) : send())
  } catch (error) {
    if (timedOut) throw Object.assign(new Error('The connection took too long. The service may still be starting. Please try again when you’re ready.'), { kind: 'connection' })
    throw error
  } finally {
    clearTimeout(timer)
    signal?.removeEventListener('abort', cancel)
  }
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
  return rejectHtml(response)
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
