import { useEffect,useState } from 'react'
import { BarChart,Bar,XAxis,YAxis,CartesianGrid,Tooltip,PieChart,Pie,ResponsiveContainer } from 'recharts'
import { Card } from '../../../components/common/Card'
import { Loader } from '../../../components/common/Loader'
import { ErrorState } from '../../../components/common/ErrorState'
import { EmptyState } from '../../../components/common/EmptyState'
import { getAnalyticsOverview,getMonthly,getAnalyticsCategories,getInsights } from '../../../services/analyticsApi'
import { formatCurrency } from '../../../utils/format'
import '../../../styles/finance-pages.css'

export default function AnalyticsPage(){
 const [data,setData]=useState(null),[error,setError]=useState(''),[attempt,setAttempt]=useState(0)
 useEffect(()=>{const c=new AbortController();Promise.all([getAnalyticsOverview(),getMonthly(c.signal),getAnalyticsCategories(c.signal),getInsights(c.signal)]).then(([overview,monthly,categories,insights])=>!c.signal.aborted&&setData({overview,monthly,categories,insights})).catch(e=>!c.signal.aborted&&setError(e.message));return()=>c.abort()},[attempt])
 if(error)return <ErrorState title="Could not load analytics" onRetry={()=>{setError('');setAttempt(v=>v+1)}}>{error}</ErrorState>
 if(!data)return <Card><Loader label="Loading analytics…"/></Card>
 const o=data.overview
 return <div className="finance-page"><div className="finance-header"><div><h1>Financial Analytics</h1><p>Backend-calculated trends and rule-based insights.</p></div></div>
 <section className="finance-summary"><Card><span>12-month income</span><strong>{formatCurrency(o.income)}</strong></Card><Card><span>12-month expenses</span><strong>{formatCurrency(o.expenses)}</strong></Card><Card><span>Available cash</span><strong>{formatCurrency(o.availableCash)}</strong></Card></section>
 <div className="analytics-grid"><Card><h2>Monthly income and expenses</h2>{data.monthly.some(r=>Number(r.income)||Number(r.expenses))?<div className="analytics-chart"><ResponsiveContainer width="100%" height="100%"><BarChart data={data.monthly}><CartesianGrid strokeDasharray="3 3" vertical={false}/><XAxis dataKey="month"/><YAxis/><Tooltip formatter={v=>formatCurrency(Number(v))}/><Bar dataKey="income" fill="var(--positive)" name="Income"/><Bar dataKey="expenses" fill="var(--expense)" name="Expenses"/></BarChart></ResponsiveContainer></div>:<EmptyState title="No chart data">Record transactions to populate trends.</EmptyState>}</Card>
 <Card><h2>Spending distribution</h2>{data.categories.length?<div className="analytics-chart"><ResponsiveContainer width="100%" height="100%"><PieChart><Pie data={data.categories} dataKey="amount" nameKey="categoryName" innerRadius="55%" outerRadius="85%"/><Tooltip formatter={v=>formatCurrency(Number(v))}/></PieChart></ResponsiveContainer></div>:<EmptyState title="No category spending">No expense categories have records in the period.</EmptyState>}</Card></div>
 <Card><h2>Financial insights</h2>{data.insights.length?<ul className="insight-list">{data.insights.map(i=><li key={i}>{i}</li>)}</ul>:<p>No insights available.</p>}</Card><p className="report-period">{o.period}</p></div>
}
