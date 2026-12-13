import { useEffect, useState } from 'react'
import { Users,Tags,Activity,ArrowRight } from 'lucide-react'
import { Link } from 'react-router-dom'
import { Card } from '../../components/common/Card'
import { Loader } from '../../components/common/Loader'
import { ErrorState } from '../../components/common/ErrorState'
import { getAdminDashboard,getAdminHealth } from '../../services/adminApi'

export default function AdminDashboardPage() {
  const [data,setData]=useState(null),[health,setHealth]=useState(null),[error,setError]=useState(''),[attempt,setAttempt]=useState(0)
  useEffect(()=>{let live=true;Promise.all([getAdminDashboard(),getAdminHealth()]).then(([platform,system])=>{if(live){setData(platform);setHealth(system)}}).catch(failure=>live&&setError(failure.message));return()=>{live=false}},[attempt])
  if(error)return <ErrorState title="Could not load administration overview" onRetry={()=>setAttempt(v=>v+1)}>{error}</ErrorState>
  if(!data)return <Card><Loader label="Loading administration overview…"/></Card>
  return <div className="admin-page"><div className="admin-heading"><div><h1>Administration</h1><p>Platform account and configuration overview.</p></div></div>
    <section className="admin-summary"><Card><span>Registered accounts</span><strong>{data.registeredUsers}</strong><small><Users size={14}/> Complete account count</small></Card><Card><span>Default categories</span><strong>{data.defaultCategories}</strong><small><Tags size={14}/> Active system categories</small></Card><Card><span>Transactions recorded</span><strong>{data.transactions}</strong><small><Activity size={14}/> Aggregate platform count</small></Card></section>
    <div className="admin-grid"><Card><div className="admin-panel-heading"><h2>User management</h2><Users size={18}/></div><p>Review account roles and activate or deactivate accounts.</p><Link className="admin-link" to="/admin/users">Manage users <ArrowRight size={14}/></Link></Card><Card><div className="admin-panel-heading"><h2>Default categories</h2><Tags size={18}/></div><p>Manage categories shared with USER accounts.</p><Link className="admin-link" to="/admin/categories">Manage categories <ArrowRight size={14}/></Link></Card><Card><div className="admin-panel-heading"><h2>System health</h2><Activity size={18}/></div><p>{health?.status==='UP'?'Application reports UP.':'Health status unavailable.'}</p><Link className="admin-link" to="/admin/health">View health <ArrowRight size={14}/></Link></Card></div>
  </div>
}
