import { useEffect, useState } from 'react'
import { Plus, PiggyBank, History } from 'lucide-react'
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
import { getSavingsGoals,createGoal,updateGoal,deleteGoal,getContributions,addContribution,deleteContribution } from '../../../services/savingsApi'
import { formatCurrency,formatDate } from '../../../utils/format'
import { todayInIndia } from '../../../utils/indiaDate'
import '../../../styles/finance-pages.css'

export default function SavingsPage(){
 const [rows,setRows]=useState(null),[error,setError]=useState(''),[attempt,setAttempt]=useState(0),[goalModal,setGoalModal]=useState(null),[goal,setGoal]=useState(null),[contrib,setContrib]=useState(null),[busy,setBusy]=useState(false)
 useEffect(()=>{const c=new AbortController();getSavingsGoals(c.signal).then(r=>!c.signal.aborted&&setRows(r)).catch(e=>!c.signal.aborted&&setError(e.message));return()=>c.abort()},[attempt])
 const refresh=()=>{setRows(null);setError('');setAttempt(v=>v+1)}
 async function saveGoal(e){e.preventDefault();if(busy)return;setBusy(true);try{const f={name:e.target.name.value.trim(),description:e.target.description.value.trim()||null,targetAmount:Number(e.target.targetAmount.value),targetDate:e.target.targetDate.value||null,status:goalModal.status||'ACTIVE'};goalModal.id?await updateGoal(goalModal.id,f):await createGoal(f);toast.success('Savings goal saved.');setGoalModal(null);refresh()}catch(f){setError(f.message)}finally{setBusy(false)}}
 async function removeGoal(){if(busy)return;setBusy(true);try{await deleteGoal(goal.id);toast.success('Savings goal deleted.');setGoal(null);refresh()}catch(f){setError(f.message)}finally{setBusy(false)}}
 async function openContrib(g){try{const entries=await getContributions(g.id);setContrib({...g,entries})}catch(f){setError(f.message)}}
 async function saveContribution(e){e.preventDefault();if(busy)return;setBusy(true);try{await addContribution(contrib.id,{amount:Number(e.target.amount.value),contributionDate:e.target.contributionDate.value,note:e.target.note.value.trim()||null});toast.success('Contribution recorded.');setContrib(null);refresh()}catch(f){setError(f.message)}finally{setBusy(false)}}
 async function removeContribution(entry){if(busy)return;setBusy(true);try{await deleteContribution(contrib.id,entry.id);const entries=await getContributions(contrib.id);setContrib({...contrib,entries});refresh()}catch(f){setError(f.message)}finally{setBusy(false)}}
 return <div className="finance-page"><div className="finance-header"><div><h1>Savings Goals</h1><p>Build savings and track goal progress.</p></div><Button onClick={()=>setGoalModal({})}><Plus size={16}/>Add Goal</Button></div>
 {!rows?error?<ErrorState title="Could not load savings goals" onRetry={refresh}>{error}</ErrorState>:<Card><Loader label="Loading savings goals…"/></Card>:<>
 <section className="finance-summary"><Card><span>Total saved</span><strong>{formatCurrency(rows.reduce((n,r)=>n+Number(r.contributed),0))}</strong></Card><Card><span>Active goals</span><strong>{rows.filter(r=>r.status==='ACTIVE').length}</strong></Card><Card><span>Completed goals</span><strong>{rows.filter(r=>r.status==='COMPLETED').length}</strong></Card></section>
 {rows.length?<div className="finance-grid">{rows.map(g=>{const pct=g.targetAmount?Math.min(100,g.contributed/g.targetAmount*100):0;return <Card key={g.id} className="finance-card"><div className="finance-card-top"><span className="finance-icon"><PiggyBank size={20}/></span><span>{g.status}</span></div><h2>{g.name}</h2><p>{g.description||'Savings goal'}{g.targetDate&&` · Target ${formatDate(g.targetDate)}`}</p><strong>{formatCurrency(g.contributed)} of {formatCurrency(g.targetAmount)}</strong><progress value={pct} max="100" aria-label={`${g.name} progress`}/><small>{pct.toFixed(1)}% · {formatCurrency(g.remaining)} remaining</small><div className="finance-actions"><Button variant="quiet" onClick={()=>setGoalModal(g)}>Edit</Button><Button variant="quiet" onClick={()=>openContrib(g)}><History size={14}/>Contributions</Button><Button variant="quiet" onClick={()=>setGoal(g)}>Delete</Button></div></Card>})}</div>:<Card><EmptyState title="No savings goals yet">Create a goal to begin tracking allocations.</EmptyState></Card>}</>}
 {goalModal&&<Modal open title={goalModal.id?'Edit savings goal':'Add savings goal'} onClose={()=>setGoalModal(null)}><form className="finance-form" onSubmit={saveGoal}><fieldset disabled={busy}><Input label="Goal name" name="name" defaultValue={goalModal.name||''} maxLength={100} required/><Input label="Description" name="description" defaultValue={goalModal.description||''}/><Input label="Target amount (₹)" name="targetAmount" type="number" min="0.01" step="0.01" defaultValue={goalModal.targetAmount||''} required/><Input label="Target date (optional)" name="targetDate" type="date" defaultValue={goalModal.targetDate||''}/>{goalModal.id&&<Select label="Status" name="status" defaultValue={goalModal.status}><option value="ACTIVE">Active</option><option value="COMPLETED">Completed</option><option value="CANCELLED">Cancelled</option></Select>}</fieldset>{error&&<p className="form-alert" role="alert">{error}</p>}<Button type="submit" disabled={busy}>{busy?'Saving…':'Save goal'}</Button></form></Modal>}
 {contrib&&<Modal open title={`Contributions · ${contrib.name}`} onClose={()=>setContrib(null)}><form className="finance-form" onSubmit={saveContribution}><div className="finance-form-grid"><Input label="Amount (₹)" name="amount" type="number" min="0.01" step="0.01" required/><Input label="Date" name="contributionDate" type="date" defaultValue={todayInIndia()} required/></div><Input label="Note (optional)" name="note" maxLength={255}/><Button type="submit" disabled={busy}>Add contribution</Button></form><div className="contribution-list">{contrib.entries?.length?contrib.entries.map(e=><div key={e.id}><span><b>{formatCurrency(e.amount)}</b><small>{formatDate(e.contributionDate)}{e.note&&` · ${e.note}`}</small></span><Button variant="quiet" onClick={()=>removeContribution(e)}>Delete</Button></div>):<p>No contributions yet.</p>}</div></Modal>}
 {goal&&<ConfirmDialog open title="Delete savings goal?" onCancel={()=>setGoal(null)} onConfirm={removeGoal} confirmLabel="Delete goal">Delete <strong>{goal.name}</strong> and its contribution history? Existing ordinary transactions will not change.</ConfirmDialog>}
 </div>
}
