import { useEffect, useState } from 'react'
import { Card } from '../common/Card'
import { Loader } from '../common/Loader'
import { Button } from '../common/Button'
import { Input } from '../forms/Input'
import { getIncomeComparison } from '../../services/profileApi'
import { formatCurrency } from '../../utils/format'
import { todayInIndia } from '../../utils/indiaDate'

function monthStart(today) {
  return `${today.slice(0, 7)}-01`
}

function expectedLabel(source) {
  if (source.expectedStatus === 'IRREGULAR') return 'Not forecast (irregular)'
  if (source.expectedStatus === 'NOT_CONFIGURED') return 'Not set'
  if (source.expectedStatus === 'INACTIVE') return 'Inactive'
  return formatCurrency(source.expectedIncome)
}

export function IncomeComparisonPanel({ selectedPeriod }) {
  const today = todayInIndia()
  const initialFrom = monthStart(today)
  const [from, setFrom] = useState(initialFrom)
  const [to, setTo] = useState(today)
  const [period, setPeriod] = useState({ from: initialFrom, to: today })
  const [resource, setResource] = useState(null)
  const [rangeError, setRangeError] = useState('')
  const [attempt, setAttempt] = useState(0)
  const activeFrom = selectedPeriod?.from || period.from
  const activeTo = selectedPeriod?.to || period.to
  const requestKey = `${activeFrom}|${activeTo}|${attempt}`

  useEffect(() => {
    const controller = new AbortController()
    getIncomeComparison(activeFrom, activeTo, controller.signal)
      .then(result => !controller.signal.aborted && setResource({ key: requestKey, data: result }))
      .catch(cause => !controller.signal.aborted && setResource({ key: requestKey, error: cause.message }))
    return () => controller.abort()
  }, [activeFrom, activeTo, attempt, requestKey])

  function submit(event) {
    event.preventDefault()
    if (!from || !to || from > to || to > today) {
      setRangeError('Choose a valid date range ending today or earlier.')
      return
    }
    setRangeError('')
    setPeriod({ from, to })
  }

  const currentResource = resource?.key === requestKey ? resource : null
  const currentData = currentResource?.data

  return <Card className="income-comparison">
    <div className="panel-heading"><div><h2>Expected vs actual income</h2>
      <small>Expected amounts are planning estimates and never count as received cash.</small></div></div>
    {!selectedPeriod&&<form className="income-comparison-controls" onSubmit={submit}>
      <Input label="From" name="incomeFrom" type="date" value={from} max={today} onChange={event => setFrom(event.target.value)} required />
      <Input label="To" name="incomeTo" type="date" value={to} max={today} onChange={event => setTo(event.target.value)} required />
      <Button type="submit">Compare period</Button>
    </form>}
    {rangeError&&<p className="form-alert" role="alert">{rangeError}</p>}
    {currentResource?.error&&<p className="form-alert" role="alert">{currentResource.error} <Button variant="secondary" onClick={()=>setAttempt(value=>value+1)}>Retry</Button></p>}
    {!currentData&&!currentResource?.error&&<Loader label="Comparing income sources…" />}
    {currentData&&<>
      <p className="income-period">Period: {currentData.from} to {currentData.to} · Actual income recorded: <strong>{formatCurrency(currentData.actualIncome)}</strong></p>
      {currentData.sources.length?<div className="income-table-scroll"><table className="income-comparison-table">
        <thead><tr><th scope="col">Income source</th><th scope="col">Frequency</th><th scope="col">Expected in period</th><th scope="col">Actual linked income</th><th scope="col">Actual − expected</th></tr></thead>
        <tbody>{currentData.sources.map(source=><tr key={source.sourceId}>
          <th scope="row">{source.sourceName}{!source.active&&<small> · Inactive</small>}</th>
          <td>{source.frequency.toLowerCase()}</td>
          <td>{expectedLabel(source)}</td>
          <td>{formatCurrency(source.actualIncome)}</td>
          <td>{source.difference==null?'Not comparable':source.difference>0?`+${formatCurrency(source.difference)}`:formatCurrency(source.difference)}</td>
        </tr>)}</tbody>
      </table></div>:<p>No income sources are configured. Actual income without a source is still included in the cash totals.</p>}
      <p className="unassigned-income">Income without a source: <strong>{formatCurrency(currentData.unassignedActualIncome)}</strong>. It is actual income, but is not assigned to a source comparison.</p>
      <details className="income-rules"><summary>How expected income is calculated</summary>
        <p>Daily amounts are multiplied by calendar days in the selected range. Weekly amounts are prorated by days ÷ 7. Monthly amounts are prorated within each calendar month. Irregular, inactive, or unconfigured sources have no expected estimate; their missing estimate is not treated as zero.</p>
      </details>
    </>}
  </Card>
}
