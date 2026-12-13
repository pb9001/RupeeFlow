import { useEffect,useState } from 'react'
import { Users,Tags,Activity } from 'lucide-react'
import { Card } from '../../components/common/Card'
import { Loader } from '../../components/common/Loader'
import { ErrorState } from '../../components/common/ErrorState'
import { getAdminStatistics } from '../../services/adminApi'
import { getAdminUsers } from '../../services/adminApi'

export default function AdminStatisticsPage(){
 const [data,setData]=useState(null),[users,setUsers]=useState(null),[error,setError]=useState(''),[attempt,setAttempt]=useState(0)
 useEffect(()=>{let live=true;Promise.all([getAdminStatistics(),getAdminUsers()]).then(([statistics,accounts])=>{if(live){setData(statistics);setUsers(accounts)}}).catch(f=>live&&setError(f.message));return()=>{live=false}},[attempt])
 if(error)return <ErrorState title="Could not load platform statistics" onRetry={()=>setAttempt(v=>v+1)}>{error}</ErrorState>
 if(!data||!users)return <Card><Loader label="Loading platform statistics…"/></Card>
 const active=users.filter(u=>u.status==='ACTIVE').length,inactive=users.filter(u=>u.status==='INACTIVE').length
 return <div className="admin-page"><div className="admin-heading"><div><h1>Platform Statistics</h1><p>Aggregate platform data exposed by the administration API.</p></div></div>
 <section className="admin-summary"><Card><span>Registered users</span><strong>{data.registeredUsers}</strong><small><Users size={14}/> Complete account count</small></Card><Card><span>Transactions</span><strong>{data.transactions}</strong><small><Activity size={14}/> Aggregate transaction count</small></Card><Card><span>Default categories</span><strong>{data.defaultCategories}</strong><small><Tags size={14}/> Active system categories</small></Card></section>
 <div className="admin-grid"><Card><h2>Account status distribution</h2><div className="admin-stat-list"><div><span>Active accounts</span><strong>{active}</strong></div><div><span>Inactive accounts</span><strong>{inactive}</strong></div></div><p>Derived only from the complete authorized user list.</p></Card><Card><h2>Metric scope</h2><p>No historical series or individual financial records are exposed. Values reflect the backend's current aggregate counts.</p></Card></div></div>
}
