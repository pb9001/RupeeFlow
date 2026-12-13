import { useEffect, useRef, useState } from 'react'
import { Link } from 'react-router-dom'
import { ArrowLeft, ArrowRight, Check } from 'lucide-react'
import { Logo } from '../../../components/common/Logo'
import { ThemeToggle } from '../../../components/common/ThemeToggle'
import { Button } from '../../../components/common/Button'
import { Card } from '../../../components/common/Card'
import { Loader } from '../../../components/common/Loader'
import { ErrorState } from '../../../components/common/ErrorState'
import { useAuth } from '../../../hooks/useAuth'
import { getProfile, saveProfile, getIncomeSources, createIncomeSource, getRecommendations } from '../../../services/profileApi'
import { OccupationStep } from './OccupationStep'
import { IncomeStep } from './IncomeStep'
import { RecommendationsStep } from './RecommendationsStep'
import { blankSource, sourceKey, sourcePayload } from './sourceDrafts'
import '../../../styles/onboarding.css'

const steps = [
  ['Occupation', 'What best describes your work?', 'Choose the occupation that fits your finances today.'],
  ['Income', 'Plan your income sources.', 'This step is optional. Expected income is for planning and does not change your balance.'],
  ['Recommendations', 'Your recommendations', 'Explore these categories and features based on your occupation.'],
]

function Wizard({ initial, updateProfile }) {
  const [step, setStep] = useState(0)
  const [occupation, setOccupation] = useState(initial.profile?.occupation || '')
  const [custom, setCustom] = useState(initial.profile?.customOccupation || '')
  const [saved, setSaved] = useState(initial.sources)
  const [drafts, setDrafts] = useState(() => [blankSource()])
  const [skip, setSkip] = useState(false)
  const [tips, setTips] = useState([])
  const [error, setError] = useState('')
  const [busy, setBusy] = useState(false)
  const pending = useRef(null)
  const uncertain = useRef(new Set())
  const heading = useRef(null)
  useEffect(() => () => pending.current?.abort(), [])
  useEffect(() => { heading.current?.focus({ preventScroll: true }) }, [step])

  function profileFields(completed) {
    return { occupation, customOccupation: occupation === 'OTHER' ? custom.trim() || null : null,
      currency: initial.profile?.currency || 'INR', onboardingCompleted: completed }
  }

  async function saveSources(signal) {
    const remaining = drafts.filter(row => row.sourceName.trim())
    if (!remaining.length || skip) return
    const records = await getIncomeSources(signal)
    setSaved([...records])
    for (const row of remaining) {
      const source = sourcePayload(row)
      const key = sourceKey(source)
      if (!records.some(record => record.active && sourceKey(record) === key)) {
        // A disconnected POST may still be committing. Retry the read, never replay a blind create.
        if (uncertain.current.has(key)) throw new Error(`Still waiting to confirm “${source.sourceName}”. Try Finish Setup again to check, or go back and skip the remaining sources.`)
        try {
          records.push(await createIncomeSource(source, signal))
        } catch (failure) {
          if (!failure.status || [502, 503, 504].includes(failure.status)) {
            uncertain.current.add(key)
            throw new Error(`Could not confirm “${source.sourceName}”. Try Finish Setup again to check whether it was saved.`, { cause: failure })
          }
          throw failure
        }
      }
      uncertain.current.delete(key)
      setSaved([...records])
      setDrafts(previous => previous.filter(item => item.key !== row.key))
    }
  }

  async function advance(skipIncome = false) {
    if (pending.current) return
    const request = new AbortController()
    pending.current = request
    const { signal } = request
    setBusy(true)
    setError('')
    try {
      if (step === 0) {
        const current = await getProfile(signal)
        if (current?.onboardingCompleted) { updateProfile(current); return }
        const profile = await saveProfile(profileFields(false), signal)
        updateProfile(profile)
        setStep(1)
      } else if (step === 1) {
        setTips(await getRecommendations(signal))
        setSkip(skipIncome)
        setStep(2)
      } else {
        const current = await getProfile(signal)
        if (current?.onboardingCompleted) { updateProfile(current); return }
        await saveSources(signal)
        const profile = await saveProfile(profileFields(true), signal)
        if (!profile.onboardingCompleted) throw new Error('Setup was not confirmed. Please try again.')
        updateProfile(profile)
      }
    } catch (failure) {
      if (!signal.aborted) {
        const details = Object.entries(failure.fieldErrors || {}).map(([field, message]) => `${field}: ${message}`)
        setError([failure.message, ...details].join(' '))
      }
    } finally {
      pending.current = null
      if (!signal.aborted) setBusy(false)
    }
  }

  return <Card className="wizard-card">
    <ol className="wizard-track" aria-label="Setup progress">{steps.map(([label], index) =>
      <li key={label} aria-current={step === index ? 'step' : undefined} className={index <= step ? 'reached' : ''}>
        <span>{index < step ? <Check size={15} aria-label="Complete" /> : index + 1}</span>{label}</li>)}</ol>
    <div className="wizard-heading"><small>Step {step + 1} of 3</small><h1 ref={heading} tabIndex={-1}>{steps[step][1]}</h1><p>{steps[step][2]}</p></div>
    <form onSubmit={event => { event.preventDefault(); void advance() }}>
      <fieldset className="wizard-body" disabled={busy} key={step}>
        {step === 0 && <OccupationStep occupation={occupation} custom={custom} onSelect={setOccupation} onCustom={setCustom} />}
        {step === 1 && <IncomeStep occupation={occupation} drafts={drafts} saved={saved} onChange={setDrafts} />}
        {step === 2 && <RecommendationsStep occupation={occupation} recommendations={tips} />}
      </fieldset>
      {error && <p className="wizard-error" role="alert">{error}</p>}
      <div className="wizard-actions">
        {step > 0 && <Button variant="secondary" disabled={busy} onClick={() => { setStep(step - 1); setError('') }}><ArrowLeft size={15} />Back</Button>}
        {step === 1 && <Button variant="quiet" disabled={busy} onClick={() => advance(true)}>Skip for Now</Button>}
        <Button type="submit" disabled={busy}>{busy ? <Loader label="Please wait…" /> : <>{step === 2 ? 'Finish Setup' : 'Continue'}<ArrowRight size={16} /></>}</Button>
      </div>
    </form>
  </Card>
}

