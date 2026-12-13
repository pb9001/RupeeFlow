import { useEffect,useState } from 'react'
import { Plus,CalendarDays,Check } from 'lucide-react'
import toast from 'react-hot-toast'
import { Button } from '../../../components/common/Button'
import { Card } from '../../../components/common/Card'
import { Modal } from '../../../components/common/Modal'
import { ConfirmDialog } from '../../../components/common/ConfirmDialog'
import { EmptyState } from '../../../components/common/EmptyState'
import { ErrorState } from '../../../components/common/ErrorState'
import { Loader } from '../../../components/common/Loader'
import { Input } from '../../../components/forms/Input'
import { Select } from '../../../components/forms/Select'
import { getBills,createBill,updateBill,deactivateBill,payBill } from '../../../services/billApi'
import { getCategories } from '../../../services/categoryApi'
import { formatCurrency,formatDate } from '../../../utils/format'
import { todayInIndia } from '../../../utils/indiaDate'
import '../../../styles/finance-pages.css'

export default function BillsPage(){
 const [rows,setRows]=useState(null),[categories,setCategories]=useState([]),[error,setError]=useState(''),[attempt,setAttempt]=useState(0),[modal,setModal]=useState(null),[deleting,setDeleting]=useState(null),[busy,setBusy]=useState(false)
 useEffect(()=>{const c=new AbortController();Promise.all([getBills(c.signal),getCategories(c.signal)]).then(([r,k])=>{if(!c.signal.aborted){setRows(r);setCategories(k)}}).catch(e=>!c.signal.aborted&&setError(e.message));return()=>c.abort()},[attempt])
 const refresh=()=>{setRows(null);setError('');setAttempt(v=>v+1)}
 async function save(e){e.preventDefault();if(busy)return;setBusy(true);try{const f={name:e.target.name.value.trim(),categoryId:Number(e.target.categoryId.value),amount:Number(e.target.amount.value),frequency:e.target.frequency.value,nextDueDate:e.target.nextDueDate.value,reminderDays:Number(e.target.reminderDays.value),active:true};modal.id?await updateBill(modal.id,f):await createBill(f);toast.success('Bill saved.');setModal(null);refresh()}catch(f){setError(f.message)}finally{setBusy(false)}}
 async function pay(b){if(busy)return;setBusy(true);try{await payBill(b.id,{dueDate:b.nextDueDate});toast.success('Bill payment recorded. Exactly one expense transaction was created.');refresh()}catch(f){setError(f.message)}finally{setBusy(false)}}
 async function remove(){if(busy)return;setBusy(true);try{await deactivateBill(deleting.id);toast.success('Bill deactivated.');setDeleting(null);refresh()}catch(f){setError(f.message)}finally{setBusy(false)}}
 const active=rows?.filter(r=>r.active)||[]
 return <div className="finance-page"><div className="finance-header"><div><h1>Recurring Bills</h1><p>Track due dates and recurring payments.</p></div><Button onClick={()=>setModal({})}><Plus size={16}/>Add Bill</Button></div>
 {!rows?error?<ErrorState title="Could not load bills" onRetry={refresh}>{error}</ErrorState>:<Card><Loader label="Loading bills…"/></Card>:<>
 <section className="finance-summary"><Card><span>Active bills</span><strong>{active.length}</strong></Card><Card><span>Monthly-style obligations</span><strong>{formatCurrency(active.filter(r=>r.frequency==='MONTHLY').reduce((n,r)=>n+Number(r.amount),0))}</strong></Card><Card><span>Upcoming listed</span><strong>{active.length}</strong></Card></section>
 {rows.length?<div className="finance-grid">{rows.map(b=><Card key={b.id} className="finance-card"><div className="finance-card-top"><span className="finance-icon"><CalendarDays size={20}/></span><span>{b.active?'Active':'Inactive'}</span></div><h2>{b.name}</h2><p>{b.frequency} · Reminder {b.reminderDays} days before</p><strong>{formatCurrency(b.amount)}</strong><small>Next due {formatDate(b.nextDueDate)}</small><div className="finance-actions"><Button variant="quiet" disabled={!b.active} onClick={()=>pay(b)}><Check size={14}/>Mark paid</Button><Button variant="quiet" onClick={()=>setModal(b)}>Edit</Button><Button variant="quiet" disabled={!b.active} onClick={()=>setDeleting(b)}>Deactivate</Button></div></Card>)}</div>:<Card><EmptyState title="No recurring bills yet">Add a bill to track due dates.</EmptyState></Card>}</>}
 {modal&&<Modal open title={modal.id?'Edit bill':'Add bill'} onClose={()=>setModal(null)}><form className="finance-form" onSubmit={save}><fieldset disabled={busy}><Input label="Bill name" name="name" defaultValue={modal.name||''} maxLength={100} required/><Select label="Expense category" name="categoryId" defaultValue={modal.categoryId||''} required><option value="">Choose category</option>{categories.filter(c=>c.active&&c.type==='EXPENSE').map(c=><option key={c.id} value={c.id}>{c.name}</option>)}</Select><div className="finance-form-grid"><Input label="Amount (₹)" name="amount" type="number" min="0.01" step="0.01" defaultValue={modal.amount||''} required/><Select label="Frequency" name="frequency" defaultValue={modal.frequency||'MONTHLY'}><option value="WEEKLY">Weekly</option><option value="MONTHLY">Monthly</option><option value="QUARTERLY">Quarterly</option><option value="YEARLY">Yearly</option></Select></div><div className="finance-form-grid"><Input label="Next due date" name="nextDueDate" type="date" defaultValue={modal.nextDueDate||todayInIndia()} required/><Input label="Reminder days" name="reminderDays" type="number" min="0" defaultValue={modal.reminderDays||0} required/></div></fieldset>{error&&<p className="form-alert" role="alert">{error}</p>}<Button type="submit" disabled={busy}>Save bill</Button></form></Modal>}
 {deleting&&<ConfirmDialog open title="Deactivate bill?" onCancel={()=>setDeleting(null)} onConfirm={remove} confirmLabel="Deactivate">Deactivate <strong>{deleting.name}</strong>? Existing payment transactions remain unchanged.</ConfirmDialog>}
 </div>
}
