import { useState } from 'react'
import { Moon,Sun,LogOut,Trash2,Lock } from 'lucide-react'
import toast from 'react-hot-toast'
import { Button } from '../../../components/common/Button'
import { Card } from '../../../components/common/Card'
import { ConfirmDialog } from '../../../components/common/ConfirmDialog'
import { Modal } from '../../../components/common/Modal'
import { PasswordInput } from '../../../components/forms/PasswordInput'
import { ThemeToggle } from '../../../components/common/ThemeToggle'
import { useTheme } from '../../../context/theme'
import { useAuth } from '../../../hooks/useAuth'
import { api } from '../../../services/api'
import '../../../styles/finance-pages.css'

export default function SettingsPage(){
 const {theme}=useTheme(),{logout}=useAuth()
 const [password,setPassword]=useState(false),[deleteAccount,setDeleteAccount]=useState(false),[busy,setBusy]=useState(false),[error,setError]=useState('')
 async function changePassword(e){e.preventDefault();if(busy)return;setBusy(true);setError('');try{const fd=new FormData(e.target);if(fd.get('newPassword')!==fd.get('confirmPassword'))throw new Error('Passwords do not match.');await api.patch('/users/me/password',{currentPassword:fd.get('currentPassword'),newPassword:fd.get('newPassword')});toast.success('Password changed. Sign in again.');setPassword(false);await logout()}catch(f){setError(f.fieldErrors?.newPassword||f.message)}finally{setBusy(false)}}
 async function deleteMe(){if(busy)return;setBusy(true);try{await api.delete('/users/me');setDeleteAccount(false);await logout();window.location.assign('/')}catch(f){setError(f.message)}finally{setBusy(false)}}
 return <div className="finance-page"><div className="finance-header"><div><h1>Settings</h1><p>Manage appearance and account security.</p></div></div>
 <div className="settings-grid"><Card><h2>Appearance</h2><p>Current theme: {theme==='dark'? 'Dark':'Light'}</p><ThemeStatus theme={theme}/><div className="settings-theme-control"><ThemeToggle /></div></Card><Card><h2>Password and security</h2><p><Lock size={16}/> Change the password used to sign in.</p><Button variant="secondary" onClick={()=>setPassword(true)}>Change password</Button></Card><Card><h2>Session</h2><p>Sign out and revoke the current device refresh token.</p><Button variant="secondary" onClick={()=>logout()}><LogOut size={15}/>Sign out</Button></Card></div>
 <Card className="danger-zone"><h2>Account deletion</h2><p>Deleting your account marks it inactive. Use this only on a disposable test account.</p><Button variant="danger" onClick={()=>setDeleteAccount(true)}><Trash2 size={15}/>Delete account</Button></Card>
 {password&&<Modal open title="Change password" onClose={()=>setPassword(false)}><form className="finance-form" onSubmit={changePassword}><PasswordInput label="Current password" name="currentPassword" autoComplete="current-password" required/><PasswordInput label="New password" name="newPassword" autoComplete="new-password" required/><PasswordInput label="Confirm new password" name="confirmPassword" autoComplete="new-password" required/> {error&&<p className="form-alert" role="alert">{error}</p>}<Button type="submit" disabled={busy}>Change password</Button></form></Modal>}
 {deleteAccount&&<ConfirmDialog open title="Delete this account?" onCancel={()=>setDeleteAccount(false)} onConfirm={deleteMe} confirmLabel="Delete account">This permanently deactivates the account and revokes active refresh tokens. Ordinary financial records remain governed by backend account rules.</ConfirmDialog>}
 </div>
}

function ThemeStatus({theme}){return <div className="theme-status">{theme==='dark'?<Moon size={18}/>:<Sun size={18}/>}<span>{theme==='dark'?'Dark mode':'Light mode'}</span></div>}
