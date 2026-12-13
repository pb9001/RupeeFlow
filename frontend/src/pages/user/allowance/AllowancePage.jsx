import { useEffect,useState } from 'react'
import { CalendarDays,Wallet,Info } from 'lucide-react'
import { Card } from '../../../components/common/Card'
import { Button } from '../../../components/common/Button'
import { Loader } from '../../../components/common/Loader'
import { ErrorState } from '../../../components/common/ErrorState'
import { api } from '../../../services/api'
import { formatCurrency } from '../../../utils/format'
import '../../../styles/finance-pages.css'

export default function AllowancePage(){
 const [data,setData]=useState(null),[error,setError]=useState(''),[attempt,setAttempt]=useState(0)
 useEffect(()=>{const c=new AbortController();Promise.all([api.get('/allowance',{signal:c.signal}),api.get('/allowance/breakdown',{signal:c.signal})]).then(([a,b])=>!c.signal.aborted&&setData({allowance:a.data,breakdown:b.data})).catch(e=>!c.signal.aborted&&setError(e.message));return()=>c.abort()},[attempt])
 if(error)return <ErrorState title="Could not load daily allowance" onRetry={()=>setAttempt(v=>v+1)}>{error}</ErrorState>
 if(!data)return <Card><Loader label="Calculating daily allowance…"/></Card>
 const a=data.allowance,b=data.breakdown
 return <div className="finance-page"><div className="finance-header"><div><h1>Smart Daily Allowance</h1><p>Backend-calculated spending allowance for the remaining period.</p></div><Button variant="secondary" onClick={()=>location.assign('/budgets')}>Manage budgets</Button></div>
 <Card className="allowance-hero"><div><span><CalendarDays size={18}/>Daily allowance</span><strong>{formatCurrency(a.allowance)}</strong><small>Available to spend per day</small></div><div><span><Wallet size={18}/>Eligible remaining budget</span><strong>{formatCurrency(a.remainingBudget)}</strong></div></Card>
 <section className="finance-summary"><Card><span>Available cash</span><strong>{formatCurrency(b.availableCash)}</strong></Card><Card><span>Savings allocated</span><strong>{formatCurrency(b.savingsAllocation)}</strong></Card><Card><span>Days remaining</span><strong>{a.remainingDays}</strong></Card></section>
 <Card className="allowance-explanation"><h2>How this is calculated</h2><p><Info size={16}/> The backend subtracts actual expenses and savings allocations from actual income, limits the result by remaining budget, and divides it by remaining days. Expected income is not included.</p><dl><div><dt>Remaining eligible budget</dt><dd>{formatCurrency(b.remainingBudget)}</dd></div><div><dt>Available cash</dt><dd>{formatCurrency(b.availableCash)}</dd></div><div><dt>Savings allocation</dt><dd>{formatCurrency(b.savingsAllocation)}</dd></div><div><dt>Days remaining</dt><dd>{a.remainingDays}</dd></div></dl></Card></div>
}
