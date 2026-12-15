import { useEffect,useState } from 'react'
import { CalendarDays,Wallet,Info } from 'lucide-react'
import { Card } from '../../../components/common/Card'
import { Link } from 'react-router-dom'
import { Button } from '../../../components/common/Button'
import { Loader } from '../../../components/common/Loader'
import { ErrorState } from '../../../components/common/ErrorState'
import { api } from '../../../services/api'
import { formatCurrency } from '../../../utils/format'
import '../../../styles/finance-pages.css'

export default function AllowancePage(){
 const [data,setData]=useState(null),[error,setError]=useState(''),[attempt,setAttempt]=useState(0)
 useEffect(()=>{const c=new AbortController();api.get('/allowance',{signal:c.signal}).then(({data})=>!c.signal.aborted&&setData({allowance:data,breakdown:data.breakdown})).catch(e=>!c.signal.aborted&&setError(e.message));return()=>c.abort()},[attempt])
 if(error)return <ErrorState title="Could not load daily allowance" onRetry={()=>{setError('');setAttempt(v=>v+1)}}>{error}</ErrorState>
 if(!data)return <Card><Loader label="Calculating daily allowance…"/></Card>
 const a=data.allowance,b=data.breakdown
 const constraint={
  NO_ACTIVE_BUDGET:'No active overall or category budget applies today. The budget-based allowance is zero; create a budget to receive a budget-capped amount.',
  REMAINING_BUDGET:'The applicable remaining budget is the limiting amount for this daily allowance.',
  AVAILABLE_CASH:'Current available cash is the limiting amount for this daily allowance.',
  CASH_AND_BUDGET:'Current available cash and the applicable remaining budget are equal limiting amounts.',
 }[a.limitingConstraint]||'The allowance is capped by current available cash and the applicable remaining budget.'
 return <div className="finance-page"><div className="finance-header"><div><h1>Smart Daily Allowance</h1><p>Backend-calculated spending allowance for the remaining period.</p></div><Button variant="secondary" onClick={()=>location.assign('/budgets')}>Manage budgets</Button></div>
 <Card className="allowance-hero"><div><span><CalendarDays size={18}/>Daily allowance</span><strong>{formatCurrency(a.allowance)}</strong><small>Available to spend per day</small></div><div><span><Wallet size={18}/>Eligible remaining budget</span><strong>{formatCurrency(a.remainingBudget)}</strong></div></Card>
 <section className="finance-summary"><Card><span>Current cash balance</span><strong>{formatCurrency(b.currentCashBalance)}</strong></Card><Card><span>Current allocated savings</span><strong>{formatCurrency(b.currentAllocatedSavings)}</strong></Card><Card><span>Current available cash</span><strong>{formatCurrency(b.currentAvailableCash)}</strong></Card><Card><span>Period savings contributions</span><strong>{formatCurrency(b.periodSavingsContributions)}</strong></Card></section>
 <Card className="allowance-explanation"><h2>How this is calculated</h2><p><Info size={16}/> The allowance is the smaller of non-negative current available cash and the applicable remaining budget, divided by remaining days. Current cash uses actual income and expenses through today; current allocated savings uses goal contributions through today. Expected income, challenge entries, and unpaid upcoming bills do not change this cash figure.</p><p className="allowance-limit" role="status">{constraint}{a.limitingConstraint==='NO_ACTIVE_BUDGET'&&<> <Link to="/budgets">Manage budgets</Link></>}</p><dl><div><dt>Recommended daily allowance</dt><dd>{formatCurrency(a.allowance)}</dd></div><div><dt>Applicable remaining budget</dt><dd>{formatCurrency(b.remainingBudget)}</dd></div><div><dt>Current cash balance</dt><dd>{formatCurrency(b.currentCashBalance)}</dd></div><div><dt>Current allocated savings</dt><dd>{formatCurrency(b.currentAllocatedSavings)}</dd></div><div><dt>Current available cash</dt><dd>{formatCurrency(b.currentAvailableCash)}</dd></div><div><dt>Period savings contributions</dt><dd>{formatCurrency(b.periodSavingsContributions)}</dd></div><div><dt>Remaining days</dt><dd>{a.remainingDays}</dd></div></dl></Card></div>
}
