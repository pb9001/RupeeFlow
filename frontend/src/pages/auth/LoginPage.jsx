import { useEffect, useRef, useState } from 'react'
import { Link, useSearchParams } from 'react-router-dom'
import { useForm } from 'react-hook-form'
import { ArrowLeft, ArrowRight, ArrowUpRight, BarChart3, Check, ChevronRight, Fingerprint, LockKeyhole, ShieldCheck, Users, Activity } from 'lucide-react'
import { useAuth } from '../../hooks/useAuth'
import { ThemeToggle } from '../../components/common/ThemeToggle'
import { Input } from '../../components/forms/Input'
import { PasswordInput } from '../../components/forms/PasswordInput'
import { ConnectionState } from '../../components/common/ConnectionState'
import '../../styles/login.css'

function Brand() {
  return <Link to="/" className="login-brand" aria-label="RupeeFlow home">
    <span className="login-brand-mark" aria-hidden="true">₹</span>
    <span>RupeeFlow<small>EVERY RUPEE MATTERS.</small></span>
  </Link>
}

function FinanceIllustration() {
  return <figure className="login-illustration finance-illustration" aria-label="Illustrative financial card, not actual account information">
    <div className="balance-card">
      <div className="balance-card-top"><span className="card-monogram">₹</span><span className="illustration-chip">SAMPLE WORKSPACE</span></div>
      <p>Available balance</p><strong className="sample-balance">₹24,500<span>.00</span></strong>
      <div className="sample-chart" aria-hidden="true">{[32, 52, 43, 67, 53, 78, 64, 91, 76, 100, 88, 116].map((height, i) =>
        <span key={i} style={{ '--bar-height': `${height}px` }} />)}</div>
      <div className="balance-card-bottom"><span>Your progress, at a glance</span><ArrowUpRight size={18} aria-hidden="true" /></div>
    </div>
    <div className="savings-note" aria-hidden="true"><span><Check size={18} /></span><div>A little today.<strong>A brighter tomorrow.</strong></div></div>
    <figcaption>Illustration only. Not your account balance.</figcaption>
  </figure>
}

function AdminIllustration() {
  return <figure className="login-illustration admin-illustration" aria-label="Illustrative administration console">
    <div className="shield-orbit" aria-hidden="true"><div className="shield-core"><ShieldCheck size={70} strokeWidth={1.25} /></div><span className="shield-spark"><LockKeyhole size={17} /></span></div>
    <div className="console-card"><div className="console-heading"><span className="console-dots" aria-hidden="true"><i /><i /><i /></span><span>Administration console</span><LockKeyhole size={14} aria-hidden="true" /></div>
      {[[Users, 'User management'], [Activity, 'System monitoring'], [BarChart3, 'Platform analytics']].map(([Icon, label]) =>
        <div className="console-row" key={label}><span><Icon size={17} aria-hidden="true" /></span>{label}<ChevronRight size={15} aria-hidden="true" /></div>)}
    </div><figcaption>Workspace preview · Illustration only</figcaption>
  </figure>
}

function LoginFields({ admin, onBusyChange }) {
  const auth = useAuth()
  const pending = useRef(null)
  const [connectionError, setConnectionError] = useState(null)
  const { register, handleSubmit, clearErrors, setError, formState: { errors, isSubmitting } } = useForm({ defaultValues: { email: '', password: '' } })
  useEffect(() => () => pending.current?.abort(), [])

  async function submit(fields) {
    if (pending.current) return
    const controller = new AbortController()
    pending.current = controller
    onBusyChange(true)
    clearErrors()
    setConnectionError(null)
    try {
      await auth.login({ email: fields.email.trim(), password: fields.password, role: admin ? 'ADMIN' : 'USER' }, controller.signal)
    } catch (error) {
      if (controller.signal.aborted) return
      if (error.kind === 'connection') setConnectionError(error.message)
      else setError('root', { message: error.status === 401 || error.status === 403
        ? 'The email or password is incorrect for this workspace.'
        : 'We couldn’t complete sign-in. Check your details and try again.' })
    } finally {
      if (pending.current === controller) {
        pending.current = null
        onBusyChange(false)
      }
    }
  }

  return <>
    {auth.notice && <p className="login-notice" role="status">{auth.notice}</p>}
    <form className="login-form" noValidate aria-label={admin ? 'Administrator sign in' : 'Personal sign in'} aria-busy={isSubmitting} onSubmit={event => handleSubmit(submit)(event)}>
      <Input label="Email address" type="email" autoComplete="username" autoCapitalize="none" spellCheck={false} placeholder="you@example.com" disabled={isSubmitting}
        error={errors.email?.message} {...register('email', { required: 'Enter your email address.', validate: value => /^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(value.trim()) || 'Enter a valid email address.' })} />
      <PasswordInput label={admin ? 'Administrator password' : 'Password'} autoComplete="current-password" placeholder="Enter your password" disabled={isSubmitting}
        error={errors.password?.message} {...register('password', { required: 'Enter your password.', validate: value => value.trim().length > 0 || 'Enter your password.' })} />
      <Link className="login-forgot" to={`/forgot-password?role=${admin ? 'ADMIN' : 'USER'}`} aria-disabled={isSubmitting} onClick={event => { if (isSubmitting) event.preventDefault() }}>Forgot password?</Link>
      {admin && <p className="restricted-notice"><LockKeyhole size={16} aria-hidden="true" /><span>Restricted access. Authorized administrators only.</span></p>}
      {errors.root && <p className="login-error" role="alert">{errors.root.message}</p>}
      {connectionError && <div className="login-error" role="alert"><strong>Connection interrupted</strong><p>{connectionError}</p><p>Sign-in wasn’t confirmed. You can submit again when you’re ready; we won’t retry automatically.</p></div>}
      <button className="login-submit" type="submit" disabled={isSubmitting}>{isSubmitting ? 'Connecting securely…' : admin ? 'Secure admin sign in' : 'Sign in'}<ArrowRight size={18} aria-hidden="true" /></button>
      {isSubmitting && <ConnectionState compact />}
    </form>
    {!admin && <p className="login-register">New to RupeeFlow? <Link to="/register" aria-disabled={isSubmitting} onClick={event => { if (isSubmitting) event.preventDefault() }}>Create account <ArrowUpRight size={14} aria-hidden="true" /></Link></p>}
  </>
}

