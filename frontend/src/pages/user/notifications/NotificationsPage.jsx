import { useEffect,useState } from 'react'
import { Bell,Check } from 'lucide-react'
import toast from 'react-hot-toast'
import { Button } from '../../../components/common/Button'
import { Card } from '../../../components/common/Card'
import { Loader } from '../../../components/common/Loader'
import { EmptyState } from '../../../components/common/EmptyState'
import { ErrorState } from '../../../components/common/ErrorState'
import { getNotifications,markRead,markAllRead } from '../../../services/notificationApi'
import { formatDate } from '../../../utils/format'
import '../../../styles/finance-pages.css'

export default function NotificationsPage(){
 const [rows,setRows]=useState(null),[error,setError]=useState(''),[attempt,setAttempt]=useState(0),[filter,setFilter]=useState('ALL'),[busy,setBusy]=useState(false)
 useEffect(()=>{const c=new AbortController();getNotifications(c.signal).then(r=>!c.signal.aborted&&setRows(r)).catch(e=>!c.signal.aborted&&setError(e.message));return()=>c.abort()},[attempt])
 const refresh=()=>{setRows(null);setError('');setAttempt(v=>v+1)}
 async function read(id){if(busy)return;setBusy(true);try{await (id?markRead(id):markAllRead());toast.success(id?'Notification marked as read.':'All notifications marked as read.');refresh()}catch(e){setError(e.message)}finally{setBusy(false)}}
 const visible=rows?.filter(r=>filter==='ALL'||(filter==='UNREAD'?!r.read:r.read)||(filter===r.type))||[]
 return <div className="finance-page"><div className="finance-header"><div><h1>Notifications</h1><p>Review budgets, bills and system updates.</p></div><Button variant="secondary" disabled={busy||!rows?.some(r=>!r.read)} onClick={()=>read(null)}>Mark all read</Button></div>
 <div className="notification-filters"><Button variant={filter==='ALL'?'primary':'secondary'} onClick={()=>setFilter('ALL')}>All</Button><Button variant={filter==='UNREAD'?'primary':'secondary'} onClick={()=>setFilter('UNREAD')}>Unread</Button>{['BUDGET','BILL','SAVINGS','SYSTEM'].map(t=><Button key={t} variant={filter===t?'primary':'secondary'} onClick={()=>setFilter(t)}>{t}</Button>)}</div>
 {!rows?error?<ErrorState title="Could not load notifications" onRetry={refresh}>{error}</ErrorState>:<Card><Loader label="Loading notifications…"/></Card>:visible.length?<div className="notification-list">{visible.map(n=><Card key={n.id} className={n.read?'notification read':'notification'}><span className="finance-icon"><Bell size={18}/></span><div><h2>{n.title}</h2><p>{n.message}</p><small>{formatDate(n.createdAt)} · {n.type}</small></div>{!n.read&&<Button variant="quiet" disabled={busy} onClick={()=>read(n.id)}><Check size={14}/>Mark read</Button>}</Card>)}</div>:<Card><EmptyState title="No notifications">There are no notifications matching this filter.</EmptyState></Card>}
 </div>
}
