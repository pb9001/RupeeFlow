import { useEffect, useRef, useState } from 'react'
import {
  ArrowDownLeft, ArrowUpRight, BriefcaseBusiness, Car, Gift, GraduationCap,
  HeartPulse, House, Laptop, Pencil, PiggyBank, Plus, Search, ShoppingBag,
  Tag, Trash2, Utensils, Wallet, X,
} from 'lucide-react'
import toast from 'react-hot-toast'
import { Button } from '../../../components/common/Button'
import { Card } from '../../../components/common/Card'
import { ConfirmDialog } from '../../../components/common/ConfirmDialog'
import { EmptyState } from '../../../components/common/EmptyState'
import { ErrorState } from '../../../components/common/ErrorState'
import { Loader } from '../../../components/common/Loader'
import { Modal } from '../../../components/common/Modal'
import { Input } from '../../../components/forms/Input'
import { Select } from '../../../components/forms/Select'
import {
  createCategory, deleteCategory, getCategories, updateCategory,
} from '../../../services/categoryApi'
import '../../../styles/categories.css'

const iconOptions = [
  ['wallet', 'Wallet', Wallet], ['tag', 'Tag', Tag], ['home', 'Home', House],
  ['shopping-bag', 'Shopping', ShoppingBag], ['utensils', 'Food', Utensils],
  ['car', 'Travel', Car], ['briefcase', 'Work', BriefcaseBusiness],
  ['graduation-cap', 'Education', GraduationCap], ['heart-pulse', 'Health', HeartPulse],
  ['piggy-bank', 'Savings', PiggyBank], ['laptop', 'Technology', Laptop],
  ['gift', 'Gift', Gift],
]
const palette = ['#10B981', '#047857', '#34D399', '#60A5FA', '#8B5CF6',
  '#F59E0B', '#F97316', '#EF4444', '#EC4899', '#64748B']

const iconMap = Object.fromEntries(iconOptions.map(([value, label, Icon]) => [value, { label, Icon }]))

function CategoryIcon({ icon, name }) {
  const entry = iconMap[icon]
  const Icon = entry?.Icon || Tag
  return <span className="category-icon" role="img" aria-label={`${name} icon`}><Icon size={20} aria-hidden="true" /></span>
}

function CategoryModal({ category, close, refresh }) {
  const editing = Boolean(category)
  const [name, setName] = useState(category?.name || '')
  const [type, setType] = useState(category?.type || 'EXPENSE')
  const [icon, setIcon] = useState(category?.icon && iconMap[category.icon] ? category.icon : 'tag')
  const [color, setColor] = useState(category?.color || palette[0])
  const [active, setActive] = useState(category?.active ?? true)
  const [error, setError] = useState('')
  const [fields, setFields] = useState({})
  const [busy, setBusy] = useState(false)
  const [uncertain, setUncertain] = useState(null)
  const lock = useRef(false)
  const mounted = useRef(true)
  useEffect(() => { mounted.current = true; return () => { mounted.current = false } }, [])

  async function submit(event) {
    event.preventDefault()
    if (lock.current || uncertain) return
    lock.current = true
    setBusy(true)
    setError('')
    setFields({})
    const payload = { name: name.trim(), type, icon, color, active }
    try {
      if (editing) await updateCategory(category.id, payload)
      else await createCategory(payload)
      if (mounted.current) {
        toast.success(editing ? 'Category updated.' : 'Category created.')
        refresh()
        close()
      }
    } catch (failure) {
      if (!mounted.current) return
      if (!failure.status || failure.status >= 500 || failure.status === 408) {
        setUncertain(payload)
      } else {
        setError(failure.message)
        setFields(failure.fieldErrors || {})
      }
    } finally {
      lock.current = false
      if (mounted.current) setBusy(false)
    }
  }

  async function reconcile() {
    setBusy(true)
    setError('')
    try {
      const rows = await getCategories()
      const listed = rows.find(row => row.id === category?.id)
      const match = editing
        ? uncertain.active
          ? listed && listed.name === uncertain.name && listed.type === uncertain.type &&
            listed.icon === uncertain.icon && listed.color === uncertain.color
          : !listed
        : rows.some(row => row.name === uncertain.name && row.type === uncertain.type)
      if (match) {
        toast.success(editing ? 'Category update confirmed.' : 'Category creation confirmed.')
        refresh()
        close()
      } else {
        setError(editing ? 'The category does not match the requested update.' : 'No matching category was found.')
      }
    } catch (failure) {
      setError(failure.message)
    } finally {
      setBusy(false)
    }
  }

  return <Modal open title={uncertain ? 'Check category status' : editing ? 'Edit category' : 'Add category'}
    onClose={() => { if (!busy) close() }} role={uncertain ? 'alertdialog' : 'dialog'}>
    {uncertain ? <div className="category-form">
      <p role="alert">RupeeFlow could not confirm the {editing ? 'update' : 'creation'} outcome. Check the category list before repeating the action.</p>
      {error && <p className="form-alert" role="alert">{error}</p>}
      <Button disabled={busy} onClick={reconcile}>Check category status</Button>
    </div> : <form className="category-form" onSubmit={submit}>
      <fieldset disabled={busy}>
        <Input label="Category name" value={name} onChange={event => setName(event.target.value)}
          required maxLength={100} error={fields.name} />
        <Select label="Type" value={type} onChange={event => setType(event.target.value)}
          disabled={editing} error={fields.type}>
          <option value="INCOME">Income</option><option value="EXPENSE">Expense</option>
        </Select>
        {editing && <small className="category-field-hint">Category type is locked to prevent conflicts with existing transactions.</small>}
        <fieldset className="icon-selector"><legend>Icon</legend>
          <div>{iconOptions.map(([value, label, Icon]) => <label key={value} className={icon === value ? 'selected' : ''}>
            <input type="radio" name="icon" value={value} checked={icon === value} onChange={() => setIcon(value)} />
            <Icon size={18} aria-hidden="true" /><span>{label}</span>
          </label>)}</div>
        </fieldset>
        <fieldset className="colour-selector"><legend>Colour</legend>
          <div>{palette.map(value => <label key={value} className={color === value ? 'selected' : ''} style={{ '--category-colour': value }}>
            <input type="radio" name="colour" value={value} checked={color === value} onChange={() => setColor(value)} />
            <span className="sr-only">{value}</span>
          </label>)}</div>
        </fieldset>
        {editing && <label className="active-toggle"><input type="checkbox" checked={active} onChange={event => setActive(event.target.checked)} />
          <span>Active for new transactions</span></label>}
      </fieldset>
      {error && <p className="form-alert" role="alert">{error}</p>}
      <Button type="submit" disabled={busy || !name.trim()}>{busy ? 'Saving…' : editing ? 'Save changes' : 'Create category'}</Button>
    </form>}
  </Modal>
}

