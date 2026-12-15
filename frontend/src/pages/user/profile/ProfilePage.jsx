import { useEffect,useState } from 'react'
import { Plus,Pencil } from 'lucide-react'
import toast from 'react-hot-toast'
import { Button } from '../../../components/common/Button'
import { Card } from '../../../components/common/Card'
import { Modal } from '../../../components/common/Modal'
import { Loader } from '../../../components/common/Loader'
import { ErrorState } from '../../../components/common/ErrorState'
import { Input } from '../../../components/forms/Input'
import { Select } from '../../../components/forms/Select'
import { useAuth } from '../../../hooks/useAuth'
import { getProfile,saveProfile,getIncomeSources,createIncomeSource,updateIncomeSource,deactivateIncomeSource,getRecommendations } from '../../../services/profileApi'
import { api } from '../../../services/api'
import { formatCurrency } from '../../../utils/format'
import { IncomeComparisonPanel } from '../../../components/finance/IncomeComparisonPanel'
import '../../../styles/finance-pages.css'

export default function ProfilePage(){
 const {user,updateProfile,updateAccount}=useAuth()
 const [account,setAccount]=useState(user),[data,setData]=useState(null),[error,setError]=useState(''),[attempt,setAttempt]=useState(0),[profileModal,setProfileModal]=useState(false),[sourceModal,setSourceModal]=useState(null),[busy,setBusy]=useState(false)
 useEffect(()=>{const c=new AbortController();Promise.all([api.get('/users/me',{signal:c.signal}),getProfile(c.signal),getIncomeSources(c.signal),getRecommendations(c.signal)]).then(([a,p,s,r])=>{if(!c.signal.aborted)setData({account:a.data,profile:p,sources:s,recommendations:r})}).catch(e=>!c.signal.aborted&&setError(e.message));return()=>c.abort()},[attempt])
 const refresh=()=>{setData(null);setError('');setAttempt(v=>v+1)}
 async function saveProfileForm(e){e.preventEvent?.();e.preventDefault();if(busy)return;setBusy(true);try{const fd=new FormData(e.target);const p=await saveProfile({occupation:fd.get('occupation'),customOccupation:fd.get('occupation')==='OTHER'?fd.get('customOccupation')||null:null,currency:fd.get('currency'),onboardingCompleted:true});updateProfile(p);toast.success('Profile updated.');setProfileModal(false);refresh()}catch(f){setError(f.message)}finally{setBusy(false)}}
 async function saveAccount(e){e.preventDefault();if(busy)return;setBusy(true);try{const fd=new FormData(e.target);const {data:a}=await api.put('/users/me',{fullName:fd.get('fullName').trim(),email:fd.get('email').trim()});setAccount(a);updateAccount(a);toast.success('Account details updated.')}catch(f){setError(f.message)}finally{setBusy(false)}}
 async function saveSource(e){e.preventDefault();if(busy)return;setBusy(true);try{const fd=new FormData(e.target);const source={sourceName:fd.get('sourceName').trim(),expectedAmount:fd.get('expectedAmount')?Number(fd.get('expectedAmount')):null,frequency:fd.get('frequency'),primary:sourceModal.primary||false};sourceModal.id?await updateIncomeSource(sourceModal.id,source):await createIncomeSource(source);toast.success('Income source saved.');setSourceModal(null);refresh()}catch(f){setError(f.message)}finally{setBusy(false)}}
 async function removeSource(s){try{await deactivateIncomeSource(s.id);toast.success('Income source deactivated.');refresh()}catch(f){setError(f.message)}}
 if(error&&!data)return <ErrorState title="Could not load profile" onRetry={refresh}>{error}</ErrorState>
 if(!data)return <Card><Loader label="Loading profile…"/></Card>
 return <div className="finance-page"><div className="finance-header"><div><h1>Profile</h1><p>Manage account and financial planning details.</p></div></div>
 <div className="profile-grid"><Card><h2>Account</h2><form className="finance-form" onSubmit={saveAccount}><fieldset disabled={busy}><Input label="Full name" name="fullName" defaultValue={account.fullName} maxLength={100} required/><Input label="Email address" name="email" type="email" readOnly defaultValue={account.email} maxLength={255} required/></fieldset><Button type="submit" disabled={busy}>Save account</Button></form></Card>
 <Card><h2>Financial profile</h2><p>{data.profile.occupation}{data.profile.customOccupation&&` · ${data.profile.customOccupation}`}</p><p>Currency: {data.profile.currency}</p><Button variant="secondary" onClick={()=>setProfileModal(true)}><Pencil size={15}/>Edit profile</Button></Card></div>
 <Card><div className="panel-heading"><div><h2>Income sources</h2><small>Expected income is planning data, never actual income. Irregular sources are not forecast.</small></div><Button onClick={()=>setSourceModal({})}><Plus size={16}/>Add source</Button></div><div className="source-list">{data.sources.length?data.sources.map(s=><div key={s.id}><span><b>{s.sourceName}</b><small>{s.frequency}{s.expectedAmount!=null&&(s.frequency==='IRREGULAR'?` · ${formatCurrency(s.expectedAmount)} reference (not forecast)`:` · ${formatCurrency(s.expectedAmount)} expected`)}{s.primary&&' · Primary'}{!s.active&&' · Inactive'}</small></span>{s.active&&<div><Button variant="quiet" onClick={()=>setSourceModal(s)}>Edit</Button><Button variant="quiet" onClick={()=>removeSource(s)}>Deactivate</Button></div>}</div>):<p>No income sources yet.</p>}</div></Card>
 <IncomeComparisonPanel/>
 <Card><h2>Recommendations</h2><ul className="insight-list">{data.recommendations.map(r=><li key={r}>{r}</li>)}</ul></Card>
 {profileModal&&<Modal open title="Edit financial profile" onClose={()=>setProfileModal(null)}><form className="finance-form" onSubmit={saveProfileForm}><fieldset disabled={busy}><Select label="Occupation" name="occupation" defaultValue={data.profile.occupation||''}><option value="STUDENT">Student</option><option value="PROFESSIONAL">Professional</option><option value="BUSINESS_OWNER">Business owner</option><option value="FREELANCER">Freelancer</option><option value="OTHER">Other</option></Select><Input label="Custom occupation (if other)" name="customOccupation" defaultValue={data.profile.customOccupation||''} maxLength={100}/><Select label="Currency" name="currency" defaultValue={data.profile.currency||'INR'}><option value="INR">INR</option></Select></fieldset><Button type="submit" disabled={busy}>Save profile</Button></form></Modal>}
 {sourceModal&&<Modal open title={sourceModal.id?'Edit income source':'Add income source'} onClose={()=>setSourceModal(null)}><form className="finance-form" onSubmit={saveSource}><fieldset disabled={busy}><Input label="Source name" name="sourceName" defaultValue={sourceModal.sourceName||''} maxLength={100} required/><Input label="Expected amount / reference (₹, optional)" name="expectedAmount" type="number" min="0" step="0.01" defaultValue={sourceModal.expectedAmount||''}/><Select label="Frequency" name="frequency" defaultValue={sourceModal.frequency||'MONTHLY'}><option value="DAILY">Daily</option><option value="WEEKLY">Weekly</option><option value="MONTHLY">Monthly</option><option value="IRREGULAR">Irregular</option></Select><small>Irregular sources are not forecast; a reference amount is not used as expected income.</small></fieldset><Button type="submit" disabled={busy}>Save source</Button></form></Modal>}
 </div>
}
