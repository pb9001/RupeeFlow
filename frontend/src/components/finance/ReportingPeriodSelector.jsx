import { useState } from 'react'
import { Button } from '../common/Button'
import { Card } from '../common/Card'
import { Input } from '../forms/Input'
import { todayInIndia } from '../../utils/indiaDate'
import { getReportingPeriodRange, matchingReportingPeriod, reportingPeriods } from '../../utils/reportingPeriod'

export function ReportingPeriodSelector({ from, to, onApply, applyLabel = 'Apply period' }) {
  const today = todayInIndia()
  const [preset, setPreset] = useState(() => matchingReportingPeriod(from, to, today))
  const [draftFrom, setDraftFrom] = useState(from)
  const [draftTo, setDraftTo] = useState(to)
  const [error, setError] = useState('')

  function choosePreset(event) {
    const value = event.target.value
    setPreset(value)
    setError('')
    if (value === 'custom') return
    const range = getReportingPeriodRange(value, today)
    setDraftFrom(range.from)
    setDraftTo(range.to)
    onApply(range)
  }

  function submit(event) {
    event.preventDefault()
    if (!draftFrom || !draftTo || draftFrom > draftTo || draftTo > today) {
      setError('Choose a valid date range ending today or earlier.')
      return
    }
    setError('')
    onApply({ from: draftFrom, to: draftTo })
  }

  return <Card className="reporting-period">
    <form className="reporting-period-form" onSubmit={submit}>
      <label className="field" htmlFor="reporting-period-preset">
        <span>Reporting period</span>
        <select id="reporting-period-preset" value={preset} onChange={choosePreset}>
          {reportingPeriods.map(option => <option key={option.value} value={option.value}>{option.label}</option>)}
        </select>
      </label>
      <Input label="From" name="reportingFrom" type="date" value={draftFrom} max={today}
        onChange={event => { setDraftFrom(event.target.value); setPreset('custom') }} required />
      <Input label="To" name="reportingTo" type="date" value={draftTo} max={today}
        onChange={event => { setDraftTo(event.target.value); setPreset('custom') }} required />
      <Button type="submit">{applyLabel}</Button>
      {error && <p className="form-alert" role="alert">{error}</p>}
    </form>
  </Card>
}
