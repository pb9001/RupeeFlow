import { useState } from 'react'
import { Shield, Search } from 'lucide-react'
import { Button } from '../../components/common/Button'
import { Card } from '../../components/common/Card'
import { EmptyState } from '../../components/common/EmptyState'
import { ConfirmDialog } from '../../components/common/ConfirmDialog'
import { Input } from '../../components/forms/Input'
import { Select } from '../../components/forms/Select'
import { useAuth } from '../../hooks/useAuth'
import { useAdminMutation } from '../../hooks/useAdminMutation'
import { deleteAdminUser, getAdminUserDependencies, getAdminUsers, setAdminUserStatus } from '../../services/adminApi'
import { AdminRead, Heading } from './AdminPanels'

export default function AdminUsersPage() {
  const { user } = useAuth()
  const [search, setSearch] = useState('')
  const [status, setStatus] = useState('')
  const [role, setRole] = useState('')
  const [target, setTarget] = useState(null)
  const [dependencyError, setDependencyError] = useState(null)
  const action = useAdminMutation()
  const activate = target?.status === 'INACTIVE'
  const verb = target?.role === 'ADMIN' ? 'Remove' : (activate ? 'Activate' : 'Deactivate')
  const removing = target?.role === 'ADMIN'
  function confirm() {
    if (!target || target.id === user.id) return
    if (removing) action.submit(() => deleteAdminUser(target.id), 'Admin account removed.', () => setTarget(null))
    else if (target.role === 'USER') action.submit(() => setAdminUserStatus(target.id, activate ? 'ACTIVE' : 'INACTIVE'),
      activate ? 'Account activated.' : 'Account deactivated.', () => setTarget(null))
  }
  async function inspect(row) {
    action.clear(); setDependencyError(null)
    try { setTarget({ ...row, preview: await getAdminUserDependencies(row.id) }) }
    catch (error) { setDependencyError(error) }
  }
  return <div className="admin-page"><Heading title="Manage users">Review platform accounts and manage access.</Heading>
    <Card className="admin-toolbar"><div className="admin-search"><Input label="Search accounts" placeholder="Name or email" value={search} onChange={e => setSearch(e.target.value)}/><Search size={16}/></div>
      <Select label="Role" value={role} onChange={e => setRole(e.target.value)}><option value="">All roles</option><option value="ADMIN">Administrator</option><option value="USER">User</option></Select>
      <Select label="Status" value={status} onChange={e => setStatus(e.target.value)}><option value="">All statuses</option><option value="ACTIVE">Active</option><option value="INACTIVE">Inactive</option></Select>
    </Card>
    <AdminRead read={getAdminUsers} label="accounts">{rows => {
      const query = search.trim().toLowerCase()
      const visible = rows.filter(row => (!role || row.role === role) && (!status || row.status === status) &&
        (row.fullName + ' ' + row.email).toLowerCase().includes(query))
      return <Card className="admin-directory"><div className="admin-panel-heading"><h2>Account directory</h2><small>{visible.length} of {rows.length}</small></div>
        {visible.length ? <table className="admin-table"><thead><tr><th>Account</th><th>Role</th><th>Status</th><th>Access</th></tr></thead>
          <tbody>{visible.map(row => <tr key={row.id}>
            <th scope="row"><strong>{row.fullName}</strong><small>{row.email}</small></th>
            <td><span className="admin-role">{row.role === 'ADMIN' && <Shield size={13}/>} {row.role === 'ADMIN' ? 'Administrator' : 'User'}</span></td>
            <td><span className={'admin-status ' + row.status.toLowerCase()}>{row.status === 'ACTIVE' ? 'Active' : 'Inactive'}</span></td>
            <td>{row.id !== user.id && (row.role === 'USER' || row.role === 'ADMIN')
              ? <Button variant="secondary" onClick={() => row.role === 'ADMIN' ? inspect(row) : (() => { action.clear(); setTarget(row) })()}>{row.role === 'ADMIN' ? 'Remove' : (row.status === 'ACTIVE' ? 'Deactivate' : 'Activate')}</Button>
              : <small>Protected</small>}</td></tr>)}</tbody></table>
          : <EmptyState title="No matching accounts">Try another name, email or filter.</EmptyState>}
      </Card>
    }}</AdminRead>
    {dependencyError && <p className="admin-error" role="alert">{dependencyError.message}</p>}
    {target?.role === 'ADMIN' && <p className="admin-account-preview">ID {target.id} · {target.preview?.account?.email || '***'} · {target.role} · {target.fullName}. Financial ownership rows: {target.preview?.financialOwnershipCount || 0}.</p>}
    {target && <ConfirmDialog open busy={action.busy} title={verb + ' account?'} confirmLabel={action.busy ? 'Saving…' : verb}
      onCancel={() => { if (!action.busy) setTarget(null) }} onConfirm={confirm}>
      {removing ? 'Remove the reviewed Admin account ' : (activate ? 'Restore access for ' : 'Suspend access for ')}<strong>{target.fullName}</strong>?
      {action.error && <span className="admin-error" role="alert">{action.error.message}</span>}
    </ConfirmDialog>}
  </div>
}
