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
import { CashflowChart, SpendingChart } from './DashboardCharts'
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
  ['Period net cash flow', 'periodNetCashFlow', Wallet, 'Period income less expenses · month to date'],
  ['Period income', 'periodIncome', ArrowDownLeft, 'Actual income · month to date'],
  ['Period expenses', 'periodExpenses', ArrowUpRight, 'Actual expenses · month to date'],
  ['Current cash balance', 'currentCashBalance', Wallet, 'Income less expenses, adjusted for outstanding borrowed and lent amounts'],
  ['Current allocated savings', 'currentAllocatedSavings', PiggyBank, 'Goal contributions through today'],
  ['Current available cash', 'currentAvailableCash', Wallet, 'Current cash balance less allocated savings'],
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
  return <div className="financial-dashboard">
    <div className="dashboard-welcome"><div><small><CalendarDays size={15} />{formatDate(todayInIndia())}</small>
      <h1>Welcome back, {user.fullName}.</h1><p>{greetings[profile.occupation]}</p></div>
      <div className="actions"><Button onClick={() => openTransaction('INCOME')}><Plus size={16} />Add income</Button>
        <Button variant="secondary" onClick={() => openTransaction('EXPENSE')}><Minus size={16} />Add expense</Button></div></div>
    <section aria-label="Financial summary"><ResourceView resource={summary} label="financial summary">{data =>
      <div className="summary-grid">{metrics.map(([label, key, Icon, caption]) => <Card key={key} className={`metric metric-${key}`}>
        <div><span>{label}</span><Icon size={17} /></div><strong>{formatCurrency(data[key])}</strong><small>{caption}</small>
      </Card>)}</div>}</ResourceView></section>
    <div className="dashboard-charts">
      <DashboardPanel title="Income vs expenses" detail="Monthly totals · last 12 months" read={getMonthly} revision={revision}>{rows => <CashflowChart rows={rows} />}</DashboardPanel>
      <DashboardPanel title="Spending by category" detail="Month to date" read={getSpending} revision={revision}>{rows => <SpendingChart rows={rows} />}</DashboardPanel>
    </div>
    <DashboardPanel title="Recent transactions" link="/transactions" read={getRecentTransactions} revision={revision}>{rows => <RecentTransactions rows={rows} />}</DashboardPanel>
    <FinancialWidgets revision={revision} />
  </div>
}
