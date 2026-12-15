import { useEffect, useState } from 'react'
import { Bar, CartesianGrid, Cell, ComposedChart, Line, Pie, PieChart, ResponsiveContainer, Tooltip, XAxis, YAxis } from 'recharts'
import { Card } from '../../../components/common/Card'
import { Loader } from '../../../components/common/Loader'
import { ErrorState } from '../../../components/common/ErrorState'
import { EmptyState } from '../../../components/common/EmptyState'
import { IncomeComparisonPanel } from '../../../components/finance/IncomeComparisonPanel'
import { FinancialInsightsList } from '../../../components/finance/FinancialInsightsList'
import { ReportingPeriodSelector } from '../../../components/finance/ReportingPeriodSelector'
import { getAnalyticsCategories, getAnalyticsOverview, getInsights, getMonthly } from '../../../services/analyticsApi'
import { formatCurrency } from '../../../utils/format'
import { todayInIndia } from '../../../utils/indiaDate'
import { getReportingPeriodRange } from '../../../utils/reportingPeriod'
import '../../../styles/finance-pages.css'

function percentage(value) {
  const amount = Number(value)
  return Number.isFinite(amount) ? `${amount.toFixed(2)}%` : '—'
}

export default function AnalyticsPage() {
  const today = todayInIndia()
  const [period, setPeriod] = useState(() => getReportingPeriodRange('last12Months', today))
  const [resource, setResource] = useState(null)
  const [attempt, setAttempt] = useState(0)
  const requestKey = `${period.from}|${period.to}|${attempt}`

  useEffect(() => {
    const controller = new AbortController()
    Promise.all([
      getAnalyticsOverview(controller.signal, period.from, period.to),
      getMonthly(controller.signal, period.from, period.to),
      getAnalyticsCategories(controller.signal, period.from, period.to),
      getInsights(controller.signal),
    ]).then(([overview, monthly, categories, insights]) => {
      if (!controller.signal.aborted) setResource({ key: requestKey, data: { overview, monthly, categories, insights } })
    }).catch(cause => {
      if (!controller.signal.aborted) setResource({ key: requestKey, error: cause.message })
    })
    return () => controller.abort()
  }, [attempt, period.from, period.to, requestKey])

  const currentResource = resource?.key === requestKey ? resource : null

  const page = <div className="finance-page">
    <div className="finance-header"><div><h1>Financial Analytics</h1><p>Actual financial records for the selected date range.</p></div></div>
    <ReportingPeriodSelector key={`${period.from}|${period.to}`} from={period.from} to={period.to} onApply={setPeriod} />
    {currentResource?.error
      ? <ErrorState title="Could not load analytics" onRetry={() => setAttempt(value => value + 1)}>{currentResource.error}</ErrorState>
      : !currentResource
        ? <Card><Loader label="Loading selected-period analytics…" /></Card>
        : <AnalyticsContent data={currentResource.data} period={period} />}
  </div>
  return page
}

