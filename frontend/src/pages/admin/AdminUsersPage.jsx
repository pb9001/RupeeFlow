import { useEffect, useRef, useState } from 'react'
import { Search,Shield,UserRound } from 'lucide-react'
import toast from 'react-hot-toast'
import { Card } from '../../components/common/Card'
import { Button } from '../../components/common/Button'
import { Input } from '../../components/forms/Input'
import { Select } from '../../components/forms/Select'
import { Loader } from '../../components/common/Loader'
import { ErrorState } from '../../components/common/ErrorState'
import { EmptyState } from '../../components/common/EmptyState'
import { ConfirmDialog } from '../../components/common/ConfirmDialog'
import { getAdminUsers,setAdminUserStatus } from '../../services/adminApi'
import { useAuth } from '../../hooks/useAuth'

export default function AdminUsersPage(){
 const {user}=useAuth()
 const [rows,setRows]=useState(null),[error,setError]=useState(''),[attempt,setAttempt]=useState(0)
 const [search,setSearch]=useState(''),[status,setStatus]=useState(''),[role,setRole]=useState('')
 const [target,setTarget]=useState(null),[busy,setBusy]=useState(false),[pendingStatus,setPendingStatus]=useState('INACTIVE')
 const lock=useRef(false)
 useEffect(()=>{let live=true;getAdminUsers().then(r=>live&&setRows(r)).catch(f=>live&&setError(f.message));return()=>{live=false}},[attempt])
 const refresh=()=>{setRows(null);setError('');setAttempt(v=>v+1)}
 async function mutate(){if(!target||lock.current)return;if(target.id===user.id){setError('Your own administrator account cannot be changed here.');setTarget(null);return}lock.current=true;setBusy(true);setError('');try{await setAdminUserStatus(target.id,pendingStatus);toast.success(`Account ${pendingStatus.toLowerCase()}.`);setTarget(null);refresh()}catch(f){setError(f.message)}finally{lock.current=false;setBusy(false)}}
 const visible=(rows||[]).filter(r=>(r.fullName+' '+r.email).toLowerCase().includes(search.trim().toLowerCase())&&(!status||r.status===status)&&(!role||r.role===role))
 if(error&&!rows&&!target)return <ErrorState title="Could not load accounts" onRetry={refresh}>{error}</ErrorState>
 if(!rows&&!error)return <Card><Loader label="Loading accounts…"/></Card>
 return <div className="admin-page"><div className="admin-heading"><div><h1>Manage Users</h1><p>Review and activate or deactivate platform accounts.</p></div></div>
 <Card className="admin-toolbar"><div className="admin-search"><Input label="Search users" value={search} onChange={e=>setSearch(e.target.value)} placeholder="Name or email"/><Search size={17}/></div><Select label="Status" value={status} onChange={e=>setStatus(e.target.value)}><option value="">All statuses</option><option value="ACTIVE">Active</option><option value="INACTIVE">Inactive</option></Select><Select label="Role" value={role} onChange={e=>setRole(e.target.value)}><option value="">All roles</option><option value="USER">USER</option><option value="ADMIN">ADMIN</option></Select></Card>
 {visible.length?<><div className="admin-table-wrap"><table className="admin-table"><thead><tr><th>Account</th><th>Email</th><th>Role</th><th>Status</th><th><span className="sr-only">Actions</span></th></tr></thead><tbody>{visible.map(r=><tr key={r.id}><td><strong>{r.fullName}</strong></td><td>{r.email}</td><td><span className="admin-role">{r.role==='ADMIN'?<Shield size={14}/>:<UserRound size={14}/>} {r.role}</span></td><td><span className={`admin-status ${r.status==='ACTIVE'?'active':'inactive'}`}>{r.status}</span></td><td>{r.id!==user.id&&r.role==='USER'?<Button variant="secondary" onClick={()=>{setTarget(r);setPendingStatus(r.status==='ACTIVE'?'INACTIVE':'ACTIVE')}}>{r.status==='ACTIVE'?'Deactivate':'Activate'}</Button>:<small className="admin-protected">Protected</small>}</td></tr>)}</tbody></table></div><div className="admin-cards">{visible.map(r=><Card key={r.id}><h2>{r.fullName}</h2><p>{r.email}</p><div className="admin-card-meta"><span>{r.role}</span><span className={`admin-status ${r.status==='ACTIVE'?'active':'inactive'}`}>{r.status}</span></div>{r.id!==user.id&&r.role==='USER'&&<Button variant="secondary" onClick={()=>{setTarget(r);setPendingStatus(r.status==='ACTIVE'?'INACTIVE':'ACTIVE')}}>{r.status==='ACTIVE'?'Deactivate':'Activate'}</Button>}</Card>)}</div></>:<Card><EmptyState title="No accounts found">Try changing the search or filters.</EmptyState></Card>}
 {error&&<p className="form-alert" role="alert">{error}</p>}
 {target&&<ConfirmDialog open title={`${pendingStatus==='ACTIVE'?'Activate':'Deactivate'} account?`} confirmLabel={busy?'Saving…':pendingStatus==='ACTIVE'?'Activate':'Deactivate'} onCancel={()=>{if(!busy)setTarget(null)}} onConfirm={mutate}>{pendingStatus==='INACTIVE'?'Deactivating':'Activating'} <strong>{target.fullName}</strong>? This changes account status only. Individual financial records remain untouched.</ConfirmDialog>}
 </div>
}
