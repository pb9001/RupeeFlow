import { useEffect, useState } from 'react'
import { Plus, Wallet } from 'lucide-react'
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
import { getBudgets, createBudget, updateBudget, deleteBudget } from '../../../services/budgetApi'
import { getCategories } from '../../../services/categoryApi'
import { formatCurrency, formatDate } from '../../../utils/format'
import { todayInIndia } from '../../../utils/indiaDate'
import '../../../styles/finance-pages.css'

export default function BudgetsPage() {
  const [rows,setRows]=useState(null), [error,setError]=useState(''), [attempt,setAttempt]=useState(0)
  const [categories,setCategories]=useState([])
  const [modal,setModal]=useState(null), [deleting,setDeleting]=useState(null), [busy,setBusy]=useState(false)
  const [fields,setFields]=useState({})
  useEffect(()=>{const c=new AbortController();getBudgets(c.signal).then(r=>!c.signal.aborted&&setRows(r)).catch(e=>!c.signal.aborted&&setError(e.message));getCategories(c.signal).then(r=>!c.signal.aborted&&setCategories(r)).catch(()=>{});return()=>c.abort()},[attempt])
  const refresh=()=>{setRows(null);setError('');setAttempt(v=>v+1)}
  function open(row=null){setFields(row?{name:row.name,limitAmount:row.limitAmount,startDate:row.startDate,endDate:row.endDate,categoryId:row.categoryId||'',warningPercentage:row.warningPercentage}:{});setModal(row||{})}
  async function submit(e){e.preventDefault();if(busy)return;setBusy(true);setFields({});try{const payload={name:e.target.name.value.trim(),limitAmount:Number(e.target.limitAmount.value),startDate:e.target.startDate.value,endDate:e.target.endDate.value,categoryId:e.target.categoryId.value?Number(e.target.categoryId.value):null,warningPercentage:Number(e.target.warningPercentage.value)};modal.id?await updateBudget(modal.id,payload):await createBudget(payload);toast.success(modal.id?'Budget updated.':'Budget created.');setModal(null);refresh()}catch(f){setError(f.message);setFields(f.fieldErrors||{})}finally{setBusy(false)}}
  async function remove(){if(busy)return;setBusy(true);try{await deleteBudget(deleting.id);toast.success('Budget deleted.');setDeleting(null);refresh()}catch(f){setError(f.message)}finally{setBusy(false)}}
  const today=todayInIndia()
  const active=rows?.filter(r=>r.startDate<=today&&today<=r.endDate)||[]
  const upcoming=rows?.filter(r=>r.startDate>today)||[]
  const expired=rows?.filter(r=>r.endDate<today)||[]
  const reachesWarning=r=>Number(r.spent)*100>=Number(r.limitAmount)*Number(r.warningPercentage)
  const thresholdCount=active.filter(r=>r.remaining>=0&&reachesWarning(r)).length
  const overspentCount=(rows||[]).filter(r=>r.remaining<0).length
  const groups=[
    {key:'active',title:'Active budgets',items:active,empty:'No budgets apply today.'},
    {key:'upcoming',title:'Upcoming budgets',items:upcoming,empty:'No budgets are scheduled to start later.'},
    {key:'expired',title:'Expired budgets',items:expired,empty:'No budgets have ended yet.'},
  ]
  function budgetCard(r,state){
    const pct=Math.max(0,Number(r.usagePercent))
    const overspent=r.remaining<0
    const warning=state==='active'&&!overspent&&reachesWarning(r)
    const exhausted=state==='active'&&!overspent&&r.remaining===0
    const status=state==='upcoming'?'Upcoming':state==='expired'?(overspent?'Expired · overspent':'Expired'):overspent?'Overspent':exhausted?'Limit reached':warning?'Warning threshold reached':'On track'
    const category=categories.find(c=>String(c.id)===String(r.categoryId))
    const scope=r.categoryId==null?'Overall budget':`Category budget${category?` · ${category.name}`:''}`
    const remainingLabel=overspent?`${formatCurrency(Math.abs(r.remaining))} overspent`:`${formatCurrency(r.remaining)} remaining`
    return <Card key={r.id} className="finance-card"><div className="finance-card-top"><span className="finance-icon"><Wallet size={20}/></span><span className={overspent?'tone-expense':warning||exhausted?'tone-warning':''}>{status}</span></div>
      <h2>{r.name}</h2><p>{scope} · {formatDate(r.startDate)}–{formatDate(r.endDate)}</p>
      <strong className={overspent?'negative':''}>{formatCurrency(r.spent)} of {formatCurrency(r.limitAmount)}</strong>
      <progress value={Math.min(100,pct)} max="100" aria-label={`${r.name} utilization`}/>
      <small>{pct}% used · {remainingLabel}</small>
      <small>Configured warning threshold: {r.warningPercentage}%</small>
      <div className="finance-actions"><Button variant="quiet" onClick={()=>open(r)}>Edit</Button><Button variant="quiet" onClick={()=>setDeleting(r)}>Delete</Button></div>
    </Card>
  }
  return <div className="finance-page"><div className="finance-header"><div><h1>Budgets</h1><p>Plan limits and monitor spending.</p></div><Button onClick={()=>open()}><Plus size={16}/>Add Budget</Button></div>
  {!rows?error?<ErrorState title="Could not load budgets" onRetry={refresh}>{error}</ErrorState>:<Card><Loader label="Loading budgets…"/></Card>:<>
  <section className="finance-summary"><Card><span>Active budgets</span><strong>{active.length}</strong></Card><Card><span>Upcoming budgets</span><strong>{upcoming.length}</strong></Card><Card><span>At warning threshold</span><strong className={thresholdCount?'tone-warning':''}>{thresholdCount}</strong></Card><Card><span>Overspent budgets</span><strong className={overspentCount?'negative':''}>{overspentCount}</strong></Card></section>
  {rows.length?<div className="budget-groups">{groups.map(group=><section className="budget-group" key={group.key} aria-labelledby={`budget-${group.key}`}>
    <div className="panel-heading"><h2 id={`budget-${group.key}`}>{group.title} <small>({group.items.length})</small></h2></div>
    {group.items.length?<div className="finance-grid">{group.items.map(row=>budgetCard(row,group.key))}</div>:<p className="budget-group-empty">{group.empty}</p>}
  </section>)}</div>:<Card><EmptyState title="No budgets yet">Create an overall budget for all expense categories or a category budget for a specific expense type. Overlapping overall and category limits are not added together.</EmptyState></Card>}</>}
  {modal&&<Modal open title={modal.id?'Edit budget':'Add budget'} onClose={()=>setModal(null)}><form className="finance-form" onSubmit={submit}><fieldset disabled={busy}>
  <Input label="Budget name" name="name" defaultValue={fields.name||''} maxLength={100} required error={fields.name}/>
  <Input label="Limit amount (₹)" name="limitAmount" type="number" min="0.01" step="0.01" defaultValue={fields.limitAmount||''} required error={fields.limitAmount}/>
  <Select label="Budget scope" name="categoryId" defaultValue={fields.categoryId||''}><option value="">Overall budget</option>{categories.filter(c=>c.active&&c.type==='EXPENSE').map(c=><option key={c.id} value={c.id}>{c.name}</option>)}</Select>
  <div className="finance-form-grid"><Input label="Start date" name="startDate" type="date" defaultValue={fields.startDate||todayInIndia()} required/><Input label="End date" name="endDate" type="date" defaultValue={fields.endDate||todayInIndia()} required/></div>
  <Input label="Warning percentage" name="warningPercentage" type="number" min="1" max="100" defaultValue={fields.warningPercentage||80} required/>
  </fieldset>{error&&<p className="form-alert" role="alert">{error}</p>}<Button type="submit" disabled={busy}>{busy?'Saving…':modal.id?'Save changes':'Create budget'}</Button></form></Modal>}
  {deleting&&<ConfirmDialog open title="Delete budget?" onCancel={()=>setDeleting(null)} onConfirm={remove} confirmLabel="Delete budget">Delete <strong>{deleting.name}</strong>? Recorded transactions will not be changed.</ConfirmDialog>}
  </div>
}
