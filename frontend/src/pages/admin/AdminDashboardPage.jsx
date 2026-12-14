import { Link } from 'react-router-dom'
import { ArrowRight, Users, Tags, HeartPulse } from 'lucide-react'
import { Card } from '../../components/common/Card'
import { AccountStatus, AdminRead, Heading, Metrics } from './AdminPanels'
import { getAdminDashboard, getAdminHealth } from '../../services/adminApi'

export default function AdminDashboardPage() {
  return <div className="admin-page">
    <Heading title="Platform overview">Monitor account activity and manage your platform.</Heading>
    <Metrics read={getAdminDashboard}/>
    <div className="admin-grid">
      <Card><h2>Quick management</h2>
        {[[Users, 'Manage users', 'Review roles and account access', 'users'], [Tags, 'Default categories', 'Organize shared income and expense categories', 'categories']].map(([Icon, label, detail, path]) =>
          <Link className="admin-action-row" key={path} to={'/admin/' + path}><Icon size={19}/><span><b>{label}</b><small>{detail}</small></span><ArrowRight size={16}/></Link>)}
      </Card><AccountStatus/>
    </div>
    <Card><div className="admin-panel-heading"><h2>System health</h2><Link to="/admin/health">View details</Link></div>
      <AdminRead read={getAdminHealth} label="application health">{data => <p className="admin-health"><HeartPulse size={18}/>Application status <strong>{data.status || 'Unavailable'}</strong></p>}</AdminRead>
    </Card>
  </div>
}
