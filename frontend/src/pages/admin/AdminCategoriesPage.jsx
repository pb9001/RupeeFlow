import { useState } from 'react'
import { Archive, Briefcase, Car, Gift, GraduationCap, HeartPulse, House, Laptop, Pencil, PiggyBank, Plus, Search, ShoppingBag, Tag, Utensils, Wallet } from 'lucide-react'
import { Button } from '../../components/common/Button'
import { Card } from '../../components/common/Card'
import { ConfirmDialog } from '../../components/common/ConfirmDialog'
import { Modal } from '../../components/common/Modal'
import { EmptyState } from '../../components/common/EmptyState'
import { Input } from '../../components/forms/Input'
import { Select } from '../../components/forms/Select'
import { useAdminMutation } from '../../hooks/useAdminMutation'
import { getAdminCategories, createAdminCategory, updateAdminCategory, archiveAdminCategory } from '../../services/adminApi'
import { AdminRead, Heading } from './AdminPanels'

const icons = { tag: Tag, wallet: Wallet, home: House, 'shopping-bag': ShoppingBag, utensils: Utensils,
  car: Car, briefcase: Briefcase, 'graduation-cap': GraduationCap, 'heart-pulse': HeartPulse, 'piggy-bank': PiggyBank, laptop: Laptop, gift: Gift }

function CategoryForm({ category, action, close }) {
  const fields = action.error?.fieldErrors
  function save(event) {
    event.preventDefault()
    const form = new FormData(event.currentTarget)
    const payload = { name: form.get('name').trim(), type: category.type || form.get('type'),
      color: form.get('color'), icon: form.get('icon'), active: true }
    action.submit(() => category.id ? updateAdminCategory(category.id, payload) : createAdminCategory(payload),
      category.id ? 'Category updated.' : 'Category created.', close)
  }
  return <Modal open title={category.id ? 'Edit default category' : 'Add default category'} onClose={() => { if (!action.busy) close() }}>
    <form className="admin-form" onSubmit={save}><fieldset disabled={action.busy}>
      <Input label="Category name" name="name" defaultValue={category.name} required maxLength={100} error={fields?.name}/>
      <Select label="Type" name="type" defaultValue={category.type || 'EXPENSE'} disabled={Boolean(category.id)}><option value="INCOME">Income</option><option value="EXPENSE">Expense</option></Select>
      <Select label="Icon" name="icon" defaultValue={category.icon || 'tag'}>
        {category.icon && !Object.hasOwn(icons, category.icon) && <option>{category.icon}</option>}
        {Object.keys(icons).map(key => <option key={key} value={key}>{key.replace('-', ' ')}</option>)}
      </Select>
      <Input label="Category color" type="color" name="color" defaultValue={category.color || '#10b981'}/>
    </fieldset>{action.error && <p role="alert" className="admin-error">{fields?.color || action.error.message}</p>}
      <Button type="submit" disabled={action.busy}>{action.busy ? 'Saving…' : 'Save category'}</Button>
    </form></Modal>
}

export default function AdminCategoriesPage() {
  const [search, setSearch] = useState('')
  const [type, setType] = useState('')
  const [edit, setEdit] = useState(null)
  const [archive, setArchive] = useState(null)
  const action = useAdminMutation()
  function open(category, setter) { action.clear(); setter(category) }

  return <div className="admin-page"><Heading title="Default categories" action={<Button onClick={() => open({}, setEdit)}><Plus size={16}/>Add category</Button>}>
    Manage shared categories for new transactions.</Heading>
    <Card className="admin-toolbar category-filters"><div className="admin-search"><Input label="Search categories" placeholder="Category name" value={search} onChange={e => setSearch(e.target.value)}/><Search size={16}/></div>
      <Select label="Type" value={type} onChange={e => setType(e.target.value)}><option value="">All types</option><option value="INCOME">Income</option><option value="EXPENSE">Expense</option></Select>
    </Card><AdminRead read={getAdminCategories} label="default categories">{rows => {
      const visible = rows.filter(row => (!type || row.type === type) && row.name.toLowerCase().includes(search.trim().toLowerCase()))
      return visible.length ? <div className="admin-category-grid">{visible.map(row => {
        const Icon = Object.hasOwn(icons, row.icon) ? icons[row.icon] : Tag
        return <Card className="admin-category" key={row.id}><div className="admin-category-head">
          <span className="admin-category-icon" style={{ '--category-color': row.color || 'var(--positive)' }}><Icon size={21}/></span>
          <div><h2>{row.name}</h2><small>{row.type === 'INCOME' ? 'Income' : 'Expense'}</small></div></div>
          <div className="actions"><Button variant="quiet" onClick={() => open(row, setEdit)}><Pencil size={14}/>Edit</Button>
            <Button variant="quiet" onClick={() => open(row, setArchive)}><Archive size={14}/>Archive</Button></div></Card>
      })}</div> : <Card><EmptyState title="No categories found">Add a category or adjust your filters.</EmptyState></Card>
    }}</AdminRead>
    {edit && <CategoryForm category={edit} action={action} close={() => setEdit(null)}/>}
    {archive && <ConfirmDialog open busy={action.busy} title="Archive category?" confirmLabel={action.busy ? 'Archiving…' : 'Archive category'}
      onCancel={() => { if (!action.busy) setArchive(null) }} onConfirm={() => action.submit(() => archiveAdminCategory(archive.id), 'Category archived.', () => setArchive(null))}>
      <strong>{archive.name}</strong> will be removed from new transaction choices. Existing transactions keep their category.
      {action.error && <span className="admin-error" role="alert">{action.error.message}</span>}
    </ConfirmDialog>}
  </div>
}
