import { useState } from 'react'
import { KeyRound, LogOut, Pencil } from 'lucide-react'
import { Card } from '../../components/common/Card'
import { Button } from '../../components/common/Button'
import { Modal } from '../../components/common/Modal'
import { ThemeToggle } from '../../components/common/ThemeToggle'
import { PasswordInput } from '../../components/forms/PasswordInput'
import { Input } from '../../components/forms/Input'
import { useAuth } from '../../hooks/useAuth'
import { useTheme } from '../../context/theme'
import { useAdminMutation } from '../../hooks/useAdminMutation'
import { updateAdminAccount, changeAdminPassword } from '../../services/adminApi'
import { Heading } from './AdminPanels'

export default function AdminProfilePage() {
  const { user, updateAccount, logout } = useAuth()
  const { theme } = useTheme()
  const action = useAdminMutation()
  const [dialog, setDialog] = useState(null)
  const password = dialog === 'password'
  function open(name) { action.clear(); setDialog(name) }
  function save(event) {
    event.preventDefault()
    const fields = new FormData(event.currentTarget)
    if (password) {
      action.submit(() => {
        if (fields.get('newPassword') !== fields.get('confirmPassword')) throw new Error('The new passwords must match.')
        return changeAdminPassword({ currentPassword: fields.get('currentPassword'), newPassword: fields.get('newPassword') })
      }, 'Password changed. Sign in with your new password.', () => { setDialog(null); void logout() })
    } else {
      action.submit(() => updateAdminAccount({ fullName: fields.get('fullName').trim(), email: user.email }),
        'Account updated.', account => { updateAccount(account); setDialog(null) })
    }
  }
  return <div className="admin-page"><Heading title="My profile">Manage your administrator account and workspace preferences.</Heading>
    <div className="admin-grid"><Card><div className="admin-panel-heading"><h2>Account details</h2><Button variant="quiet" onClick={() => open('account')}><Pencil size={15}/>Edit</Button></div>
      <dl className="admin-details">{[['Full name', user.fullName], ['Email', user.email], ['Role', user.role], ['Status', user.status]].map(([label, value]) =>
        <div key={label}><dt>{label}</dt><dd>{value}</dd></div>)}</dl></Card>
      <div className="admin-stack"><Card><h2>Appearance</h2><p>The workspace uses {theme} mode.</p><ThemeToggle/></Card>
        <Card><h2>Security</h2><div className="actions"><Button variant="secondary" onClick={() => open('password')}><KeyRound size={16}/>Change password</Button>
          <Button variant="quiet" onClick={logout}><LogOut size={16}/>Sign out</Button></div></Card></div></div>
    {dialog && <Modal open title={password ? 'Change password' : 'Edit account'} onClose={() => { if (!action.busy) setDialog(null) }}>
      <form className="admin-form" onSubmit={save}><fieldset disabled={action.busy}>{password ? <>
        <PasswordInput label="Current password" name="currentPassword" required autoComplete="current-password"/>
        <PasswordInput label="New password" name="newPassword" required minLength={8} maxLength={72} autoComplete="new-password" hint="Use 8 to 72 characters."/>
        <PasswordInput label="Confirm new password" name="confirmPassword" required autoComplete="new-password"/>
        <p>After saving, sign in again with your new password.</p></> :
        <Input label="Full name" name="fullName" defaultValue={user.fullName} maxLength={100} required/>}</fieldset>
        {action.error && <p className="admin-error" role="alert">{Object.values(action.error.fieldErrors || {})[0] || action.error.message}</p>}
        <Button type="submit" disabled={action.busy}>{action.busy ? 'Saving…' : password ? 'Change password' : 'Save changes'}</Button>
      </form></Modal>}
  </div>
}
