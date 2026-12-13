import { useEffect,useRef,useState } from 'react'
import { Plus,Tags,Pencil,Trash2 } from 'lucide-react'
import toast from 'react-hot-toast'
import { Card } from '../../components/common/Card'
import { Button } from '../../components/common/Button'
import { Input } from '../../components/forms/Input'
import { Select } from '../../components/forms/Select'
import { Modal } from '../../components/common/Modal'
import { ConfirmDialog } from '../../components/common/ConfirmDialog'
import { Loader } from '../../components/common/Loader'
import { ErrorState } from '../../components/common/ErrorState'
import { EmptyState } from '../../components/common/EmptyState'
import { getAdminCategories,createAdminCategory,updateAdminCategory,archiveAdminCategory } from '../../services/adminApi'

const icons=['tag','wallet','home','shopping-bag','utensils','car','briefcase','graduation-cap','heart-pulse','piggy-bank']
const colors=['#10B981','#047857','#34D399','#60A5FA','#8B5CF6','#F59E0B','#F97316','#EF4444','#EC4899','#64748B']

export default function AdminCategoriesPage(){
 const [rows,setRows]=useState(null),[error,setError]=useState(''),[attempt,setAttempt]=useState(0),[search,setSearch]=useState(''),[type,setType]=useState('')
 const [modal,setModal]=useState(null),[target,setTarget]=useState(null),[busy,setBusy]=useState(false),[fields,setFields]=useState({})
 const lock=useRef(false)
 useEffect(()=>{let live=true;getAdminCategories().then(r=>live&&setRows(r)).catch(f=>live&&setError(f.message));return()=>{live=false}},[attempt])
 const refresh=()=>{setRows(null);setError('');setAttempt(v=>v+1)}
 async function save(e){e.preventDefault();if(lock.current)return;lock.current=true;setBusy(true);setFields({});const payload={name:e.target.name.value.trim(),type:e.target.type.value,icon:e.target.icon.value,color:e.target.color.value,active:true};try{modal.id?await updateAdminCategory(modal.id,payload):await createAdminCategory(payload);toast.success(modal.id?'Default category updated.':'Default category created.');setModal(null);refresh()}catch(f){setError(f.message);setFields(f.fieldErrors||{})}finally{lock.current=false;setBusy(false)}}
 async function archive(){if(lock.current)return;lock.current=true;setBusy(true);try{await archiveAdminCategory(target.id);toast.success('Default category archived.');setTarget(null);refresh()}catch(f){setError(f.message)}finally{lock.current=false;setBusy(false)}}
 const visible=(rows||[]).filter(r=>r.name.toLowerCase().includes(search.trim().toLowerCase())&&(!type||r.type===type))
 if(error&&!rows&&!modal&&!target)return <ErrorState title="Could not load default categories" onRetry={refresh}>{error}</ErrorState>
 if(!rows&&!error)return <Card><Loader label="Loading default categories…"/></Card>
 return <div className="admin-page"><div className="admin-heading"><div><h1>Default Categories</h1><p>Manage categories shared with USER accounts.</p></div><Button onClick={()=>setModal({})}><Plus size={16}/>Add Category</Button></div>
 <Card className="admin-toolbar"><div className="admin-search"><Input label="Search categories" value={search} onChange={e=>setSearch(e.target.value)} placeholder="Category name"/></div><Select label="Type" value={type} onChange={e=>setType(e.target.value)}><option value="">All types</option><option value="INCOME">Income</option><option value="EXPENSE">Expense</option></Select></Card>
 {visible.length?<div className="admin-category-grid">{visible.map(r=><Card key={r.id} className="admin-category"><div className="admin-category-top"><span style={{'--admin-color':r.color||'#10B981'}}><Tags size={20}/></span><b>Default</b></div><h2>{r.name}</h2><p className={r.type==='INCOME'?'positive':'negative'}>{r.type}</p><div className="finance-actions"><Button variant="quiet" onClick={()=>setModal(r)}><Pencil size={14}/>Edit</Button><Button variant="quiet" onClick={()=>setTarget(r)}><Trash2 size={14}/>Archive</Button></div></Card>)}</div>:<Card><EmptyState title="No default categories">Try changing the search or type filter.</EmptyState></Card>}
 {modal&&<Modal open title={modal.id?'Edit default category':'Add default category'} onClose={()=>setModal(null)}><form className="admin-form" onSubmit={save}><fieldset disabled={busy}><Input label="Category name" name="name" defaultValue={modal.name||''} maxLength={100} required error={fields.name}/> <Select label="Type" name="type" defaultValue={modal.type||'EXPENSE'} disabled={Boolean(modal.id)}><option value="INCOME">Income</option><option value="EXPENSE">Expense</option></Select><Select label="Icon" name="icon" defaultValue={icons.includes(modal.icon)?modal.icon:'tag'}>{icons.map(v=><option key={v} value={v}>{v}</option>)}</Select><Select label="Colour" name="color" defaultValue={colors.includes(modal.color)?modal.color:colors[0]}>{colors.map(v=><option key={v} value={v}>{v}</option>)}</Select></fieldset>{error&&<p className="form-alert" role="alert">{error}</p>}<Button type="submit" disabled={busy}>{busy?'Saving…':'Save category'}</Button></form></Modal>}
 {target&&<ConfirmDialog open title="Archive default category?" confirmLabel={busy?'Archiving…':'Archive category'} onCancel={()=>setTarget(null)} onConfirm={archive}>Archive <strong>{target.name}</strong>? It will no longer be available to USER accounts for new transactions. Existing transactions remain unchanged.</ConfirmDialog>}
 </div>
}
