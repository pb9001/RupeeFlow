// Real Chrome/CDP, zero added dependencies. All API traffic is intercepted:
// no accounts, financial records, or database connections are created.
import { spawn } from 'node:child_process'
import { mkdir, readFile, writeFile } from 'node:fs/promises'
import path from 'node:path'
import assert from 'node:assert/strict'
import { fileURLToPath } from 'node:url'

const root = path.resolve(path.dirname(fileURLToPath(import.meta.url)), '..')
const artifacts = path.join(root, 'artifacts/phase124')
const profile = path.join(root, 'node_modules/.cache/phase124-chrome-' + Date.now())
const chromePath = process.env.CHROME_PATH || 'C:/Program Files/Google/Chrome/Application/chrome.exe'
const base = process.env.PHASE124_URL || 'http://127.0.0.1:5173'
const visualOnly = process.env.PHASE124_VISUAL_ONLY === '1'
await mkdir(artifacts, { recursive: true })
await mkdir(profile, { recursive: true })
const chrome = spawn(chromePath, ['--headless=new', '--disable-gpu', '--no-first-run', '--no-default-browser-check', '--disable-background-networking', '--remote-debugging-port=0', `--user-data-dir=${profile}`, 'about:blank'], { windowsHide: true, stdio: 'ignore' })
chrome.on('error', error => { throw error })
const sleep = ms => new Promise(resolve => setTimeout(resolve, ms))
let socket
const checks = []
const contrastMeasurements = []
const requests = []
const browserErrors = []
let scenario = {}
let userRole = 'USER'
const pending = new Map()
let nextId = 0
function send(method, params = {}) {
  const id = ++nextId
  return new Promise((resolve, reject) => {
    const timer = setTimeout(() => { pending.delete(id); reject(new Error('CDP timeout: ' + method)) }, 25000)
    pending.set(id, { resolve: value => { clearTimeout(timer); resolve(value) }, reject: error => { clearTimeout(timer); reject(error) } })
    socket.send(JSON.stringify({ id, method, params }))
  })
}
async function evaluate(expression) {
  const result = await send('Runtime.evaluate', { expression, awaitPromise: true, returnByValue: true })
  if (result.exceptionDetails) throw new Error(result.exceptionDetails.text + ': ' + result.exceptionDetails.exception?.description)
  return result.result.value
}
async function wait(expression, timeout = 8000) {
  const until = Date.now() + timeout
  do { if (await evaluate(expression)) return; await sleep(80) } while (Date.now() < until)
  throw new Error('Browser condition not met: ' + expression)
}
async function click(selector) {
  await wait(`!!document.querySelector(${JSON.stringify(selector)})`)
  await evaluate(`document.querySelector(${JSON.stringify(selector)}).click()`)
}
async function fill(selector, value) {
  await evaluate(`(() => { const input = document.querySelector(${JSON.stringify(selector)}); Object.getOwnPropertyDescriptor(HTMLInputElement.prototype, 'value').set.call(input, ${JSON.stringify(value)}); input.dispatchEvent(new Event('input', { bubbles: true })); input.dispatchEvent(new Event('change', { bubbles: true })); })()`)
}
async function viewport(width, height) {
  await send('Emulation.setDeviceMetricsOverride', { width, height, deviceScaleFactor: 1, mobile: width < 600 })
}
async function open(options = {}, route = '/login') {
  scenario = options
  userRole = options.role || 'USER'
  await send('Page.navigate', { url: base + route })
  await wait('document.readyState === "complete"')
}
async function guest(options = {}) {
  await open(options)
  await wait('!!document.querySelector(".premium-login")')
}
async function screenshot(name) {
  await evaluate('document.fonts.ready')
  await sleep(450)
  const { cssContentSize } = await send('Page.getLayoutMetrics')
  const { data } = await send('Page.captureScreenshot', { format: 'png', captureBeyondViewport: true, clip: { x: 0, y: 0, width: cssContentSize.width, height: cssContentSize.height, scale: 1 } })
  await writeFile(path.join(artifacts, name + '.png'), Buffer.from(data, 'base64'))
}
async function test(name, run) {
  if (visualOnly && !/desktop palette|no horizontal overflow|Keyboard focus/.test(name)) return
  await run(); checks.push({ name, result: 'PASS' }); console.log('PASS:', name)
}
async function fulfill(event, status, data, type = 'application/json') {
  return send('Fetch.fulfillRequest', { requestId: event.requestId, responseCode: status, responseHeaders: [
    { name: 'Content-Type', value: type }, { name: 'Access-Control-Allow-Origin', value: base },
    { name: 'Access-Control-Allow-Credentials', value: 'true' },
    { name: 'Access-Control-Allow-Headers', value: 'content-type,authorization,x-rupeeflow-session' },
    { name: 'Access-Control-Allow-Methods', value: 'GET,POST,PUT,PATCH,DELETE,OPTIONS' },
  ], body: Buffer.from(typeof data === 'string' ? data : JSON.stringify(data)).toString('base64') })
}
async function intercept(event) {
  const url = new URL(event.request.url)
  if (!url.pathname.startsWith('/api/')) return send('Fetch.continueRequest', { requestId: event.requestId })
  const current = scenario
  if (event.request.method === 'OPTIONS') return fulfill(event, 204, '')
  // Deliberately never retain submitted passwords in test output.
  const body = event.request.postData ? JSON.parse(event.request.postData) : {}
  requests.push({ path: url.pathname, method: event.request.method, role: body.role, sessionHeader: event.request.headers['X-RupeeFlow-Session'], authorization: Boolean(event.request.headers.Authorization) })
  const tokens = { accessToken: 'synthetic-browser-test-token', tokenType: 'Bearer', sessionId: 124 }
  if (url.pathname === '/api/auth/browser/refresh') {
    if (current.refreshDelay) await sleep(current.refreshDelay)
    if (current.refreshHtml) return fulfill(event, 200, '<html>INTERNAL_SERVER_DETAIL</html>', 'text/html')
    return fulfill(event, current.restored ? 200 : current.refreshStatus || 401, current.restored ? tokens : { message: 'INTERNAL_SERVER_DETAIL' })
  }
  if (url.pathname === '/api/auth/browser/login' || url.pathname === '/api/auth/browser/register') {
    if (current.loginDelay) await sleep(current.loginDelay)
    if (current.loginHtml) return fulfill(event, 200, '<html>INTERNAL_SERVER_DETAIL</html>', 'text/html')
    if (current.loginStatus) return fulfill(event, current.loginStatus, { message: 'INTERNAL_SERVER_DETAIL' })
    userRole = current.mismatch ? 'ADMIN' : body.role || 'USER'
    return fulfill(event, 200, tokens)
  }
  if (url.pathname === '/api/auth/browser/logout') return fulfill(event, 204, '')
  if (url.pathname === '/api/users/me') {
    if (current.accountDelay) await sleep(current.accountDelay)
    if (current.accountStatus) return fulfill(event, current.accountStatus, { message: 'INTERNAL_SERVER_DETAIL' })
    return fulfill(event, 200, { id: 124, role: userRole, fullName: 'Browser Test', email: 'synthetic@example.test', status: 'ACTIVE' })
  }
  if (url.pathname === '/api/profile') return fulfill(event, 200, { id: 124, occupation: 'PROFESSIONAL', currency: 'INR', onboardingCompleted: !current.onboarding })
  if (url.pathname === '/api/auth/forgot-password' || url.pathname === '/api/auth/reset-password') return fulfill(event, 200, {})
  if (url.pathname === '/api/phase124-protected-probe') {
    current.probeCount = (current.probeCount || 0) + 1
    return fulfill(event, current.probeCount === 1 ? 401 : 200, { synthetic: true })
  }
  return fulfill(event, 404, { message: 'No synthetic data for this preview.' })
}
function contrast(a, b) {
  const rgb = value => value.startsWith('#') ? value.slice(1).match(/../g).map(x => parseInt(x, 16)) : value.match(/[\d.]+/g).slice(0, 3).map(Number)
  const luminance = value => rgb(value).map(x => x / 255).map(x => x <= .04045 ? x / 12.92 : ((x + .055) / 1.055) ** 2.4).reduce((sum, x, i) => sum + x * [.2126, .7152, .0722][i], 0)
  const first = luminance(a), second = luminance(b)
  return (Math.max(first, second) + .05) / (Math.min(first, second) + .05)
}
try {
  let port
  for (let i = 0; i < 80; i++) { try { port = Number((await readFile(path.join(profile, 'DevToolsActivePort'), 'utf8')).split('\n')[0]); break } catch { await sleep(150) } }
  assert(port, 'Chrome did not expose its isolated debugging port')
  const pages = await (await fetch(`http://127.0.0.1:${port}/json/list`)).json()
  socket = new WebSocket(pages.find(page => page.type === 'page').webSocketDebuggerUrl)
  await new Promise(resolve => socket.addEventListener('open', resolve, { once: true }))
  socket.addEventListener('message', ({ data }) => {
    const event = JSON.parse(data)
    if (event.id) {
      const task = pending.get(event.id)
      pending.delete(event.id)
      if (task) event.error ? task.reject(new Error(event.error.message)) : task.resolve(event.result)
    } else if (event.method === 'Fetch.requestPaused') {
      intercept(event.params).catch(error => { if (!/Invalid InterceptionId|Invalid interceptionId|Session closed|Target closed/.test(error.message)) browserErrors.push(error.message) })
    } else if (event.method === 'Runtime.exceptionThrown') browserErrors.push(event.params.exceptionDetails.text)
  })
  await send('Page.enable')
  await send('Runtime.enable')
  await send('Fetch.enable', { patterns: [{ urlPattern: '*', requestStage: 'Request' }] })
  await viewport(1440, 960)
  await guest()
  await evaluate("localStorage.setItem('rupeeflow.theme', 'light')")
  await guest()
  for (const workspace of ['personal', 'admin']) {
    for (const theme of ['light', 'dark']) {
      await test(`${workspace} ${theme}: desktop palette, heading and text contrast, screenshot`, async () => {
        const actual = await evaluate('document.documentElement.dataset.theme')
        if (actual !== theme) await click('.login-toolbar button')
        if (workspace === 'admin' && !await evaluate('!!document.querySelector(".workspace-admin")')) await click('.login-switch')
        const styles = await evaluate(`(() => { const root = document.querySelector('.premium-login'), style = getComputedStyle(root); return { heading: getComputedStyle(document.querySelector('h1')).color, story: getComputedStyle(document.querySelector('#login-story-title')).color, accent: getComputedStyle(document.querySelector('#login-story-title em')).color, bg: style.getPropertyValue('--login-bg').trim(), panel: style.getPropertyValue('--login-panel').trim(), muted: style.getPropertyValue('--login-muted').trim(), button: getComputedStyle(document.querySelector('.login-submit')).backgroundColor, buttonText: getComputedStyle(document.querySelector('.login-submit')).color, headings: [...document.querySelectorAll('h1,h2')].map(h => ({ text: h.textContent, width: h.getBoundingClientRect().width, height: h.getBoundingClientRect().height, opacity: getComputedStyle(h).opacity })) } })()`)
        assert(contrast(styles.heading, styles.bg) >= 4.5)
        assert(contrast(styles.story, styles.panel) >= 4.5)
        assert(contrast(styles.accent, styles.panel) >= 4.5)
        assert(contrast(styles.muted, styles.bg) >= 4.5)
        assert(contrast(styles.muted, styles.panel) >= 4.5)
        assert(contrast(styles.buttonText, styles.button) >= 4.5)
        assert.equal(await evaluate('getComputedStyle(document.querySelector(".login-form input"), "::placeholder").opacity'), '1')
        contrastMeasurements.push({ workspace, theme, heading: contrast(styles.heading, styles.bg), storyHeading: contrast(styles.story, styles.panel), highlightedHeading: contrast(styles.accent, styles.panel), mutedOnBackground: contrast(styles.muted, styles.bg), mutedOnPanel: contrast(styles.muted, styles.panel), button: contrast(styles.buttonText, styles.button) })
        assert(styles.headings.every(h => h.width > 0 && h.height > 0 && Number(h.opacity) === 1))
        assert(await evaluate('document.documentElement.scrollWidth <= innerWidth'))
        assert.equal(await evaluate('location.pathname'), '/login')
        await screenshot(`${workspace}-${theme}-desktop`)
        await viewport(390, 844)
        assert(await evaluate('document.documentElement.scrollWidth <= innerWidth'))
        assert(await evaluate('getComputedStyle(document.querySelector(".login-illustration")).display === "none"'))
        await screenshot(`${workspace}-${theme}-mobile`)
        await viewport(1440, 960)
      })
    }
  }
  await test('Tablet, laptop and 320px mobile: no horizontal overflow', async () => {
    for (const width of [320, 768, 1024, 1280]) { await viewport(width, 800); assert(await evaluate('document.documentElement.scrollWidth <= innerWidth'), `overflow at ${width}`) }
    await viewport(1440, 960)
  })
  await test('Mode switch clears credentials, errors and visibility; preserves theme and URL', async () => {
    await guest()
    await click('.login-submit')
    await wait('document.querySelectorAll(".field-error").length === 2')
    await fill('input[name="email"]', 'same@example.test')
    await fill('input[name="password"]', 'synthetic-only')
    await click('.password-control button')
    assert.equal(await evaluate('document.querySelector("input[name=password]").type'), 'text')
    const theme = await evaluate('document.documentElement.dataset.theme')
    await click('.login-switch')
    assert.equal(await evaluate('document.querySelector("input[name=email]").value'), '')
    assert.equal(await evaluate('document.querySelector("input[name=password]").value'), '')
    assert.equal(await evaluate('document.querySelector("input[name=password]").type'), 'password')
    assert.equal(await evaluate('document.querySelectorAll(".field-error").length'), 0)
    assert.equal(await evaluate('document.documentElement.dataset.theme'), theme)
    assert.equal(await evaluate('location.pathname'), '/login')
    assert.equal(await evaluate(`document.querySelectorAll('a[href="/register"],a[href="/forgot-password"]').length`), 0)
    assert.equal(await evaluate('document.activeElement.id'), 'login-title')
    await click('.login-switch')
  })
  await test('Validation rejects invalid email without sending login', async () => {
    const count = requests.filter(r => r.path.endsWith('/login')).length
    await fill('input[name="email"]', 'invalid-email')
    await fill('input[name="password"]', 'synthetic-only')
    await click('.login-submit')
    await wait('!!document.querySelector(".field-error")')
    assert.equal(requests.filter(r => r.path.endsWith('/login')).length, count)
  })
  for (const role of ['USER', 'ADMIN']) {
    await test(`${role}: explicit role submission and correct dashboard; memory-only tokens`, async () => {
      await guest()
      if (role === 'ADMIN') await click('.login-switch')
      await fill('input[name="email"]', 'same@example.test')
      await fill('input[name="password"]', role === 'ADMIN' ? 'admin-synthetic' : 'personal-synthetic')
      await click('.login-submit')
      await wait(`location.pathname === ${JSON.stringify(role === 'ADMIN' ? '/admin/dashboard' : '/dashboard')}`)
      const request = requests.filter(r => r.path.endsWith('/login')).at(-1)
      assert.equal(request.role, role)
      assert.equal(request.sessionHeader, '1')
      assert(await evaluate('Object.keys(localStorage).every(key => key === "rupeeflow.theme")'))
      assert(!await evaluate('JSON.stringify(localStorage).includes("synthetic")'))
    })
  }
  await test('USER onboarding retained', async () => {
    await guest({ onboarding: true })
    await fill('input[name=email]', 'same@example.test'); await fill('input[name=password]', 'synthetic-only'); await click('.login-submit')
    await wait('location.pathname === "/onboarding"')
  })
  await test('Restored sessions redirect correctly and USER cannot enter admin routes', async () => {
    await open({ restored: true, role: 'ADMIN' }); await wait('location.pathname === "/admin/dashboard"')
    await open({ restored: true, role: 'USER' }, '/admin/dashboard'); await wait('location.pathname === "/403"')
  })
  await test('Wrong-workspace response is rejected and revoked before authentication', async () => {
    await guest({ mismatch: true })
    const count = requests.filter(r => r.path.endsWith('/logout')).length
    await fill('input[name=email]', 'same@example.test'); await fill('input[name=password]', 'synthetic-only'); await click('.login-submit')
    await wait('!!document.querySelector(".login-error")')
    assert.equal(await evaluate('location.pathname'), '/login')
    assert.equal(requests.filter(r => r.path.endsWith('/logout')).length, count + 1)
  })
  await test('Pending login blocks mode switching and duplicate submissions', async () => {
    await guest({ loginDelay: 1000, loginStatus: 401 })
    const count = requests.filter(r => r.path.endsWith('/login')).length
    await fill('input[name=email]', 'same@example.test'); await fill('input[name=password]', 'synthetic-only'); await click('.login-submit')
    assert(await evaluate('document.querySelector(".login-switch").disabled'))
    await click('.login-switch'); await click('.login-submit')
    assert(await evaluate('!!document.querySelector(".workspace-personal")'))
    await wait('!!document.querySelector(".login-error")')
    assert.equal(requests.filter(r => r.path.endsWith('/login')).length, count + 1)
    assert.match(await evaluate('document.querySelector(".login-error").textContent'), /incorrect for this workspace/)
    await click('.login-switch')
    assert.equal(await evaluate('document.querySelectorAll(".login-error").length'), 0)
  })
  for (const options of [{ loginStatus: 503 }, { loginHtml: true }, { loginDelay: 16000 }]) {
    await test(`Login connection handling ${JSON.stringify(options)}: safe, bounded, no replay`, async () => {
      await guest(options)
      const count = requests.filter(r => r.path.endsWith('/login')).length
      await fill('input[name=email]', 'same@example.test'); await fill('input[name=password]', 'synthetic-only'); await click('.login-submit')
      await wait('!!document.querySelector(".login-error")', 19000)
      assert.match(await evaluate('document.querySelector(".login-error").textContent'), /Connection interrupted/)
      assert(!await evaluate('document.body.textContent.includes("INTERNAL_SERVER_DETAIL")'))
      await sleep(500)
      assert.equal(requests.filter(r => r.path.endsWith('/login')).length, count + 1)
      if (options.loginDelay) {
        await click('.login-switch')
        await sleep(1200)
        assert.equal(await evaluate('location.pathname'), '/login')
        assert(await evaluate('!!document.querySelector(".workspace-admin")'))
      }
    })
  }
  await test('Leaving during a delayed login cannot publish a stale account', async () => {
    await guest({ loginDelay: 900 })
    await fill('input[name=email]', 'same@example.test'); await fill('input[name=password]', 'synthetic-only'); await click('.login-submit')
    await click('.login-brand')
    await wait('location.pathname === "/"')
    await sleep(1300)
    await evaluate('history.pushState({}, "", "/login"); dispatchEvent(new PopStateEvent("popstate"))')
    await wait('!!document.querySelector(".premium-login")')
    assert.equal(await evaluate('location.pathname'), '/login')
  })
  await test('Leaving during account loading revokes the cancelled session', async () => {
    await guest({ accountDelay: 900 })
    const count = requests.filter(r => r.path.endsWith('/logout')).length
    await fill('input[name=email]', 'same@example.test'); await fill('input[name=password]', 'synthetic-only'); await click('.login-submit')
    await sleep(200)
    await click('.login-brand')
    await sleep(1300)
    assert.equal(requests.filter(r => r.path.endsWith('/logout')).length, count + 1)
    await evaluate('history.pushState({}, "", "/login"); dispatchEvent(new PopStateEvent("popstate"))')
    await wait('!!document.querySelector(".premium-login")')
  })
  await test('Account-load connection failure retries account read, never login', async () => {
    await guest({ accountStatus: 503 })
    const count = requests.filter(r => r.path.endsWith('/login')).length
    await fill('input[name=email]', 'same@example.test'); await fill('input[name=password]', 'synthetic-only'); await click('.login-submit')
    await wait('!!document.querySelector(".rf-connection-actions")')
    scenario.accountStatus = null
    await click('.rf-connection-actions .button--primary')
    await wait('location.pathname === "/dashboard"')
    assert.equal(requests.filter(r => r.path.endsWith('/login')).length, count + 1)
  })
  await test('Existing logout clears authenticated routes and in-memory session', async () => {
    await open({ restored: true, role: 'USER' })
    await wait('location.pathname === "/dashboard"')
    await wait('[...document.querySelectorAll("button")].some(b => b.textContent.includes("Sign out"))')
    const count = requests.filter(r => r.path.endsWith('/logout')).length
    await evaluate('[...document.querySelectorAll("button")].find(b => b.textContent.includes("Sign out")).click()')
    await wait('!!document.querySelector(".premium-login")')
    assert.equal(requests.filter(r => r.path.endsWith('/logout')).length, count + 1)
    assert.equal(await evaluate('(async () => (await import("/src/services/api.js")).currentSessionId())()'), undefined)
  })
  await test('401 GET refresh rotation remains single-flight and replays only the safe read', async () => {
    await open({ restored: true, role: 'USER' })
    await wait('location.pathname === "/dashboard"')
    const count = requests.filter(r => r.path.endsWith('/refresh')).length
    const result = await evaluate('(async () => { const { api } = await import("/src/services/api.js"); return (await api.get("/phase124-protected-probe")).data })()')
    assert.equal(result.synthetic, true)
    assert.equal(requests.filter(r => r.path.endsWith('/refresh')).length, count + 1)
    assert.equal(scenario.probeCount, 2)
    assert(requests.filter(r => r.path.endsWith('/phase124-protected-probe')).every(r => r.authorization))
  })
  await test('401 mutation refresh never replays the mutation', async () => {
    await open({ restored: true, role: 'USER' })
    await wait('location.pathname === "/dashboard"')
    const status = await evaluate('(async () => { const { api } = await import("/src/services/api.js"); try { await api.post("/phase124-protected-probe", {}); } catch (error) { return error.status } })()')
    assert.equal(status, 401)
    assert.equal(scenario.probeCount, 1)
  })
  await test('Cross-tab login lock wait is bounded without dispatching or replaying credentials', async () => {
    await guest()
    await evaluate('window.phase124LockReady = false; navigator.locks.request("rupeeflow-session", async () => { window.phase124LockReady = true; await new Promise(resolve => { window.releasePhase124Lock = resolve }); }); true')
    await wait('window.phase124LockReady === true')
    const count = requests.filter(r => r.path.endsWith('/login')).length
    await fill('input[name=email]', 'same@example.test'); await fill('input[name=password]', 'synthetic-only'); await click('.login-submit')
    await wait('!!document.querySelector(".login-error")', 18000)
    await evaluate('window.releasePhase124Lock()')
    await sleep(200)
    assert.equal(requests.filter(r => r.path.endsWith('/login')).length, count)
  })
  await test('Cold-start session UI, safe 503 and manual retry', async () => {
    await open({ refreshDelay: 700, refreshStatus: 503 })
    await wait('!!document.querySelector(".rf-connection-brand")')
    await screenshot('connection-loading')
    await wait('!!document.querySelector(".rf-connection-actions")')
    assert(!await evaluate('document.body.textContent.includes("INTERNAL_SERVER_DETAIL")'))
    await screenshot('connection-unavailable')
    scenario = {}
    await click('.rf-connection-actions .button--primary')
    await wait('!!document.querySelector(".premium-login")')
  })
  await test('Unexpected HTML session response is handled', async () => {
    await open({ refreshHtml: true }); await wait('!!document.querySelector(".rf-connection-actions")')
    assert(!await evaluate('document.body.textContent.includes("INTERNAL_SERVER_DETAIL")'))
  })
  await test('Registration and password recovery routes retain their forms', async () => {
    await guest(); await click('a[href="/register"]'); await wait('!!document.querySelector("input[name=fullName]")')
    await fill('input[name=fullName]', 'Synthetic User'); await fill('input[name=email]', 'synthetic@example.test')
    await fill('input[name=password]', 'synthetic-only'); await fill('input[name=confirmPassword]', 'synthetic-only')
    await click('.auth-form button[type=submit]'); await wait('location.pathname === "/dashboard"')
    await guest(); await click('a[href="/forgot-password"]'); await wait('!!document.querySelector(".auth-form")')
    await fill('input[name=email]', 'synthetic@example.test'); await click('.auth-form button[type=submit]')
    await wait('document.body.textContent.includes("If the account exists")')
    assert.equal(requests.filter(r => r.path.endsWith('/forgot-password')).at(-1).role, 'USER')
    await click('a[href="/reset-password"]'); await wait('!!document.querySelector("input[name=token]")')
    await fill('input[name=token]', 'synthetic-token'); await fill('input[name=newPassword]', 'synthetic-only'); await fill('input[name=confirmPassword]', 'synthetic-only')
    await click('.auth-form button[type=submit]'); await wait('location.pathname === "/login"')
  })
  await test('Keyboard focus, associated labels and reduced motion', async () => {
    await guest()
    await send('Input.dispatchKeyEvent', { type: 'keyDown', key: 'Tab', code: 'Tab', windowsVirtualKeyCode: 9 })
    await send('Input.dispatchKeyEvent', { type: 'keyUp', key: 'Tab', code: 'Tab', windowsVirtualKeyCode: 9 })
    assert(await evaluate('document.activeElement.matches("a,button,input")'))
    assert(await evaluate('getComputedStyle(document.activeElement).outlineStyle !== "none"'))
    assert(await evaluate('[...document.querySelectorAll("input")].every(input => input.labels.length > 0)'))
    await send('Emulation.setEmulatedMedia', { features: [{ name: 'prefers-reduced-motion', value: 'reduce' }] })
    await click('.login-switch')
    assert.equal(await evaluate('getComputedStyle(document.querySelector(".login-story-content")).animationName'), 'none')
    await send('Emulation.setEmulatedMedia', { features: [] })
  })
  assert.deepEqual(browserErrors, [])
  console.log(`${checks.length} browser checks passed. Screenshots: ${artifacts}`)
} catch (error) {
  checks.push({ name: 'execution', result: 'FAIL', detail: error.message })
  console.error(error)
  if (socket?.readyState === WebSocket.OPEN) await screenshot('failure').catch(() => {})
  process.exitCode = 1
} finally {
  await writeFile(path.join(artifacts, visualOnly ? 'visual-results.json' : 'browser-results.json'), JSON.stringify({ checks, contrastMeasurements, browserErrors, note: 'Real headless Chrome; intercepted synthetic API responses only. No real backend authentication performed.' }, null, 2))
  if (socket?.readyState === WebSocket.OPEN) { await send('Browser.close').catch(() => {}); socket.close() }
  chrome.kill()
}