export function LoginPage() {
  const [searchParams, setSearchParams] = useSearchParams()
  const admin = searchParams.get('role') === 'ADMIN'
  const [busy, setBusy] = useState(false)
  const title = useRef(null)
  function switchWorkspace() {
    if (busy) return
    setSearchParams(admin ? {} : { role: 'ADMIN' }, { replace: true })
    // Keep keyboard focus on a stable semantic heading after the transformation.
    title.current?.focus({ preventScroll: true })
  }
  return <main className={`premium-login ${admin ? 'workspace-admin' : 'workspace-personal'}`}>
    <section className="login-story" aria-labelledby="login-story-title">
      <Brand />
      <div className="login-story-content" key={admin ? 'admin' : 'personal'}>
        <p className="login-eyebrow">{admin ? 'RESTRICTED WORKSPACE' : 'YOUR PERSONAL FINANCE COMPANION'}</p>
        <h2 id="login-story-title" className="login-story-title">{admin ? <>Manage with{' '}<br /><em>confidence.</em></> : <>Your money.{' '}<br />Your goals.{' '}<br /><em>Your future.</em></>}</h2>
        <p className="login-story-description">{admin ? 'Oversee your platform in a protected workspace. Manage access, monitor activity and keep your community secure.' : 'Track expenses, build savings and take control of your financial journey.'}</p>
        {admin ? <AdminIllustration /> : <FinanceIllustration />}
      </div>
      <div className="login-privacy"><Fingerprint size={19} aria-hidden="true" /><span>{admin ? 'Protected access. Purposeful administration.' : 'Your finances are personal. Let’s keep it that way.'}<Link to="/privacy">Privacy first <ArrowUpRight size={12} aria-hidden="true" /></Link></span></div>
    </section>
    <section className="login-workspace" aria-labelledby="login-title">
      <div className="login-toolbar"><span className="workspace-indicator"><span />{admin ? 'ADMINISTRATOR WORKSPACE' : 'YOUR SPACE TO GROW'}</span><ThemeToggle compact /></div>
      <div className="login-form-wrap">
        <div className="login-introduction"><span className="login-entry-icon" aria-hidden="true">{admin ? <ShieldCheck size={25} strokeWidth={1.6} /> : <span>₹</span>}</span>
          <p className="login-eyebrow">{admin ? 'ADMINISTRATOR PORTAL' : 'PERSONAL WORKSPACE'}</p>
          <h1 id="login-title" ref={title} tabIndex={-1}>{admin ? 'Administrator access.' : 'Welcome back.'}</h1>
          <p className="login-subtitle">{admin ? 'Sign in with your authorized credentials to access the administration workspace.' : 'A clearer picture of your finances starts here. Sign in to your personal workspace.'}</p>
        </div>
        <LoginFields key={admin ? 'ADMIN' : 'USER'} admin={admin} onBusyChange={setBusy} />
        <div className="login-workspace-switch"><span>{admin ? 'Looking for your personal workspace?' : 'Here to manage the platform?'}</span>
          <button type="button" onClick={switchWorkspace} disabled={busy} className="login-switch">{admin ? <ArrowLeft size={17} aria-hidden="true" /> : <ShieldCheck size={17} aria-hidden="true" />}{admin ? 'Back to personal login' : 'Administrator access'}{!admin && <ArrowRight size={17} aria-hidden="true" />}</button>
        </div>
      </div>
      <footer className="login-copyright">© {new Date().getFullYear()} RupeeFlow. Every rupee matters.</footer>
    </section>
  </main>
}
