import { useEffect,useState } from 'react'
import { RefreshCw,HeartPulse } from 'lucide-react'
import { Card } from '../../components/common/Card'
import { Button } from '../../components/common/Button'
import { Loader } from '../../components/common/Loader'
import { ErrorState } from '../../components/common/ErrorState'
import { getAdminHealth } from '../../services/adminApi'

export default function AdminHealthPage(){
 const [data,setData]=useState(null),[error,setError]=useState(''),[attempt,setAttempt]=useState(0),[checked,setChecked]=useState(null)
 useEffect(()=>{let live=true;getAdminHealth().then(r=>{if(live){setData(r);setChecked(new Date())}}).catch(f=>live&&setError(f.message));return()=>{live=false}},[attempt])
 function refresh(){setData(null);setError('');setAttempt(v=>v+1)}
 if(error)return <Card><ErrorState title="System health unavailable" onRetry={refresh}>{error}</ErrorState></Card>
 if(!data)return <Card><Loader label="Checking system health…"/></Card>
 const healthy=data.status==='UP'
 return <div className="admin-page"><div className="admin-heading"><div><h1>System Health</h1><p>Application health reported through the authorized administration API.</p></div><Button onClick={refresh} variant="secondary"><RefreshCw size={15}/>Refresh</Button></div>
 <Card className="admin-health-card"><span className={`health-indicator ${healthy?'healthy':'unknown'}`}><HeartPulse size={22}/></span><div><h2>{healthy?'Healthy':'Unknown'}</h2><p>Application status: {data.status||'Unavailable'}</p><small>Database field: {data.database||'Not exposed'} · API timestamp: {data.timestamp||'Not provided'}</small></div></Card><Card><h2>Health scope</h2><p>A successful health response confirms the admin API returned its reported status. It does not prove database connectivity, because this backend health payload does not expose a separate database check.</p>{checked&&<p>Last frontend refresh: {checked.toLocaleString('en-IN')}</p>}</Card></div>
}
