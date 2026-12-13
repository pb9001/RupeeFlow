import { ArrowDownLeft, ArrowUpRight, BriefcaseBusiness, CalendarDays, ShoppingBag, Wallet } from 'lucide-react'
import { formatCurrency } from '../../utils/format'
import { Card } from '../../components/common/Card'

// Illustrative daily spending, grouped into four weeks of April.
const weeks = [
  [430, 710, 540, 320, 760, 950, 600],
  [360, 700, 540, 850, 680, 1150, 800],
  [420, 640, 720, 380, 840, 1060, 750],
  [540, 820, 630, 960, 430, 1220, 780, 450, 710],
]
const expenses = weeks.flat().reduce((total, amount) => total + amount, 0)
const income = 65000
const openingBalance = 80000

function SpendingChart() {
  return <div className="spending-chart"><div className="demo-row"><b>Daily spending</b><small>April</small></div>
    <div className="chart-weeks" role="img" aria-label={`Daily spending in April ranges from ₹320 to ₹1,220. Total ${formatCurrency(expenses)}.`}>
      {weeks.map((days, week) => <div key={week} className="chart-group">
        <div className="bars">{days.map((amount, day) => <i key={day} style={{ height: `${amount / 13}%` }} />)}</div>
        <small>Week {week + 1}</small></div>)}
    </div>
  </div>
}

export function DashboardPreview() {
  return <Card className="dashboard-demo"><div className="demo-row demo-title"><span><Wallet size={16} /> Financial overview</span><small>Illustrative demo data</small></div>
    <div className="demo-inner"><div className="demo-row"><span>Total balance</span><small><CalendarDays size={13} /> April</small></div>
      <strong className="demo-balance">{formatCurrency(openingBalance + income - expenses)}</strong>
      <div className="demo-metrics">{[[ArrowDownLeft, 'Income', income], [ArrowUpRight, 'Expenses', expenses]].map(([Icon, label, amount]) =>
        <div key={label}><Icon size={18} /><div><small>{label}</small><b>{formatCurrency(amount)}</b></div></div>)}</div>
      <SpendingChart />
      <div className="demo-transactions"><b>Recent transactions</b>
        {[[ShoppingBag, 'Groceries', '30 Apr', -710], [BriefcaseBusiness, 'Salary', '29 Apr', income]].map(([Icon, name, date, amount]) =>
          <div className="transaction" key={name}><Icon size={16} /><div><b>{name}</b><small>{date}</small></div><strong className={amount > 0 ? 'credit' : ''}>{amount > 0 && '+'}{formatCurrency(amount)}</strong></div>)}
      </div>
    </div>
  </Card>
}
