import { useEffect, useRef, useState } from 'react'
import { Download, FileText, Table } from 'lucide-react'
import { Button } from '../../../components/common/Button'
import { Card } from '../../../components/common/Card'
import { ErrorState } from '../../../components/common/ErrorState'
import { Loader } from '../../../components/common/Loader'
import { ReportingPeriodSelector } from '../../../components/finance/ReportingPeriodSelector'
import { getAnalyticsOverview } from '../../../services/analyticsApi'
import { downloadReport } from '../../../services/reportsApi'
import { formatCurrency } from '../../../utils/format'
import { todayInIndia } from '../../../utils/indiaDate'
import { getReportingPeriodRange } from '../../../utils/reportingPeriod'
import '../../../styles/finance-pages.css'

export default function ReportsPage() {
  const today = todayInIndia()
  const [period, setPeriod] = useState(() => getReportingPeriodRange('currentMonth', today))
  const [summaryResource, setSummaryResource] = useState(null)
  const [summaryAttempt, setSummaryAttempt] = useState(0)
  const [busy, setBusy] = useState('')
  const [downloadError, setDownloadError] = useState('')
  const [retryType, setRetryType] = useState('')
  const downloadLock = useRef(false)
  const summaryKey = `${period.from}|${period.to}|${summaryAttempt}`

  useEffect(() => {
    const controller = new AbortController()
    getAnalyticsOverview(controller.signal, period.from, period.to)
      .then(result => !controller.signal.aborted && setSummaryResource({ key: summaryKey, data: result }))
      .catch(error => !controller.signal.aborted && setSummaryResource({ key: summaryKey, error: error.message }))
    return () => controller.abort()
  }, [period.from, period.to, summaryAttempt, summaryKey])

  async function download(type) {
    if (downloadLock.current) return
    if (!period.from || !period.to || period.to < period.from || period.to > today) {
      setDownloadError('Choose a valid date range ending today or earlier.')
      return
    }

    downloadLock.current = true
    setBusy(type)
    setRetryType(type)
    setDownloadError('')
    try {
      const report = await downloadReport(type, period.from, period.to)
      const url = URL.createObjectURL(report.blob)
      const suggestedName = report.disposition?.match(/filename="?([^";]+)"?/i)?.[1]
      const filename = suggestedName && /^[\w.-]+$/.test(suggestedName)
        ? suggestedName
        : `rupeeflow-${period.from}-${period.to}.${type}`
      const anchor = document.createElement('a')
      anchor.href = url
      anchor.download = filename
      document.body.appendChild(anchor)
      anchor.click()
      anchor.remove()
      window.setTimeout(() => URL.revokeObjectURL(url), 1000)
    } catch (error) {
      setDownloadError(`${error.message} Select Retry to try again.`)
    } finally {
      downloadLock.current = false
      setBusy('')
    }
  }

  const currentSummary = summaryResource?.key === summaryKey ? summaryResource : null
  const summary = currentSummary?.data
  const hasTransactions = summary && (Number(summary.periodIncome) !== 0 || Number(summary.periodExpenses) !== 0)

  return <div className="finance-page">
    <div className="finance-header"><div><h1>Reports</h1><p>Download complete backend-generated reports for actual recorded transactions.</p></div></div>
    <ReportingPeriodSelector key={`${period.from}|${period.to}`} from={period.from} to={period.to} onApply={setPeriod} applyLabel="Apply report period" />
    {currentSummary?.error
      ? <ErrorState title="Could not load period summary" onRetry={() => setSummaryAttempt(value => value + 1)}>{currentSummary.error}</ErrorState>
      : !summary
        ? <Card><Loader label="Calculating report-period totals…" /></Card>
        : <>
          <section className="finance-summary" aria-label="Report period financial summary">
            <Card><span>Recorded income</span><strong>{formatCurrency(summary.periodIncome)}</strong></Card>
            <Card><span>Recorded expenses</span><strong>{formatCurrency(summary.periodExpenses)}</strong></Card>
            <Card><span>Net cash flow</span><strong>{formatCurrency(summary.periodNetCashFlow)}</strong></Card>
            <Card><span>Savings contributions</span><strong>{formatCurrency(summary.periodSavingsContributions)}</strong></Card>
          </section>
          <Card className="report-balance-note">
            <h2>Current balances · independent of report period</h2>
            <p>Cash balance: <strong>{formatCurrency(summary.currentCashBalance)}</strong> · Allocated savings: <strong>{formatCurrency(summary.currentAllocatedSavings)}</strong> · Available cash: <strong>{formatCurrency(summary.currentAvailableCash)}</strong></p>
            <small>Upcoming bills and expected income are planning information and are not included as received cash or recorded transactions.</small>
          </Card>
          {!hasTransactions && <p className="report-period" role="status">No transactions were recorded between {summary.from} and {summary.to}. CSV will contain its header only; PDF will include the period summary and an empty-state note.</p>}
        </>}

    <Card className="report-controls">
      <h2>Export selected period</h2>
      {downloadError && <div className="form-alert" role="alert"><p>{downloadError}</p><Button variant="secondary" disabled={Boolean(busy)} onClick={() => download(retryType)}>Retry {retryType.toUpperCase()}</Button></div>}
      {busy && <p role="status">Preparing {busy.toUpperCase()} report for {period.from} to {period.to}…</p>}
      <div className="report-actions">
        <Button disabled={Boolean(busy)} onClick={() => download('pdf')}><Download size={16}/>PDF report</Button>
        <Button variant="secondary" disabled={Boolean(busy)} onClick={() => download('csv')}><Table size={16}/>CSV report</Button>
      </div>
    </Card>
    <div className="finance-grid">
      <Card className="finance-card"><span className="finance-icon"><FileText size={20}/></span><h2>PDF report</h2><p>Includes generated date, period totals, current balances, category shares, transaction details, wrapped descriptions and page numbers.</p></Card>
      <Card className="finance-card"><span className="finance-icon"><Table size={20}/></span><h2>CSV report</h2><p>Includes all matching transactions for spreadsheet analysis. Formula-like text fields are escaped against spreadsheet formula execution.</p></Card>
    </div>
  </div>
}
