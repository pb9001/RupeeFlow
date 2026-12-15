import { EmptyState } from '../../../components/common/EmptyState'
import { DashboardPanel } from './DashboardPanel'
import { getAllowance } from '../../../services/allowanceApi'
import { getBudgets } from '../../../services/budgetApi'
import { getSavingsGoals } from '../../../services/savingsApi'
import { getUpcomingBills } from '../../../services/billApi'
import { getInsights } from '../../../services/analyticsApi'
import { formatCurrency, formatDate } from '../../../utils/format'
import { todayInIndia } from '../../../utils/indiaDate'
import { FinancialInsightsList } from '../../../components/finance/FinancialInsightsList'

export function FinancialWidgets({ revision }) {
  const today = todayInIndia()
  return <div className="widgets-grid">
    <DashboardPanel title="Smart daily allowance" read={getAllowance} revision={revision}>{a => <>
      <strong className="allowance-amount">{formatCurrency(a.allowance)}<small> / day</small></strong>
      <p>{formatCurrency(a.remainingBudget)} remaining budget · {a.remainingDays} days remaining</p></>}</DashboardPanel>
    <DashboardPanel title="Active budgets" link="/budgets" read={getBudgets} revision={revision}>{rows => {
      const active = rows.filter(b => b.startDate <= today && today <= b.endDate)
      return active.length ? <ul className="widget-list">{active.slice(0, 3).map(b => <li key={b.id}><strong>{b.name}</strong>
        <small>{formatCurrency(b.spent)} of {formatCurrency(b.limitAmount)} · {b.usagePercent}% used</small>
        <progress value={b.usagePercent} max="100" aria-label={`${b.name} utilization`} /></li>)}</ul> :
        <EmptyState title="No active budgets">No budget covers today’s date.</EmptyState>
    }}</DashboardPanel>
    <DashboardPanel title="Savings goals" link="/savings" read={getSavingsGoals}>{rows => rows.length ?
      <ul className="widget-list">{rows.slice(0, 3).map(g => <li key={g.id}><strong>{g.name}</strong>
        <small>{formatCurrency(g.contributed)} of {formatCurrency(g.targetAmount)} · {g.status.toLowerCase()}</small>
        <progress value={g.contributed} max={g.targetAmount} aria-label={`${g.name} contributions`} /></li>)}</ul> :
      <EmptyState title="No savings goals yet">Your goals and contributions will appear here.</EmptyState>}</DashboardPanel>
    <DashboardPanel title="Bill obligations" link="/bills" read={getUpcomingBills}>{rows => rows.length ?
      <ul className="widget-list">{rows.slice(0, 3).map(b => <li key={b.id}><strong>{b.name} · {formatCurrency(b.amount)}</strong>
        <small>{b.dueStatus === 'OVERDUE' ? `Overdue by ${b.daysOverdue} days` : b.dueStatus === 'DUE_TODAY' ? 'Due today' : `Due ${formatDate(b.nextDueDate)}`} · Planning only</small></li>)}</ul> :
      <EmptyState title="No active bill obligations">No active bills are overdue or due within the next 30 days.</EmptyState>}</DashboardPanel>
    <DashboardPanel title="Financial insights" detail="Based on recorded activity this month" read={getInsights} revision={revision}>{items =>
      <FinancialInsightsList items={items}/>}</DashboardPanel>
  </div>
}