export default function CategoriesPage() {
  const [categories, setCategories] = useState(null)
  const [error, setError] = useState('')
  const [filters, setFilters] = useState({ search: '', type: '', ownership: '' })
  const [modal, setModal] = useState(null)
  const [deleting, setDeleting] = useState(null)
  const [deleteBusy, setDeleteBusy] = useState(false)
  const [deleteError, setDeleteError] = useState('')
  const [uncertainDelete, setUncertainDelete] = useState(null)
  const [attempt, setAttempt] = useState(0)
  const deleteLock = useRef(false)

  useEffect(() => {
    const request = new AbortController()
    getCategories(request.signal).then(rows => {
      if (!request.signal.aborted) setCategories(rows)
    }).catch(failure => {
      if (!request.signal.aborted) setError(failure.message)
    })
    return () => request.abort()
  }, [attempt])

  function refresh() {
    setCategories(null)
    setError('')
    setAttempt(value => value + 1)
  }

  function clearFilters() {
    setFilters({ search: '', type: '', ownership: '' })
  }

  async function archiveCategory() {
    if (!deleting || deleteLock.current) return
    deleteLock.current = true
    setDeleteBusy(true)
    setDeleteError('')
    try {
      await deleteCategory(deleting.id)
      toast.success('Category archived.')
      setDeleting(null)
      refresh()
    } catch (failure) {
      if (!failure.status || failure.status >= 500 || failure.status === 408) {
        setUncertainDelete(deleting)
        setDeleting(null)
      } else {
        setDeleteError(failure.message)
      }
    } finally {
      deleteLock.current = false
      setDeleteBusy(false)
    }
  }

  async function reconcileDelete() {
    setDeleteBusy(true)
    setDeleteError('')
    try {
      const rows = await getCategories()
      if (!rows.some(row => row.id === uncertainDelete.id)) {
        toast.success('Category archival confirmed.')
        setUncertainDelete(null)
        refresh()
      } else {
        setDeleteError('The category is still active. It was not confirmed as archived.')
      }
    } catch (failure) {
      setDeleteError(failure.message)
    } finally {
      setDeleteBusy(false)
    }
  }

  const rows = categories || []
  const visible = rows.filter(category => {
    const matchesSearch = category.name.toLowerCase().includes(filters.search.trim().toLowerCase())
    const matchesType = !filters.type || category.type === filters.type
    const matchesOwnership = !filters.ownership ||
      (filters.ownership === 'DEFAULT' ? category.systemDefault : !category.systemDefault)
    return matchesSearch && matchesType && matchesOwnership
  })
  const incomeCount = rows.filter(category => category.type === 'INCOME').length
  const expenseCount = rows.filter(category => category.type === 'EXPENSE').length

  return <div className="categories-page">
    <div className="categories-header">
      <div><h1>Categories</h1><p>Organize your income and expenses.</p></div>
      <Button onClick={() => setModal({})}><Plus size={16} />Add Category</Button>
    </div>
    {categories && <section className="category-summary" aria-label="Category summary">
      <Card><span>Active categories</span><strong>{rows.length}</strong><small>Active collection only</small></Card>
      <Card><span>Income categories</span><strong className="positive">{incomeCount}</strong><small>Active income categories</small></Card>
      <Card><span>Expense categories</span><strong className="negative">{expenseCount}</strong><small>Active expense categories</small></Card>
    </section>}
    <Card className="category-toolbar">
      <div className="category-search"><Input label="Search categories" value={filters.search}
        onChange={event => setFilters(previous => ({ ...previous, search: event.target.value }))} placeholder="Category name" /><Search size={17} aria-hidden="true" /></div>
      <Select label="Type" value={filters.type} onChange={event => setFilters(previous => ({ ...previous, type: event.target.value }))}>
        <option value="">All categories</option><option value="INCOME">Income</option><option value="EXPENSE">Expense</option>
      </Select>
      <Select label="Ownership" value={filters.ownership} onChange={event => setFilters(previous => ({ ...previous, ownership: event.target.value }))}>
        <option value="">Default and custom</option><option value="DEFAULT">Default</option><option value="CUSTOM">Custom</option>
      </Select>
      <div className="clear-category-filters"><Button variant="quiet" onClick={clearFilters}><X size={15} />Clear Filters</Button></div>
    </Card>

    {!categories ? error ? <ErrorState title="Could not load categories" onRetry={refresh}>{error}</ErrorState> :
      <Card><Loader label="Loading categories…" /></Card> :
      visible.length ? <div className="category-grid">{visible.map(category => {
        const income = category.type === 'INCOME'
        const custom = !category.systemDefault
        return <Card key={category.id} className="category-card">
          <div className="category-card-top">
            <span className="category-colour" style={{ '--category-colour': category.color || (income ? '#10B981' : '#64748B') }}>
              <CategoryIcon icon={category.icon} name={category.name} />
            </span>
            {custom ? <span className="category-classification">Custom</span> : <span className="category-classification">Default</span>}
          </div>
          <h2>{category.name}</h2>
          <div className="category-meta">
            <span className={income ? 'positive' : 'negative'}>{income ? <ArrowDownLeft size={14} /> : <ArrowUpRight size={14} />}{income ? 'Income' : 'Expense'}</span>
            <span>Active</span>
          </div>
          {custom && <div className="category-actions">
            <Button variant="quiet" onClick={() => setModal(category)} aria-label={`Edit ${category.name}`}><Pencil size={15} />Edit</Button>
            <Button variant="quiet" onClick={() => setDeleting(category)} aria-label={`Archive ${category.name}`}><Trash2 size={15} />Archive</Button>
          </div>}
        </Card>
      })}</div> : <Card><EmptyState title="No categories found">Try changing your search or filters.</EmptyState></Card>}

    {modal && <CategoryModal category={modal.id ? modal : null} close={() => setModal(null)} refresh={refresh} />}
    {deleting && <ConfirmDialog open title="Archive category?" confirmLabel={deleteBusy ? 'Archiving…' : 'Archive category'}
      onCancel={() => { if (!deleteBusy) { setDeleting(null); setDeleteError('') } }} onConfirm={archiveCategory}>
      Archive <strong>{deleting.name}</strong>? It will no longer be available for new transactions. Existing transactions remain readable.
      {deleteError && <span className="form-alert" role="alert">{deleteError}</span>}
    </ConfirmDialog>}
    {uncertainDelete && <ConfirmDialog open title="Check archival status" confirmLabel={deleteBusy ? 'Checking…' : 'Check category'}
      onCancel={() => setUncertainDelete(null)} onConfirm={reconcileDelete}>
      RupeeFlow could not confirm whether <strong>{uncertainDelete.name}</strong> was archived. It will not be archived again automatically.
      {deleteError && <span className="form-alert" role="alert">{deleteError}</span>}
    </ConfirmDialog>}
  </div>
}
