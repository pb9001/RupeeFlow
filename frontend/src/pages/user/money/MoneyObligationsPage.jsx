import { useMemo, useState } from 'react'
import { useSearchParams } from 'react-router-dom'
import { ArrowDownLeft, ArrowUpRight, Check, Plus, RotateCcw } from 'lucide-react'
import toast from 'react-hot-toast'
import { useResource } from '../../../hooks/useResource'
import { Button } from '../../../components/common/Button'
import { Card } from '../../../components/common/Card'
import { EmptyState } from '../../../components/common/EmptyState'
import { Loader } from '../../../components/common/Loader'
import { Input } from '../../../components/forms/Input'
import { Select } from '../../../components/forms/Select'
import { formatCurrency, formatDate } from '../../../utils/format'
import { todayInIndia } from '../../../utils/indiaDate'
import { createMoneyObligation, getMoneyObligations, settleMoneyObligation, updateMoneyObligation } from '../../../services/moneyObligationApi'
import '../../../styles/finance-pages.css'

 const blank = () => ({kind:'BORROWED',personName:'',amount:'',eventDate:todayInIndia(),dueDate:'',note:''})
function stateLabel(row){return row.status==='SETTLED'?(row.kind==='BORROWED'?'Repaid':'Received'):row.overdue?'Overdue':row.reminderActive?'Due soon':'Pending'}

export default function MoneyObligationsPage(){
 const [searchParams]=useSearchParams(); const resource=useResource(getMoneyObligations); const [fields,setFields]=useState(()=>({...blank(),kind:searchParams.get('kind')==='LENT'?'LENT':'BORROWED'})); const [editing,setEditing]=useState(null); const [busy,setBusy]=useState(false); const [error,setError]=useState('')
 const groups=useMemo(()=>{const rows=resource.data||[];return {BORROWED:rows.filter(x=>x.kind==='BORROWED'),LENT:rows.filter(x=>x.kind==='LENT')}},[resource.data])
 function change(name,value){setFields(old=>({...old,[name]:value}))}
 function edit(row){setEditing(row.id);setFields({kind:row.kind,personName:row.personName,amount:String(row.amount),eventDate:row.eventDate,dueDate:row.dueDate,note:row.note||''});setError('')}
 function cancel(){setEditing(null);setFields(blank());setError('')}
 async function submit(event){event.preventDefault();setError('');if(!fields.dueDate){setError('Choose the repayment or expected return date.');return}setBusy(true);try{const data={...fields,amount:Number(fields.amount)};if(editing)await updateMoneyObligation(editing,data);else await createMoneyObligation(data);cancel();resource.retry();toast.success(editing?'Record updated.':'Record saved.')}catch(e){setError(e.message)}finally{setBusy(false)}}
 async function settle(row){setBusy(true);try{await settleMoneyObligation(row.id);resource.retry();toast.success(row.kind==='BORROWED'?'Marked as repaid.':'Marked as received.')}catch(e){setError(e.message)}finally{setBusy(false)}}
 function list(kind){const title=kind==='BORROWED'?'Borrowed money':'Lent money';const label=kind==='BORROWED'?'Borrowed from':'Lent to';const rows=groups[kind];return <Card className="money-list-card"><header className="money-section-heading"><div><h2>{title}</h2><p>{kind==='BORROWED'?'Money you need to repay':'Money you expect to receive back'}</p></div><span className={`money-section-icon ${kind.toLowerCase()}`}>{kind==='BORROWED'?<ArrowDownLeft size={19}/>:<ArrowUpRight size={19}/>}</span></header>
 {rows.length?<ul className="money-record-list">{rows.map(row=><li key={row.id} className="money-record"><div className="money-record-top"><div><strong>{label} {row.personName}</strong><span>{formatCurrency(row.amount)}</span></div><span className={`money-status ${stateLabel(row).toLowerCase().replace(' ','-')}`}>{stateLabel(row)}</span></div><p>{kind==='BORROWED'?'Borrowed':'Lent'} {formatDate(row.eventDate)} · {kind==='BORROWED'?'Repay by':'Expected back'} {formatDate(row.dueDate)}</p>{row.note&&<small>{row.note}</small>}{row.status==='PENDING'&&<div className="money-actions"><Button variant="quiet" disabled={busy} onClick={()=>edit(row)}>Edit</Button><Button variant="secondary" disabled={busy} onClick={()=>settle(row)}><Check size={15}/>{kind==='BORROWED'?'Mark as Repaid':'Mark as Received'}</Button></div>}</li>)}</ul>:<EmptyState title={kind==='BORROWED'?'Nothing to repay':'Nothing lent out'}>{kind==='BORROWED'?'Record money you borrowed so its due date stays visible.':'Record money you lent and when you expect it back.'}</EmptyState>}</Card>}
 return <div className="money-page"><header className="finance-header"><div><p className="eyebrow">Personal finance</p><h1>Borrowed & lent</h1><p>Keep track of money owed to you and money you need to repay.</p></div></header>
 <Card className="money-form-card"><h2>{editing?'Update record':'Add a record'}</h2><p>These records stay separate from income and expense totals.</p><form className="money-form" onSubmit={submit}><Select label="Record type" value={fields.kind} onChange={e=>change('kind',e.target.value)}><option value="BORROWED">Borrowed money</option><option value="LENT">Lent money</option></Select><Input label={fields.kind==='BORROWED'?'Borrowed from':'Lent to'} value={fields.personName} onChange={e=>change('personName',e.target.value)} maxLength={100} required/><Input label="Amount (₹)" type="number" min="0.01" step="0.01" value={fields.amount} onChange={e=>change('amount',e.target.value)} required/><Input label={fields.kind==='BORROWED'?'Borrowed date':'Lent date'} type="date" max={todayInIndia()} value={fields.eventDate} onChange={e=>change('eventDate',e.target.value)} required/><Input label={fields.kind==='BORROWED'?'Repay by':'Expected back'} type="date" value={fields.dueDate} onChange={e=>change('dueDate',e.target.value)} required/><Input label="Note (optional)" value={fields.note} onChange={e=>change('note',e.target.value)} maxLength={500}/>{error&&<p role="alert" className="form-alert">{error}</p>}<div className="money-form-actions"><Button type="submit" disabled={busy}>{busy?<Loader label="Saving…"/>:<>{editing?<RotateCcw size={15}/>:<Plus size={15}/>} {editing?'Save changes':'Save record'}</>}</Button>{editing&&<Button type="button" variant="quiet" onClick={cancel}>Cancel</Button>}</div></form></Card>
 {resource.loading?<Card><Loader label="Loading records…"/></Card>:resource.error?<Card><p role="alert">Could not load Borrowed & Lent records. <Button variant="quiet" onClick={resource.retry}>Retry</Button></p></Card>:<div className="money-columns">{list('BORROWED')}{list('LENT')}</div>}</div>
}