function AnalyticsContent({ data, period }) {
  const { overview, monthly, categories, insights } = data
  const hasTransactions = Number(overview.periodIncome) !== 0 || Number(overview.periodExpenses) !== 0
  const hasPeriodActivity = hasTransactions || Number(overview.periodSavingsContributions) !== 0

  return <>
    <section className="finance-summary" aria-label="Selected period and current balances">
      <Card><span>Recorded income · selected period</span><strong>{formatCurrency(overview.periodIncome)}</strong></Card>
      <Card><span>Recorded expenses · selected period</span><strong>{formatCurrency(overview.periodExpenses)}</strong></Card>
      <Card><span>Net cash flow · selected period</span><strong>{formatCurrency(overview.periodNetCashFlow)}</strong></Card>
      <Card><span>Savings contributions · selected period</span><strong>{formatCurrency(overview.periodSavingsContributions)}</strong></Card>
      <Card><span>Current cash balance · through today</span><strong>{formatCurrency(overview.currentCashBalance)}</strong></Card>
      <Card><span>Current allocated savings · through today</span><strong>{formatCurrency(overview.currentAllocatedSavings)}</strong></Card>
      <Card><span>Current available cash · through today</span><strong>{formatCurrency(overview.currentAvailableCash)}</strong></Card>
    </section>
    {!hasPeriodActivity && <p className="report-period" role="status">No recorded income, expenses, or savings contributions in this period. Current balances are shown separately.</p>}

    <div className="analytics-grid">
      <Card>
        <h2>Income, expenses and savings trend</h2>
        {monthly.some(row => Number(row.income) || Number(row.expenses) || Number(row.savingsContributions))
          ? <>
            <div className="analytics-chart"><ResponsiveContainer width="100%" height="100%">
              <ComposedChart data={monthly} margin={{ bottom: 8 }}>
                <CartesianGrid strokeDasharray="3 3" vertical={false} />
                <XAxis dataKey="month" />
                <YAxis />
                <Tooltip formatter={value => formatCurrency(Number(value))} />
                <Bar dataKey="income" fill="var(--positive)" name="Income" />
                <Bar dataKey="expenses" fill="var(--expense)" name="Expenses" />
                <Line dataKey="savingsContributions" stroke="var(--warning)" name="Savings contributions" />
              </ComposedChart>
            </ResponsiveContainer></div>
            <div className="analytics-table-scroll"><table className="analytics-data-table">
              <caption>Exact monthly totals for the selected period</caption>
              <thead><tr><th scope="col">Month</th><th scope="col">Income</th><th scope="col">Expenses</th><th scope="col">Net cash flow</th><th scope="col">Savings contributions</th></tr></thead>
              <tbody>{monthly.map(row => <tr key={row.month}>
                <th scope="row">{row.month}</th><td>{formatCurrency(row.income)}</td><td>{formatCurrency(row.expenses)}</td>
                <td>{formatCurrency(row.net)}</td><td>{formatCurrency(row.savingsContributions)}</td>
              </tr>)}</tbody>
            </table></div>
          </>
          : <EmptyState title="No monthly activity">Record income, expenses or savings contributions to populate this period’s trend.</EmptyState>}
      </Card>
      <Card>
        <h2>Spending by category</h2>
        {categories.length
          ? <>
            <div className="analytics-chart"><ResponsiveContainer width="100%" height="100%">
              <PieChart><Pie data={categories} dataKey="amount" nameKey="categoryName" innerRadius="55%" outerRadius="85%">
                {categories.map((category, index) => <Cell key={category.categoryId}
                  fill={['var(--positive)', 'var(--expense)', 'var(--warning)', 'var(--secondary)'][index % 4]} />)}
              </Pie>
                <Tooltip formatter={(value, name, item) => [`${formatCurrency(Number(value))} · ${percentage(item.payload.percentage)}`, name]} />
              </PieChart>
            </ResponsiveContainer></div>
            <div className="analytics-table-scroll"><table className="analytics-data-table">
              <caption>Category totals as a share of selected-period expenses</caption>
              <thead><tr><th scope="col">Category</th><th scope="col">Amount</th><th scope="col">Share</th></tr></thead>
              <tbody>{categories.map(row => <tr key={row.categoryId}>
                <th scope="row">{row.categoryName}</th><td>{formatCurrency(row.amount)}</td><td>{percentage(row.percentage)}</td>
              </tr>)}</tbody>
            </table></div>
          </>
          : <EmptyState title="No category spending">No recorded expense transactions in this period.</EmptyState>}
      </Card>
    </div>

    <div className="analytics-grid">
      <Card>
        <h2>Recorded income by source</h2>
        {overview.incomeBySource.length
          ? <div className="analytics-table-scroll"><table className="analytics-data-table">
            <caption>Actual income assigned to each source; expected income is not included</caption>
            <thead><tr><th scope="col">Source</th><th scope="col">Status</th><th scope="col">Actual income</th></tr></thead>
            <tbody>{overview.incomeBySource.map(source => <tr key={source.sourceId}>
              <th scope="row">{source.sourceName}</th><td>{source.active ? 'Active' : 'Inactive'}</td><td>{formatCurrency(source.amount)}</td>
            </tr>)}</tbody>
            <tfoot><tr><th scope="row" colSpan="2">Unassigned income</th><td>{formatCurrency(overview.unassignedIncome)}</td></tr></tfoot>
          </table></div>
          : <EmptyState title="No income sources configured">Source-linked actual income will appear here. Unassigned income remains in period totals.</EmptyState>}
      </Card>
      <Card>
        <h2>Budget utilization</h2>
        <p className="report-period">Each budget is assessed against its own configured limit and date window. Overall and category budgets are shown separately; overlapping limits are not added together.</p>
        {overview.budgetUtilization.length
          ? <div className="budget-utilization-list">{overview.budgetUtilization.map(budget => <div className="budget-utilization-item" key={budget.budgetId}>
            <div className="budget-utilization-heading"><strong>{budget.name}</strong><span>{budget.scope === 'OVERALL' ? 'Overall budget' : budget.categoryName} · {budget.status.toLowerCase()}</span></div>
            <div className="budget-utilization-values"><span>{formatCurrency(budget.spent)} of {formatCurrency(budget.limitAmount)}</span><strong className={budget.overspent ? 'tone-expense' : ''}>{percentage(budget.utilizationPercentage)}</strong></div>
            <progress max="100" value={Math.min(Number(budget.utilizationPercentage), 100)} aria-label={`${budget.name} utilization ${percentage(budget.utilizationPercentage)}`} />
            <small>{budget.overspent ? `Overspent by ${formatCurrency(budget.spent - budget.limitAmount)}` : `${formatCurrency(budget.remainingAmount)} remaining`} · Warning at {budget.warningPercentage}% · {budget.startDate} to {budget.endDate}</small>
          </div>)}</div>
          : <EmptyState title="No budgets in this period">Create a budget to track utilization. Analytics will not create or alter budgets.</EmptyState>}
      </Card>
    </div>

    <IncomeComparisonPanel selectedPeriod={period} />
    <Card>
      <h2>Current financial insights</h2>
      <p className="report-period">These personalized recommendations use current account conditions and month-to-date rules, not the selected reporting period.</p>
      <FinancialInsightsList items={insights} />
    </Card>
    <p className="report-period">Selected transaction and contribution period: {overview.from} to {overview.to}. Current balances are calculated through today and are independent of this filter.</p>
  </>
}
