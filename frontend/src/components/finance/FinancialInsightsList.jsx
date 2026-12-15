import { Link } from 'react-router-dom'
import { EmptyState } from '../common/EmptyState'

export function FinancialInsightsList({ items }) {
  if (!items.length) return <EmptyState title="No action-specific insights">
    Insights appear when recorded income, spending, budgets, or upcoming bills indicate something to review.
  </EmptyState>

  return <ul className="financial-insight-list">{items.map(item=><li className={`financial-insight financial-insight-${item.severity.toLowerCase()}`} key={item.id}>
    <div><strong>{item.title}</strong><p>{item.message}</p><small>{item.period}</small></div>
    <Link to={item.href}>Review</Link>
  </li>)}</ul>
}
