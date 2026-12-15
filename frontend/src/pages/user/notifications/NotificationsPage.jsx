import { useState } from 'react'
import { Link } from 'react-router-dom'
import { Bell,Check } from 'lucide-react'
import toast from 'react-hot-toast'
import { Button } from '../../../components/common/Button'
import { Card } from '../../../components/common/Card'
import { Loader } from '../../../components/common/Loader'
import { EmptyState } from '../../../components/common/EmptyState'
import { ErrorState } from '../../../components/common/ErrorState'
import { markRead,markAllRead } from '../../../services/notificationApi'
import { formatDate } from '../../../utils/format'
import '../../../styles/finance-pages.css'

import { useNotifications } from '../../../hooks/useNotifications'

export default function NotificationsPage(){
 const notifications=useNotifications()
 const rows=notifications.data
 const [error,setError]=useState(''),[filter,setFilter]=useState('ALL'),[busy,setBusy]=useState(false)
 async function read(id){if(busy)return;setBusy(true);setError('');try{await (id?markRead(id):markAllRead());toast.success(id?'Notification marked as read.':'All notifications marked as read.')}catch(e){setError(e.message)}finally{setBusy(false)}}
 const visible=rows?.filter(r=>filter==='ALL'||(filter==='UNREAD'?!r.read:filter===r.type))||[]
 return <div className="finance-page"><div className="finance-header"><div><h1>Notifications</h1><p>Review budgets, bills and system updates.</p></div><Button variant="secondary" disabled={busy||!rows?.some(r=>!r.read)} onClick={()=>read(null)}>Mark all read</Button></div>
 <div className="notification-filters"><Button variant={filter==='ALL'?'primary':'secondary'} onClick={()=>setFilter('ALL')}>All</Button><Button variant={filter==='UNREAD'?'primary':'secondary'} onClick={()=>setFilter('UNREAD')}>Unread</Button>{['BUDGET','BILL','SAVINGS','SYSTEM'].map(t=><Button key={t} variant={filter===t?'primary':'secondary'} onClick={()=>setFilter(t)}>{t}</Button>)}</div>
 {error&&<p role="alert">{error}</p>}
 {!rows?notifications.error?<ErrorState title="Could not load notifications" onRetry={notifications.retry}>{notifications.error.message}</ErrorState>:<Card><Loader label="Loading notifications…"/></Card>:visible.length?<div className="notification-list">{visible.map(n=><Card key={n.id} className={n.read?'notification read':'notification'}><span className="finance-icon"><Bell size={18}/></span><div><h2>{n.link?<Link to={n.link}>{n.title}</Link>:n.title}</h2><p>{n.message}</p><small>{formatDate(n.createdAt)} · {n.type}</small></div>{!n.read&&<Button variant="quiet" disabled={busy} onClick={()=>read(n.id)}><Check size={14}/>Mark read</Button>}</Card>)}</div>:<Card><EmptyState title="No notifications">There are no notifications matching this filter.</EmptyState></Card>}
 </div>
}
