import { useEffect, useState } from 'react'
import { Plus, Trophy } from 'lucide-react'
import toast from 'react-hot-toast'
import { Button } from '../../../components/common/Button'
import { Card } from '../../../components/common/Card'
import { ConfirmDialog } from '../../../components/common/ConfirmDialog'
import { EmptyState } from '../../../components/common/EmptyState'
import { ErrorState } from '../../../components/common/ErrorState'
import { Loader } from '../../../components/common/Loader'
import { Modal } from '../../../components/common/Modal'
import { Input } from '../../../components/forms/Input'
import {
  createChallenge, deleteChallengeEntry, getChallenge, getChallengeEntries,
  getChallengeTemplates, getChallenges, recordChallengeEntry, updateChallengeStatus
} from '../../../services/advancedApi'
import { formatCurrency, formatDate } from '../../../utils/format'
import { todayInIndia } from '../../../utils/indiaDate'
import '../../../styles/finance-pages.css'

const freshForm = template => ({
  templateName: template.name,
  name: template.name,
  type: template.type,
  durationDays: String(template.durationDays),
  baseAmount: String(template.baseAmount),
  stepAmount: String(template.stepAmount),
  targetAmount: String(template.targetAmount || ''),
  customSchedule: (template.customSchedule || []).map((day, index) => ({
    key: `${template.name}-${index}`,
    dayNumber: String(day.dayNumber),
    plannedAmount: String(day.plannedAmount)
  }))
})

function cents(value) {
  const text = String(value ?? '0').trim()
  const match = text.match(/^(\d+)(?:\.(\d{0,2}))?$/)
  if (!match) return null
  return BigInt(match[1]) * 100n + BigInt((match[2] || '').padEnd(2, '0') || '0')
}

function moneyString(value) {
  const whole = value / 100n
  const fraction = String(value % 100n).padStart(2, '0')
  return `${whole}.${fraction}`
}

function displayAmount(value) {
  return Number(value) / 100
}

function plannedTotalCents(form) {
  const days = Number(form.durationDays)
  const base = cents(form.baseAmount)
  const step = cents(form.stepAmount)
  if (!Number.isInteger(days) || days < 1 || base == null || step == null) return 0n
  const count = BigInt(days)
  if (form.type === 'INCREASING') return count * base + step * count * BigInt(days - 1) / 2n
  if (form.type === 'REVERSE') return count * base - step * count * BigInt(days - 1) / 2n
  if (form.type === 'FIXED') return count * base
  return form.customSchedule.reduce((sum, day) => sum + (cents(day.plannedAmount) ?? 0n), 0n)
}

function validSchedule(form) {
  if (form.type !== 'CUSTOM') return true
  const days = form.customSchedule.map(day => Number(day.dayNumber))
  return form.customSchedule.length > 0
    && days.every(day => Number.isInteger(day) && day >= 1 && day <= Number(form.durationDays))
    && new Set(days).size === days.length
    && form.customSchedule.every(day => cents(day.plannedAmount) != null)
    && plannedTotalCents(form) > 0n
}

function entryLabel(state) {
  return ({
    UPCOMING: 'Upcoming',
    DUE_TODAY: 'Due today',
    PARTIALLY_SAVED: 'Partially saved',
    COMPLETED: 'Completed',
    MISSED: 'Missed',
    REST_DAY: 'Rest day',
    INACTIVE: 'Inactive'
  })[state] || state
}

