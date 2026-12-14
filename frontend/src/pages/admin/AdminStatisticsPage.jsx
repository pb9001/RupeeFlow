import { Heading, Metrics, AccountStatus } from './AdminPanels'
import { getAdminStatistics } from '../../services/adminApi'

export default function AdminStatisticsPage() {
  return <div className="admin-page"><Heading title="Platform statistics">Current totals across all RupeeFlow accounts.</Heading>
    <Metrics read={getAdminStatistics}/><AccountStatus chart/>
  </div>
}
