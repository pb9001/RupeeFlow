import { useEffect, useRef, useState } from 'react'
import toast from 'react-hot-toast'
import { Modal } from '../common/Modal'
import { Button } from '../common/Button'
import { ResourceView } from '../common/ResourceView'
import { Input } from './Input'
import { Select } from './Select'
import { useResource } from '../../hooks/useResource'
import { getCategories } from '../../services/categoryApi'
import { getIncomeSources } from '../../services/profileApi'
import { checkTransactions, createTransaction, getTransaction, updateTransaction } from '../../services/transactionApi'
import { todayInIndia } from '../../utils/indiaDate'
import { formatCurrency } from '../../utils/format'

export function QuickTransaction({ initialType = 'EXPENSE', transaction = null, close, refresh }) {
  const editing = Boolean(transaction)
  const [type, setType] = useState(transaction?.type || initialType)
  const [error, setError] = useState('')
  const [fields, setFields] = useState({})
  const [busy, setBusy] = useState(false)
  const [uncertain, setUncertain] = useState(null)
  const [checked, setChecked] = useState(null)
  const locked = useRef(false)
  const mounted = useRef(true)
  useEffect(() => { mounted.current = true; return () => { mounted.current = false } }, [])
  const categories = useResource(getCategories)
  const sources = useResource(type === 'INCOME' ? getIncomeSources : null)
  const options = categories.data?.filter(item => item.active && item.type === type) || []

  async function submit(event) {
    event.preventDefault()
    if (locked.current || uncertain) return
    const data = new FormData(event.currentTarget)
    const payload = { type, amount: Number(data.get('amount')), categoryId: Number(data.get('categoryId')),
      transactionDate: data.get('transactionDate'), description: data.get('description')?.trim() || null,
      incomeSourceId: type === 'INCOME' && data.get('incomeSourceId') ? Number(data.get('incomeSourceId')) : null }
    locked.current = true
    setBusy(true)
    setFields({})
    setError('')
    try {
      if (editing) await updateTransaction(transaction.id, payload)
      else await createTransaction(payload)
      if (mounted.current) {
        refresh()
        toast.success(editing ? 'Transaction updated.' : 'Transaction recorded.')
        close()
      }
    } catch (failure) {
      if (!mounted.current) return
      if (!failure.status || failure.status >= 500 || failure.status === 408) {
        setUncertain({ ...payload, id: transaction?.id })
        refresh()
      } else {
        setError(failure.message)
        setFields(failure.fieldErrors || {})
      }
    } finally {
      locked.current = false
      if (mounted.current) setBusy(false)
    }
  }

  async function check() {
    setBusy(true)
    setError('')
    try {
      const rows = editing ? await reconcileUpdate(uncertain) : await checkTransactions(uncertain)
      if (mounted.current) {
        setChecked(rows)
        if (rows.length) refresh()
      }
    } catch (failure) {
      if (mounted.current) setError(failure.message)
    } finally {
      if (mounted.current) setBusy(false)
    }
  }

  async function reconcileUpdate(fields) {
    try {
      const row = await getTransaction(fields.id)
      const matches = row.amount === fields.amount &&
        row.categoryId === fields.categoryId &&
        row.type === fields.type &&
        row.transactionDate === fields.transactionDate &&
        (row.incomeSourceId ?? null) === fields.incomeSourceId &&
        (row.description || null) === fields.description
      return matches ? [row] : []
    } catch (failure) {
      if (failure.status === 404) return []
      throw failure
    }
  }

  return <Modal open title={uncertain ? 'Check transaction status' : editing ? 'Edit transaction' : 'Add transaction'} onClose={() => { if (!locked.current) close() }}>
    {uncertain ? <div className="quick-form">
      <p role="alert">RupeeFlow could not confirm the {editing ? 'update' : 'save'} outcome. Check your records before repeating this action.</p>
      <p>{formatCurrency(uncertain.amount)} · {uncertain.transactionDate}</p>
      {checked !== null && <p role="status">{checked.length ? `Found ${checked.length} matching recorded transaction(s) for this date.` :
        editing ? 'The transaction could not be matched to the requested update.' : 'No match in the latest 100 entries for this date, type and category. The request may still be processing.'}</p>}
      {error && <p role="alert">{error}</p>}<Button disabled={busy} onClick={check}>Check recorded entries</Button>
    </div> : <form className="quick-form" onSubmit={submit}>
      <fieldset disabled={busy}>
        <Select label="Transaction type" name="type" value={type} onChange={e => { setType(e.target.value); setFields({}); setError('') }}>
          <option value="INCOME">Income</option><option value="EXPENSE">Expense</option></Select>
        <Input name="amount" label="Amount (₹)" type="number" min="0.01" max="9999999999999.99" step="0.01" required inputMode="decimal" defaultValue={transaction?.amount} error={fields.amount} />
        <ResourceView resource={categories} label="categories">{() => <Select key={type} name="categoryId" label="Category" required defaultValue={transaction?.categoryId || ''} error={fields.categoryId}
          hint={options.length ? undefined : 'There are no active categories for this transaction type.'}>
          <option value="">Choose category</option>{options.map(c => <option key={c.id} value={c.id}>{c.name}</option>)}</Select>}</ResourceView>
        <Input type="date" label="Transaction date" name="transactionDate" required defaultValue={transaction?.transactionDate || todayInIndia()} error={fields.transactionDate} />
        {type === 'INCOME' && <ResourceView resource={sources} label="income sources">{items => <Select label="Income source (optional)" name="incomeSourceId" defaultValue={transaction?.incomeSourceId || ''} error={fields.incomeSourceId}>
          <option value="">None</option>{items.filter(s => s.active).map(s => <option key={s.id} value={s.id}>{s.sourceName}</option>)}</Select>}</ResourceView>}
        <Input name="description" label="Description (optional)" maxLength={255} defaultValue={transaction?.description || ''} error={fields.description} />
      </fieldset>
      {error && <p className="form-alert" role="alert">{error}</p>}
      <Button type="submit" disabled={busy || !options.length}>{busy ? 'Saving…' : 'Save transaction'}</Button>
    </form>}
  </Modal>
}
