import { useState } from 'react'
import toast from 'react-hot-toast'
import { Card } from '../../components/common/Card'
import { Button } from '../../components/common/Button'
import { Modal } from '../../components/common/Modal'
import { PasswordInput } from '../../components/forms/PasswordInput'
import { Input } from '../../components/forms/Input'
import { useAuth } from '../../hooks/useAuth'
import { api } from '../../services/api'

export default function AdminProfilePage(){
 const {user,restore}=useAuth()
 const [password,setPassword]=useState(false),[editing,setEditing]=useState(false),[busy,setBusy]=useState(false),[error,setError]=useState('')
 async function saveProfile(e){e.preventDefault();if(busy)return;setBusy(true);setError('');try{const fd=new FormData(e.target);await api.put('/users/me',{fullName:fd.get('fullName').trim(),email:fd.get('email').trim()});await restore();toast.success('Administrator account updated.');setEditing(false)}catch(f){setError(f.fieldErrors?.fullName||f.fieldErrors?.email||f.message)}finally{setBusy(false)}}
 async function changePassword(e){e.preventDefault();if(busy)return;setBusy(true);setError('');try{const fd=new FormData(e.target);if(fd.get('newPassword')!==fd.get('confirmPassword'))throw new Error('Passwords do not match.');await api.patch('/users/me/password',{currentPassword:fd.get('currentPassword'),newPassword:fd.get('newPassword')});toast.success('Password changed.');setPassword(false)}catch(f){setError(f.fieldErrors?.newPassword||f.message)}finally{setBusy(false)}}
 return <div className="admin-page"><div className="admin-heading"><div><h1>My Profile</h1><p>Authenticated administrator account information.</p></div></div> <div className="admin-grid"><Card><h2>Account</h2><dl className="admin-profile-list"><div><dt>Full name</dt><dd>{user.fullName}</dd></div><div><dt>Email</dt><dd>{user.email}</dd></div><div><dt>Role</dt><dd>{user.role}</dd></div><div><dt>Status</dt><dd>{user.status}</dd></div></dl><Button variant="secondary" onClick={()=>setEditing(true)}>Edit account</Button></Card><Card><h2>Security</h2><p>Change the current administrator password using the authenticated account endpoint.</p><Button variant="secondary" onClick={()=>setPassword(true)}>Change password</Button></Card></div>
 {editing&&<Modal open title="Edit administrator account" onClose={()=>setEditing(false)}><form className="admin-form" onSubmit={saveProfile}><Input label="Full name" name="fullName" defaultValue={user.fullName} maxLength={100} required/><Input label="Email address" name="email" type="email" defaultValue={user.email} maxLength={255} required/>{error&&<p className="form-alert" role="alert">{error}</p>}<Button type="submit" disabled={busy}>Save account</Button></form></Modal>}
 {password&&<Modal open title="Change administrator password" onClose={()=>setPassword(false)}><form className="admin-form" onSubmit={changePassword}><PasswordInput label="Current password" name="currentPassword" autoComplete="current-password" required/><PasswordInput label="New password" name="newPassword" autoComplete="new-password" required/><PasswordInput label="Confirm new password" name="confirmPassword" autoComplete="new-password" required/>{error&&<p className="form-alert" role="alert">{error}</p>}<Button type="submit" disabled={busy}>Change password</Button></form></Modal>}
 </div>
}