export default function ChallengesPage() {
  const [rows, setRows] = useState(null)
  const [templates, setTemplates] = useState([])
  const [error, setError] = useState('')
  const [attempt, setAttempt] = useState(0)
  const [modal, setModal] = useState(false)
  const [form, setForm] = useState(null)
  const [selected, setSelected] = useState(null)
  const [entries, setEntries] = useState([])
  const [entriesLoading, setEntriesLoading] = useState(false)
  const [busy, setBusy] = useState(false)
  const [pendingDelete, setPendingDelete] = useState(null)
  const [confirmCancel, setConfirmCancel] = useState(false)

  useEffect(() => {
    let live = true
    Promise.all([getChallenges(), getChallengeTemplates()])
      .then(([challengeRows, challengeTemplates]) => {
        if (!live) return
        setRows(challengeRows)
        setTemplates(challengeTemplates)
        setForm(current => current || freshForm(challengeTemplates.find(item => item.type === 'FIXED')))
      })
      .catch(exception => live && setError(exception.message))
    return () => { live = false }
  }, [attempt])

  const refresh = () => {
    setRows(null)
    setError('')
    setAttempt(value => value + 1)
  }

  async function refreshSelected(id = selected?.id) {
    if (!id) return
    const [challenge, schedule] = await Promise.all([getChallenge(id), getChallengeEntries(id)])
    setSelected(challenge)
    setEntries(schedule)
  }

  function applyTemplate(template) {
    setForm(freshForm(template))
    setError('')
  }

  function updateForm(field, value) {
    setForm(current => {
      const next = { ...current, [field]: value }
      if (field === 'durationDays' && next.type === 'CUSTOM') {
        next.targetAmount = moneyString(next.customSchedule.reduce((sum, day) => sum + (cents(day.plannedAmount) ?? 0n), 0n))
      }
      return next
    })
  }

  function updateCustomDay(index, field, value) {
    setForm(current => {
      const customSchedule = current.customSchedule.map((day, dayIndex) =>
        dayIndex === index ? { ...day, [field]: value } : day)
      const total = customSchedule.reduce((sum, day) => sum + (cents(day.plannedAmount) ?? 0n), 0n)
      return { ...current, customSchedule, targetAmount: moneyString(total) }
    })
  }

  function addCustomDay() {
    setForm(current => {
      const usedDays = new Set(current.customSchedule.map(day => Number(day.dayNumber)))
      let nextDay = 1
      while (usedDays.has(nextDay) && nextDay <= Number(current.durationDays)) nextDay++
      if (nextDay > Number(current.durationDays)) return current
      return {
        ...current,
        customSchedule: [...current.customSchedule, {
          key: `${Date.now()}-${current.customSchedule.length}`,
          dayNumber: String(nextDay),
          plannedAmount: '0.00'
        }]
      }
    })
  }

  function removeCustomDay(index) {
    setForm(current => {
      const customSchedule = current.customSchedule.filter((_, dayIndex) => dayIndex !== index)
      const total = customSchedule.reduce((sum, day) => sum + (cents(day.plannedAmount) ?? 0n), 0n)
      return { ...current, customSchedule, targetAmount: moneyString(total) }
    })
  }

  async function create(event) {
    event.preventDefault()
    if (busy || !form || !validSchedule(form)) return
    const total = plannedTotalCents(form)
    if (form.type === 'REVERSE' && cents(form.baseAmount) - cents(form.stepAmount) * BigInt(Number(form.durationDays) - 1) < 0n) {
      setError('Reverse challenge amounts cannot become negative.')
      return
    }
    setBusy(true)
    setError('')
    try {
      const fields = {
        name: form.name.trim(),
        challengeType: form.type,
        startDate: event.target.startDate.value,
        durationDays: Number(form.durationDays),
        baseAmount: form.baseAmount || '0',
        stepAmount: form.stepAmount || '0',
        targetAmount: form.type === 'CUSTOM' ? moneyString(total) : form.targetAmount,
        ...(form.type === 'CUSTOM' ? {
          customSchedule: form.customSchedule.map(({ dayNumber, plannedAmount }) => ({
            dayNumber: Number(dayNumber),
            plannedAmount
          }))
        } : {})
      }
      await createChallenge(fields)
      toast.success('Challenge created.')
      setModal(false)
      refresh()
    } catch (exception) {
      setError(exception.message)
    } finally {
      setBusy(false)
    }
  }

  async function open(challenge) {
    setSelected(challenge)
    setEntries([])
    setEntriesLoading(true)
    try {
      await refreshSelected(challenge.id)
    } catch (exception) {
      setError(exception.message)
    } finally {
      setEntriesLoading(false)
    }
  }

  async function record(event) {
    event.preventDefault()
    if (busy || !selected || selected.status !== 'ACTIVE') return
    setBusy(true)
    setError('')
    try {
      await recordChallengeEntry(selected.id, {
        dayNumber: Number(event.target.dayNumber.value),
        savingDate: event.target.savingDate.value,
        savedAmount: Number(event.target.savedAmount.value)
      })
      toast.success('Challenge saving updated.')
      await refreshSelected()
      refresh()
    } catch (exception) {
      setError(exception.message)
    } finally {
      setBusy(false)
    }
  }

  async function removeEntry() {
    if (!pendingDelete || busy) return
    setBusy(true)
    setError('')
    try {
      await deleteChallengeEntry(selected.id, pendingDelete.id)
      setPendingDelete(null)
      await refreshSelected()
      refresh()
    } catch (exception) {
      setError(exception.message)
    } finally {
      setBusy(false)
    }
  }

  async function status(value) {
    if (busy) return
    setBusy(true)
    setError('')
    try {
      await updateChallengeStatus(selected.id, value)
      toast.success(`Challenge ${value.toLowerCase()}.`)
      await refreshSelected()
      refresh()
      if (value === 'CANCELLED') setConfirmCancel(false)
    } catch (exception) {
      setError(exception.message)
    } finally {
      setBusy(false)
    }
  }

  const selectedTemplate = form?.templateName
  const duration = Number(form?.durationDays)
  const usedDays = new Set((form?.customSchedule || []).map(day => Number(day.dayNumber)))
  const scheduleValid = form && validSchedule(form)

  return <div className="finance-page">
    <div className="finance-header"><div><h1>Saving Challenges</h1><p>Save consistently with a clear, editable daily schedule.</p></div><Button onClick={() => { setError(''); setModal(true) }}><Plus size={16}/>Start Challenge</Button></div>
    {!rows ? error ? <ErrorState title="Could not load challenges" onRetry={refresh}>{error}</ErrorState> : <Card><Loader label="Loading challenges…"/></Card> : <>
      <section className="finance-summary">
        <Card><span>Active challenges</span><strong>{rows.filter(row => row.status === 'ACTIVE').length}</strong></Card>
        <Card><span>Total saved</span><strong>{formatCurrency(rows.reduce((sum, row) => sum + Number(row.saved), 0))}</strong></Card>
        <Card><span>Completed</span><strong>{rows.filter(row => row.status === 'COMPLETED').length}</strong></Card>
      </section>
      {rows.length ? <div className="finance-grid">{rows.map(challenge => <Card key={challenge.id} className="finance-card">
        <div className="finance-card-top"><span className="finance-icon"><Trophy size={20}/></span><span>{challenge.status}</span></div>
        <h2>{challenge.name}</h2><p>{challenge.type} · {challenge.durationDays} days · Started {formatDate(challenge.startDate)}</p>
        <strong>{formatCurrency(challenge.saved)} saved of {formatCurrency(challenge.targetAmount)}</strong>
        <progress value={Math.min(100, Number(challenge.progressPercent))} max="100" aria-label={`${challenge.name} progress`}/>
        <small>{Number(challenge.progressPercent).toFixed(1)}% · {formatCurrency(challenge.remaining)} target remaining</small>
        <small>Planned {formatCurrency(challenge.totalPlanned)} · {challenge.remainingDays} days remaining · {challenge.missedDays} missed days</small>
        <div className="finance-actions"><Button variant="quiet" onClick={() => open(challenge)}>View schedule</Button></div>
      </Card>)}</div> : <Card><EmptyState title="No saving challenges yet">Choose a challenge template to begin.</EmptyState></Card>}
    </>}

    {modal && <Modal open title="Start saving challenge" onClose={() => !busy && setModal(false)}>
      {!form ? <Loader label="Loading challenge templates…"/> : <form className="finance-form" onSubmit={create}>
        <fieldset disabled={busy}>
          <div className="challenge-templates" aria-label="Challenge templates">
            {templates.map(template => <label key={template.name} className="challenge-template">
              <input type="radio" name="challengeTemplate" value={template.name} checked={selectedTemplate === template.name} onChange={() => applyTemplate(template)}/>
              <strong>{template.name}</strong><small>{template.description}</small>
            </label>)}
          </div>
          <Input label="Challenge name" name="name" value={form.name} onChange={event => updateForm('name', event.target.value)} required maxLength={100}/>
          <div className="finance-form-grid">
            <Input label="Start date" name="startDate" type="date" defaultValue={todayInIndia()} required/>
            <Input label="Duration (days)" name="durationDays" type="number" min="1" max="365" value={form.durationDays} onChange={event => updateForm('durationDays', event.target.value)} required/>
          </div>
          {form.type !== 'CUSTOM' && <div className="finance-form-grid">
            <Input label="Starting / daily amount (₹)" name="baseAmount" type="number" min="0" step="0.01" value={form.baseAmount} onChange={event => updateForm('baseAmount', event.target.value)} required/>
            {form.type !== 'FIXED' && <Input label="Daily step (₹)" name="stepAmount" type="number" min="0" step="0.01" value={form.stepAmount} onChange={event => updateForm('stepAmount', event.target.value)} required/>}
          </div>}
          {form.type === 'CUSTOM' ? <section className="custom-schedule">
            <div className="custom-schedule-heading"><h3>Selected saving days</h3><Button type="button" variant="secondary" onClick={addCustomDay}><Plus size={14}/>Add day</Button></div>
            <p>Unlisted days are rest days. The target is calculated from this schedule.</p>
            {form.customSchedule.map((day, index) => <div className="custom-schedule-row" key={day.key}>
              <label>Day
                <select aria-label={`Saving day ${index + 1}`} value={day.dayNumber} onChange={event => updateCustomDay(index, 'dayNumber', event.target.value)}>
                  {Array.from({ length: Math.min(duration || 0, 365) }, (_, dayIndex) => dayIndex + 1)
                    .filter(dayNumber => !usedDays.has(dayNumber) || dayNumber === Number(day.dayNumber))
                    .map(dayNumber => <option key={dayNumber} value={dayNumber}>{dayNumber}</option>)}
                </select>
              </label>
              <label>Planned amount (₹)<input aria-label={`Planned amount for day ${day.dayNumber}`} type="number" min="0" step="0.01" value={day.plannedAmount} onChange={event => updateCustomDay(index, 'plannedAmount', event.target.value)}/></label>
              <Button type="button" variant="quiet" aria-label={`Remove day ${day.dayNumber}`} onClick={() => removeCustomDay(index)}>Remove</Button>
            </div>)}
            {!form.customSchedule.length && <p className="form-alert" role="status">Add one or more saving days to create a schedule.</p>}
          </section> : <Input label="Challenge target (₹)" name="targetAmount" type="number" min="0.01" step="0.01" value={form.targetAmount} onChange={event => updateForm('targetAmount', event.target.value)} required/>}
          <p className="schedule-total">Total planned savings: <strong>{formatCurrency(displayAmount(plannedTotalCents(form)))}</strong></p>
        </fieldset>
        {error && <p className="form-alert" role="alert">{error}</p>}
        <Button type="submit" disabled={busy || (form.type === 'CUSTOM' && !scheduleValid)}>{busy ? 'Creating…' : 'Create challenge'}</Button>
      </form>}
    </Modal>}

    {selected && <Modal open title={selected.name} onClose={() => !busy && setSelected(null)}>
      <div className="challenge-status">
        <div>
          <p><b>{formatCurrency(selected.saved)}</b> saved · {formatCurrency(selected.remaining)} target remaining</p>
          <p>{formatCurrency(selected.totalPlanned)} planned · {selected.completedDays} completed days · {selected.missedDays} missed days · {selected.remainingDays} days remaining</p>
          <p>Today's planned saving: {formatCurrency(selected.todayPlannedAmount)} · Outstanding planned: {formatCurrency(selected.outstandingPlannedAmount)}</p>
          {selected.suggestedCatchUpAmount != null && <p>Suggested catch-up: {formatCurrency(selected.suggestedCatchUpAmount)} per remaining saving day. The original schedule is unchanged.</p>}
          <small>Challenge progress is separate from cash balance and savings-goal allocations.</small>
        </div>
        <div className="finance-actions">
          {selected.status === 'ACTIVE' && <Button variant="secondary" disabled={busy} onClick={() => status('PAUSED')}>Pause</Button>}
          {selected.status === 'PAUSED' && <Button variant="secondary" disabled={busy} onClick={() => status('ACTIVE')}>Resume</Button>}
          {selected.status === 'ACTIVE' && Number(selected.saved) >= Number(selected.targetAmount) && <Button variant="secondary" disabled={busy} onClick={() => status('COMPLETED')}>Complete</Button>}
          {['ACTIVE', 'PAUSED'].includes(selected.status) && <Button variant="quiet" disabled={busy} onClick={() => setConfirmCancel(true)}>Cancel challenge</Button>}
        </div>
      </div>
      {selected.status === 'ACTIVE' ? <form className="finance-form" onSubmit={record}>
        <p>Recording a day replaces that day's saved total; enter the updated cumulative amount for partial or catch-up savings.</p>
        <div className="finance-form-grid"><Input label="Day number" name="dayNumber" type="number" min="1" max={selected.durationDays} required/><Input label="Actual saving date" name="savingDate" type="date" defaultValue={todayInIndia()} required/></div>
        <Input label="Total actually saved for this day (₹)" name="savedAmount" type="number" min="0" step="0.01" required/>
        <Button type="submit" disabled={busy}>{busy ? 'Saving…' : 'Record saving'}</Button>
      </form> : <p className="form-alert" role="status">This challenge is {selected.status.toLowerCase()}; resume it before recording savings.</p>}
      {error && <p className="form-alert" role="alert">{error}</p>}
      {entriesLoading ? <Card><Loader label="Loading challenge schedule…"/></Card> : entries.length ? <div className="entry-grid">{entries.map(entry => <div key={entry.id} className={`entry challenge-entry challenge-entry-${entry.state.toLowerCase()}`}>
        <span>Day {entry.dayNumber} · Due {formatDate(entry.scheduledDate)}</span>
        <b>{entryLabel(entry.state)}</b>
        <small>Planned {formatCurrency(entry.plannedAmount)} · Saved {formatCurrency(entry.savedAmount)}</small>
        {Number(entry.savedAmount) > 0 && <small>Recorded {formatDate(entry.savingDate)}</small>}
        {Number(entry.outstandingPlannedAmount) > 0 && <small>{formatCurrency(entry.outstandingPlannedAmount)} outstanding</small>}
        {Number(entry.savedAmount) > 0 && <Button variant="quiet" disabled={busy} onClick={() => setPendingDelete(entry)}>Remove recorded amount</Button>}
      </div>)}</div> : <Card><EmptyState title="Schedule unavailable">There are no challenge entries to display.</EmptyState></Card>}
    </Modal>}

    <ConfirmDialog open={Boolean(pendingDelete)} title="Remove recorded savings?" busy={busy} onCancel={() => !busy && setPendingDelete(null)} onConfirm={removeEntry} confirmLabel="Remove">
      This clears the saved amount recorded for day {pendingDelete?.dayNumber}. It does not create or delete a financial transaction.
    </ConfirmDialog>
    <ConfirmDialog open={confirmCancel} title="Cancel challenge?" busy={busy} onCancel={() => !busy && setConfirmCancel(false)} onConfirm={() => status('CANCELLED')} confirmLabel="Cancel challenge">
      The challenge schedule and recorded progress will be kept, but the challenge will no longer accrue missed days.
    </ConfirmDialog>
  </div>
}
