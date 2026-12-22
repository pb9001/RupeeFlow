import { useEffect, useRef, useState } from 'react'
import { Link, useNavigate, useSearchParams } from 'react-router-dom'
import { useForm } from 'react-hook-form'
import { ArrowRight } from 'lucide-react'
import toast from 'react-hot-toast'
import { Button } from '../../components/common/Button'
import { Input } from '../../components/forms/Input'
import { PasswordInput } from '../../components/forms/PasswordInput'
import { Loader } from '../../components/common/Loader'
import { useAuth } from '../../hooks/useAuth'
import { requestReset, resetPassword } from '../../services/authApi'

const content = {
  login: ['Welcome back.', 'Sign in to your RupeeFlow account.', 'Sign in'],
  register: ['Create your account.', 'Start tracking your money with RupeeFlow.', 'Create account'],
  forgot: ['Forgot your password?', 'Enter your email and we will send secure reset instructions.', 'Request password reset'],
  reset: ['Reset your password.', 'Enter your reset token and choose a new password.', 'Reset password'],
}

function nonBlank(label) {
  return { required: `Enter ${label}.`, validate: value => value.trim().length > 0 || `Enter ${label}.` }
}

const newPasswordRules = {
  ...nonBlank('a password'),
  minLength: { value: 8, message: 'Use at least 8 characters.' },
  maxLength: { value: 72, message: 'Use at most 72 characters.' },
}

export function AuthForm({ mode }) {
  const auth = useAuth()
  const navigate = useNavigate()
  const [searchParams] = useSearchParams()
  const recoveryRole = searchParams.get('role') === 'ADMIN' ? 'ADMIN' : 'USER'
  const pending = useRef(null)
  useEffect(() => () => pending.current?.abort(), [])
  const [recoveryRequested, setRecoveryRequested] = useState(false)
  const { register, handleSubmit, getValues, setError, formState: { errors, isSubmitting } } = useForm({
    defaultValues: mode === 'reset' ? { token: searchParams.get('token') || '' } : undefined,
  })
  const creating = mode === 'register'
  const resetting = mode === 'reset'
  const signingIn = mode === 'login'
  const passwordName = resetting ? 'newPassword' : 'password'
  const [title, detail, submitLabel] = content[mode]

  async function submit(fields) {
    if (pending.current) return
    const request = new AbortController()
    pending.current = request
    try {
      if (signingIn) await auth.login(fields, request.signal)
      else if (creating) await auth.register(fields, request.signal)
      else if (resetting) {
        await resetPassword(fields, request.signal)
        toast.success('Password updated. Sign in with your new password.')
        navigate(`/login?role=${recoveryRole}`, { replace: true })
      } else {
        await requestReset({ ...fields, role: recoveryRole }, request.signal)
        setRecoveryRequested(true)
      }
    } catch (error) {
      if (request.signal.aborted) return
      if (creating && error.status === 409) {
        setError('email', { message: 'This email is already registered.' }, { shouldFocus: true })
      } else {
        const knownFields = Object.entries(error.fieldErrors || {}).filter(([name]) => Object.hasOwn(fields, name))
        knownFields.forEach(([name, message], index) => setError(name, { message }, { shouldFocus: index === 0 }))
        if (!knownFields.length) setError('root', { message: signingIn && error.status === 401 ?
          'The email address or password is incorrect.' : error.message })
      }
    } finally {
      pending.current = null
    }
  }

  return <section className={`auth-content${resetting ? ` password-reset password-reset-${recoveryRole.toLowerCase()}` : ''}`} data-recovery-role={resetting ? recoveryRole : undefined}><h1 id="auth-title">{resetting ? 'Create a new password' : title}</h1><p>{resetting ? 'Choose a strong password to secure your RupeeFlow account.' : detail}</p>
    {signingIn && auth.notice && <p className="auth-status" role="status">{auth.notice}</p>}
    {recoveryRequested ? <p className="auth-status" role="status">If the account exists, a password reset has been requested.</p> :
      <form className="auth-form" noValidate onSubmit={event => handleSubmit(submit)(event)}>
        {creating && <Input label="Full name" autoComplete="name" error={errors.fullName?.message}
          {...register('fullName', { ...nonBlank('your full name'), maxLength: { value: 100, message: 'Use at most 100 characters.' } })} />}
        {!resetting && <Input type="email" label="Email address" autoComplete="email" autoCapitalize="none" spellCheck={false}
          error={errors.email?.message} {...register('email', { required: 'Enter your email address.',
            validate: value => {
              const input = document.createElement('input')
              input.type = 'email'
              input.value = value
              return !input.validity.typeMismatch || 'Enter a valid email address.'
            },
            ...(creating && { maxLength: { value: 255, message: 'Use at most 255 characters.' } }),
          })} />}
        {resetting && !searchParams.get('token') && <Input label="Reset token" type="password" autoComplete="off" spellCheck={false}
          error={errors.token?.message} {...register('token', nonBlank('your reset token'))} />}
        {mode !== 'forgot' && <PasswordInput label={resetting ? 'New password' : 'Password'} autoComplete={signingIn ? 'current-password' : 'new-password'}
          hint={signingIn ? undefined : 'Use 8 to 72 characters.'} error={errors[passwordName]?.message}
          {...register(passwordName, signingIn ? nonBlank('your password') : newPasswordRules)} />}
        {(creating || resetting) && <PasswordInput label="Confirm password" autoComplete="new-password" error={errors.confirmPassword?.message}
          {...register('confirmPassword', { required: 'Confirm your password.', validate: value => value === getValues(passwordName) || 'Passwords must match.' })} />}
        {signingIn && <Link className="forgot-link" to="/forgot-password">Forgot password?</Link>}
        {resetting && <div className="password-guidance"><strong>Password checklist</strong><span>8–72 characters</span><span>Enter the same password in both fields</span></div>}
        {errors.root && <p className="form-alert" role="alert">{errors.root.message}</p>}
        <Button type="submit" disabled={isSubmitting}>{isSubmitting ? <Loader label="Please wait…" /> : <>{submitLabel}<ArrowRight size={16} /></>}</Button>
      </form>}
    <div className="auth-links">
      {signingIn ? <>New to RupeeFlow? <Link to="/register">Create an account</Link></> :
        <Link to={mode === 'forgot' ? `/login?role=${recoveryRole}` : '/login'}>{creating ? 'Already registered? Sign in' : 'Back to sign in'}</Link>}
      {mode === 'forgot' && <Link to="/reset-password">I have a reset token</Link>}
    </div>
  </section>
}
