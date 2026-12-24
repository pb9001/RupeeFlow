import { useOutletContext } from 'react-router-dom'
import { ArrowDownLeft, ArrowUpRight, PiggyBank, Wallet, Plus, Minus, CalendarDays } from 'lucide-react'
import { useAuth } from '../../../hooks/useAuth'
import { useResource } from '../../../hooks/useResource'
import { Button } from '../../../components/common/Button'
import { Card } from '../../../components/common/Card'
import { EmptyState } from '../../../components/common/EmptyState'
import { ResourceView } from '../../../components/common/ResourceView'
import { getSummary, getRecentTransactions, getSpending } from '../../../services/dashboardApi'
import { getMonthly } from '../../../services/analyticsApi'
import { DashboardPanel } from './DashboardPanel'
import { useEffect, useState } from 'react'
import { FinancialWidgets } from './FinancialWidgets'
import { formatDate, formatCurrency } from '../../../utils/format'
import { todayInIndia } from '../../../utils/indiaDate'

const greetings = {
  STUDENT: 'Keep track of pocket money, study expenses and savings.',
  PROFESSIONAL: 'Review your salary, spending and monthly savings.',
  BUSINESS_OWNER: 'Keep your personal income and expenses in view.',
  FREELANCER: 'Track project income and plan for irregular payments.',
  OTHER: 'Review your spending and progress towards your goals.',
}
const metrics = [
  ['Available Balance', 'currentAvailableCash', Wallet],
  ['Income', 'periodIncome', ArrowDownLeft],
  ['Expenses', 'periodExpenses', ArrowUpRight],
  ['Savings', 'currentAllocatedSavings', PiggyBank],
]

function RecentTransactions({ rows }) {
  if (!rows.length) return <EmptyState title="No transactions yet">Use Add income or Add expense to record your first transaction.</EmptyState>
  return <ul className="recent-list">{rows.map(t => {
    const income = t.type === 'INCOME'
    const Icon = income ? ArrowDownLeft : ArrowUpRight
    return <li key={t.id}><span className={`tx-icon ${income ? 'positive' : 'negative'}`}><Icon size={18} /></span>
      <div><strong>{t.description || t.categoryName}</strong><small>{t.categoryName} · {formatDate(t.transactionDate)} · {income ? 'Income' : 'Expense'}</small></div>
      <b className={income ? 'positive' : 'negative'}>{income ? '+' : '−'}{formatCurrency(t.amount)}</b></li>
  })}</ul>
}

export default function DashboardPage() {
  const { revision, openTransaction } = useOutletContext()
  const { user, profile } = useAuth()
  const summary = useResource(getSummary, revision)
  const [secondaryReady, setSecondaryReady] = useState(false)
  useEffect(() => {
    if (!summary.data) return
    if ('requestIdleCallback' in window) {
      const id = window.requestIdleCallback(() => setSecondaryReady(true), { timeout: 2500 })
      return () => window.cancelIdleCallback(id)
    }
    const id = window.setTimeout(() => setSecondaryReady(true), 1200)
    return () => window.clearTimeout(id)
  }, [summary.data])
  return <div className="financial-dashboard">
    <div className="dashboard-welcome"><div><small><CalendarDays size={15} />{formatDate(todayInIndia())}</small>
      <h1>Welcome back, {user.fullName}.</h1><p>{greetings[profile.occupation]}</p></div>
      <div className="actions"><Button onClick={() => openTransaction('INCOME')}><Plus size={16} />Add income</Button>
        <Button variant="secondary" onClick={() => openTransaction('EXPENSE')}><Minus size={16} />Add expense</Button></div></div>
    <section aria-label="Financial summary"><ResourceView resource={summary} label="financial summary">{data =>
      <div className="summary-grid">{metrics.map(([label, key, Icon], index) => <Card key={key} className={`metric${index === 0 ? ' metric-primary' : ''}`}>
        <div><span>{label}</span><Icon size={17} /></div><strong>{formatCurrency(data[key])}</strong><small>{index === 1 || index === 2 ? <>{new Date().toLocaleString('en-IN', { month: 'long', year: 'numeric', timeZone: 'Asia/Kolkata' })} to date</> : 'Current'}</small>
      </Card>)}</div>}</ResourceView></section>
    {secondaryReady && <SecondaryDashboard revision={revision} />}
  </div>
}

function SecondaryDashboard({ revision }) {
  const [charts, setCharts] = useState(null)
  useEffect(() => {
    let active = true
    import('./DashboardCharts').then(module => { if (active) setCharts(module) })
    return () => { active = false }
  }, [])
  return <>
    <div className="dashboard-charts">
      <DashboardPanel title="Income vs expenses" detail="Monthly totals · last 12 months" read={getMonthly} revision={revision}>{rows => charts ? <charts.CashflowChart rows={rows} /> : <span className="inline-loading" aria-label="Loading chart" />}</DashboardPanel>
      <DashboardPanel title="Spending by category" detail="Month to date" read={getSpending} revision={revision}>{rows => charts ? <charts.SpendingChart rows={rows} /> : <span className="inline-loading" aria-label="Loading chart" />}</DashboardPanel>
    </div>
    <DashboardPanel title="Recent transactions" link="/transactions" read={getRecentTransactions} revision={revision}>{rows => <RecentTransactions rows={rows} />}</DashboardPanel>
    <FinancialWidgets revision={revision} />
  </>
}
