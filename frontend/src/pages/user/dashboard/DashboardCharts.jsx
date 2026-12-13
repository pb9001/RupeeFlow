import { ResponsiveContainer, BarChart, Bar, XAxis, YAxis, CartesianGrid, Tooltip, PieChart, Pie } from 'recharts'
import { EmptyState } from '../../../components/common/EmptyState'
import { formatCurrency } from '../../../utils/format'

const shades = ['var(--positive)', 'var(--chart-blue)', 'var(--warning)', 'var(--chart-purple)', 'var(--expense)']
const tipStyle = { backgroundColor: 'var(--surface)', border: '1px solid var(--control-border)', borderRadius: 8, color: 'var(--text)' }
const shortMonth = month => new Intl.DateTimeFormat('en-IN', { month: 'short', timeZone: 'UTC' }).format(new Date(month + '-01T00:00:00Z'))
const axisAmount = new Intl.NumberFormat('en-IN', { notation: 'compact', maximumFractionDigits: 1 })

export function CashflowChart({ rows }) {
  if (!rows.some(row => row.income || row.expenses)) return <EmptyState title="No cash flow yet">Record an income or expense to see monthly totals.</EmptyState>
  return <><div className="chart-area" role="group" aria-label="Monthly income and expenses in INR">
    <ResponsiveContainer width="100%" height="100%"><BarChart data={rows} margin={{ left: -12, right: 6, top: 10 }}>
      <CartesianGrid stroke="var(--border)" vertical={false} strokeDasharray="3 4" />
      <XAxis dataKey="month" tickFormatter={shortMonth} tick={{ fill: 'var(--secondary)', fontSize: 11 }} axisLine={false} tickLine={false} minTickGap={12} />
      <YAxis tickFormatter={n => axisAmount.format(n)} tick={{ fill: 'var(--secondary)', fontSize: 11 }} axisLine={false} tickLine={false} />
      <Tooltip formatter={formatCurrency} contentStyle={tipStyle} cursor={{ fill: 'var(--border)' }} />
      <Bar dataKey="income" name="Income" fill="var(--positive)" radius={[4,4,0,0]} maxBarSize={18} isAnimationActive={false} />
      <Bar dataKey="expenses" name="Expenses" fill="var(--expense)" radius={[4,4,0,0]} maxBarSize={18} isAnimationActive={false} />
    </BarChart></ResponsiveContainer></div>
    <div className="chart-legend"><span><i />Income</span><span><i className="expense-dot" />Expenses</span></div>
    <details className="chart-details"><summary>Monthly figures</summary><table><thead><tr><th>Month</th><th>Income</th><th>Expenses</th></tr></thead>
      <tbody>{rows.map(r => <tr key={r.month}><th>{r.month}</th><td>{formatCurrency(r.income)}</td><td>{formatCurrency(r.expenses)}</td></tr>)}</tbody></table></details></>
}

export function SpendingChart({ rows }) {
  if (!rows.length) return <EmptyState title="No expenses this month">Recorded expenses will appear by category.</EmptyState>
  const data = rows.map((row, i) => ({ ...row, fill: shades[i % shades.length] }))
  return <><div className="chart-area donut" role="group" aria-label="Month-to-date expenses by category">
    <ResponsiveContainer width="100%" height="100%"><PieChart><Pie data={data} dataKey="amount" nameKey="categoryName" innerRadius="57%" outerRadius="88%" stroke="var(--surface)" isAnimationActive={false} />
      <Tooltip formatter={formatCurrency} contentStyle={tipStyle} itemStyle={{ color: 'var(--text)' }} /></PieChart></ResponsiveContainer></div>
    <ul className="spending-legend">{data.map(row => <li key={row.categoryId}><i style={{ background: row.fill }} />{row.categoryName}<b>{formatCurrency(row.amount)}</b></li>)}</ul></>
}
