import { useState } from 'react'
import { Download,FileText,Table } from 'lucide-react'
import { Button } from '../../../components/common/Button'
import { Card } from '../../../components/common/Card'
import { Input } from '../../../components/forms/Input'
import { downloadReport } from '../../../services/reportsApi'
import { todayInIndia } from '../../../utils/indiaDate'
import '../../../styles/finance-pages.css'

export default function ReportsPage(){
 const [from,setFrom]=useState(todayInIndia().slice(0,7)+'-01'),[to,setTo]=useState(todayInIndia()),[busy,setBusy]=useState(false),[error,setError]=useState('')
 async function download(type){if(busy)return;if(!from||!to||to<from){setError('Choose a valid from and to date range.');return}setBusy(true);setError('');try{const r=await downloadReport(type,from,to);const blob=new Blob([r.blob],{type:r.contentType||(type==='pdf'?'application/pdf':'text/csv')});const url=URL.createObjectURL(blob);const disposition=r.disposition||'';const match=disposition.match(/filename="?([^";]+)"?/i);const name=match?.[1]||`rupeeflow-${from}-${to}.${type}`;const a=document.createElement('a');a.href=url;a.download=name;document.body.appendChild(a);a.click();a.remove();URL.revokeObjectURL(url)}catch(e){setError(e.message)}finally{setBusy(false)}}
 return <div className="finance-page"><div className="finance-header"><div><h1>Reports</h1><p>Download backend-generated financial reports.</p></div></div>
 <Card className="report-controls"><div className="finance-form-grid"><Input label="From" type="date" value={from} onChange={e=>setFrom(e.target.value)} required/><Input label="To" type="date" value={to} onChange={e=>setTo(e.target.value)} required/></div>{error&&<p className="form-alert" role="alert">{error}</p>}<div className="report-actions"><Button disabled={busy} onClick={()=>download('pdf')}><Download size={16}/>PDF report</Button><Button variant="secondary" disabled={busy} onClick={()=>download('csv')}><Table size={16}/>CSV report</Button></div></Card>
 <div className="finance-grid"><Card className="finance-card"><span className="finance-icon"><FileText size={20}/></span><h2>PDF report</h2><p>Backend-generated PDF transaction table for the selected period.</p></Card><Card className="finance-card"><span className="finance-icon"><Table size={20}/></span><h2>CSV report</h2><p>Backend-generated CSV records for spreadsheets and analysis.</p></Card></div></div>
}
