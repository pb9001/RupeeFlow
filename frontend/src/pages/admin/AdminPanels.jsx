import { useOutletContext } from 'react-router-dom'
import { Users, Tags, Activity } from 'lucide-react'
import { PieChart, Pie, Cell, ResponsiveContainer } from 'recharts'
import { Card } from '../../components/common/Card'
import { ResourceView } from '../../components/common/ResourceView'
import { useResource } from '../../hooks/useResource'
import { getAdminUsers } from '../../services/adminApi'

export function AdminRead({ read, label, children }) {
  const { revision } = useOutletContext()
  const resource = useResource(read, revision)
  return <ResourceView resource={resource} label={label}>{children}</ResourceView>
}

export function Heading({ title, children, action }) {
  return <div className="admin-heading"><div><h1>{title}</h1><p>{children}</p></div>{action}</div>
}

export function Metrics({ read }) {
  return <AdminRead read={read} label="platform totals">{data => <section className="admin-summary" aria-label="Platform totals">
    {[[Users, 'Registered accounts', data.registeredUsers], [Tags, 'Default categories', data.defaultCategories],
      [Activity, 'Transactions recorded', data.transactions]].map(([Icon, label, value]) =>
      <Card key={label}><span><Icon size={18}/>{label}</span><strong>{value.toLocaleString('en-IN')}</strong></Card>)}
  </section>}</AdminRead>
}

export function AccountStatus({ chart = false }) {
  return <Card><h2>Account status</h2><AdminRead read={getAdminUsers} label="account status">{rows => {
    const counts = ['ACTIVE', 'INACTIVE'].map(status => ({
      name: status === 'ACTIVE' ? 'Active' : 'Inactive', value: rows.filter(row => row.status === status).length,
    }))
    return <div className="admin-distribution">{chart && rows.length > 0 && <div className="admin-chart" aria-hidden="true">
      <ResponsiveContainer width="100%" height="100%"><PieChart><Pie data={counts} dataKey="value" innerRadius="62%" outerRadius="94%" stroke="none" isAnimationActive={false}>
        <Cell fill="var(--positive)"/><Cell fill="var(--secondary)"/>
      </Pie></PieChart></ResponsiveContainer></div>}
      <dl className="admin-details">{counts.map(row => <div key={row.name}><dt>{row.name} accounts</dt><dd>{row.value.toLocaleString('en-IN')}</dd></div>)}</dl>
    </div>
  }}</AdminRead></Card>
}