export function OnboardingPage() {
  const { updateProfile, logout } = useAuth()
  const [initial, setInitial] = useState(null)
  const [error, setError] = useState('')
  const [attempt, setAttempt] = useState(0)
  const [closing, setClosing] = useState(false)
  useEffect(() => {
    const request = new AbortController()
    async function load() {
      const profile = await getProfile(request.signal)
      if (request.signal.aborted) return
      updateProfile(profile)
      if (profile?.onboardingCompleted) return
      const sources = await getIncomeSources(request.signal)
      if (!request.signal.aborted) setInitial({ profile, sources })
    }
    load().catch(failure => { if (!request.signal.aborted) setError(failure.message) })
    return () => request.abort()
  }, [attempt, updateProfile])

  return <div className="onboarding-shell"><header className="wizard-top">
    <Link to="/" className="brand"><Logo /></Link><div><ThemeToggle compact />
      <Button variant="quiet" disabled={closing} onClick={() => { setClosing(true); void logout() }}>Sign out</Button></div>
  </header><main className="wizard-main">
    {error ? <ErrorState title="Could not load your setup" onRetry={() => { setError(''); setAttempt(value => value + 1) }}>{error}</ErrorState> :
      initial ? <Wizard initial={initial} updateProfile={updateProfile} /> : <Loader label="Loading your financial profile…" />}
  </main></div>
}
