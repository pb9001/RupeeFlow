import { HeartPulse, RefreshCw } from 'lucide-react'
import { useResource } from '../../hooks/useResource'
import { ResourceView } from '../../components/common/ResourceView'
import { Button } from '../../components/common/Button'
import { Card } from '../../components/common/Card'
import { getAdminHealth } from '../../services/adminApi'
import { Heading } from './AdminPanels'

export default function AdminHealthPage() {
  const health = useResource(getAdminHealth)
  return <div className="admin-page"><Heading title="System health" action={<Button variant="secondary" disabled={health.loading} onClick={health.retry}><RefreshCw size={16}/>Refresh</Button>}>
    Check the latest application response.</Heading>
    <Card><h2>Application health</h2><ResourceView resource={health} label="application health">{data =>
      <><p className="admin-health"><HeartPulse size={22}/><strong>{data.status === 'UP' ? 'Operational' : data.status || 'Status unavailable'}</strong></p>
        <dl className="admin-details"><div><dt>Reported status</dt><dd>{data.status || 'Unavailable'}</dd></div>
          <div><dt>Last checked (server time)</dt><dd>{data.timestamp ? data.timestamp.replace('T', ' ').split('.')[0] : 'Unavailable'}</dd></div>
          <div><dt>Database connectivity</dt><dd>No check reported</dd></div></dl></>}
    </ResourceView></Card>
  </div>
}
