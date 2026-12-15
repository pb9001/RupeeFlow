import { useEffect, useState } from 'react'
import { Plus, CalendarDays, Check, History } from 'lucide-react'
import toast from 'react-hot-toast'
import { Button } from '../../../components/common/Button'
import { Card } from '../../../components/common/Card'
import { Modal } from '../../../components/common/Modal'
import { ConfirmDialog } from '../../../components/common/ConfirmDialog'
import { EmptyState } from '../../../components/common/EmptyState'
import { ErrorState } from '../../../components/common/ErrorState'
import { Loader } from '../../../components/common/Loader'
import { Input } from '../../../components/forms/Input'
import { Select } from '../../../components/forms/Select'
import { getBills, getBillPaymentHistory, createBill, updateBill, deactivateBill, payBill } from '../../../services/billApi'
import { getCategories } from '../../../services/categoryApi'
import { formatCurrency, formatDate } from '../../../utils/format'
import { todayInIndia } from '../../../utils/indiaDate'
import '../../../styles/finance-pages.css'

function dueLabel(bill) {
  if (!bill.active) return 'Inactive'
  if (bill.dueStatus === 'OVERDUE') return `Overdue by ${bill.daysOverdue} day${bill.daysOverdue === 1 ? '' : 's'}`
  if (bill.dueStatus === 'DUE_TODAY') return 'Due today'
  return `Due in ${bill.daysUntilDue} day${bill.daysUntilDue === 1 ? '' : 's'}`
}

export default function BillsPage() {
  const [rows, setRows] = useState(null)
  const [categories, setCategories] = useState([])
  const [error, setError] = useState('')
  const [attempt, setAttempt] = useState(0)
  const [modal, setModal] = useState(null)
  const [deleting, setDeleting] = useState(null)
  const [paymentConfirm, setPaymentConfirm] = useState(null)
  const [history, setHistory] = useState(null)
  const [busy, setBusy] = useState(false)

  useEffect(() => {
    const controller = new AbortController()
    Promise.all([getBills(controller.signal), getCategories(controller.signal)])
      .then(([billRows, categoryRows]) => {
        if (!controller.signal.aborted) {
          setRows(billRows)
          setCategories(categoryRows)
        }
      })
      .catch(loadError => {
        if (!controller.signal.aborted) setError(loadError.message)
      })
    return () => controller.abort()
  }, [attempt])

  useEffect(() => {
    if (!history?.bill) return undefined
    const controller = new AbortController()
    getBillPaymentHistory(history.bill.id, controller.signal)
      .then(items => {
        if (!controller.signal.aborted) setHistory(current => ({ ...current, items, loading: false }))
      })
      .catch(loadError => {
        if (!controller.signal.aborted) setHistory(current => ({ ...current, loading: false, error: loadError.message }))
      })
    return () => controller.abort()
  }, [history?.bill, history?.retry])

  const refresh = () => {
    setRows(null)
    setError('')
    setAttempt(value => value + 1)
  }

  async function save(event) {
    event.preventDefault()
    if (busy) return
    setBusy(true)
    setError('')
    try {
      const form = event.currentTarget
      const fields = {
        name: form.name.value.trim(),
        categoryId: Number(form.categoryId.value),
        amount: Number(form.amount.value),
        frequency: form.frequency.value,
        nextDueDate: form.nextDueDate.value,
        reminderDays: Number(form.reminderDays.value),
        active: form.active.value === 'true',
      }
      if (modal.id) await updateBill(modal.id, fields)
      else await createBill(fields)
      toast.success('Bill saved.')
      setModal(null)
      refresh()
    } catch (saveError) {
      setError(saveError.message)
    } finally {
      setBusy(false)
    }
  }

  async function recordPayment() {
    if (busy || !paymentConfirm) return
    setBusy(true)
    setError('')
    try {
      await payBill(paymentConfirm.id, { dueDate: paymentConfirm.nextDueDate })
      toast.success('Payment recorded as one expense transaction.')
      setPaymentConfirm(null)
      refresh()
    } catch (paymentError) {
      setError(paymentError.message)
    } finally {
      setBusy(false)
    }
  }

  async function remove() {
    if (busy) return
    setBusy(true)
    setError('')
    try {
      await deactivateBill(deleting.id)
      toast.success('Bill deactivated. Payment history is preserved.')
      setDeleting(null)
      refresh()
    } catch (deleteError) {
      setError(deleteError.message)
    } finally {
      setBusy(false)
    }
  }

  const active = rows?.filter(bill => bill.active) || []
  const upcoming = active.filter(bill => bill.dueStatus !== 'UPCOMING' || bill.daysUntilDue <= 30)
  const dueTotal = upcoming.reduce((total, bill) => total + Number(bill.amount), 0)
  const overdueCount = active.filter(bill => bill.dueStatus === 'OVERDUE').length

  return <div className="finance-page">
    <div className="finance-header"><div><h1>Recurring Bills</h1><p>Track due dates, upcoming obligations and recorded payments.</p></div>
      <Button onClick={() => setModal({})}><Plus size={16} />Add Bill</Button></div>
    {error && <p className="form-alert" role="alert">{error}</p>}
    {!rows ? error ? <ErrorState title="Could not load bills" onRetry={refresh}>{error}</ErrorState> : <Card><Loader label="Loading bills…" /></Card> : <>
      <section className="finance-summary">
        <Card><span>Active bills</span><strong>{active.length}</strong></Card>
        <Card><span>Upcoming obligations (30-day window + overdue)</span><strong>{formatCurrency(dueTotal)}</strong><small>Planning only; unpaid bills are not expenses.</small></Card>
        <Card><span>Overdue bills</span><strong>{overdueCount}</strong></Card>
      </section>
      {rows.length ? <div className="finance-grid">{rows.map(bill => <Card key={bill.id} className="finance-card">
        <div className="finance-card-top"><span className="finance-icon"><CalendarDays size={20} /></span>
          <span className={`bill-due-status bill-due-${bill.dueStatus?.toLowerCase()}`}>{dueLabel(bill)}</span></div>
        <h2>{bill.name}</h2><p>{bill.frequency.toLowerCase()} · Reminder {bill.reminderDays} days before</p>
        <strong>{formatCurrency(bill.amount)}</strong><small>Next due {formatDate(bill.nextDueDate)}</small>
        <div className="finance-actions">
          <Button variant="quiet" disabled={!bill.active || busy} onClick={() => setPaymentConfirm(bill)}><Check size={14} />Record payment</Button>
          <Button variant="quiet" disabled={busy} onClick={() => setHistory({ bill, items: null, retry: 0, loading: true })}><History size={14} />History</Button>
          <Button variant="quiet" disabled={busy} onClick={() => setModal(bill)}>Edit</Button>
          <Button variant="quiet" disabled={!bill.active || busy} onClick={() => setDeleting(bill)}>Deactivate</Button>
        </div>
      </Card>)}</div> : <Card><EmptyState title="No recurring bills yet">Add a bill to track upcoming payment dates.</EmptyState></Card>}
    </>}

    {modal && <Modal open title={modal.id ? 'Edit bill' : 'Add bill'} onClose={() => !busy && setModal(null)}>
      <form className="finance-form" onSubmit={save}>
        <fieldset disabled={busy}>
          <Input label="Bill name" name="name" defaultValue={modal.name || ''} maxLength={100} required />
          <Select label="Expense category" name="categoryId" defaultValue={modal.categoryId || ''} required>
            <option value="">Choose category</option>{categories.filter(category => category.active && category.type === 'EXPENSE').map(category => <option key={category.id} value={category.id}>{category.name}</option>)}
          </Select>
          <div className="finance-form-grid">
            <Input label="Amount (₹)" name="amount" type="number" min="0.01" step="0.01" defaultValue={modal.amount || ''} required />
            <Select label="Frequency" name="frequency" defaultValue={modal.frequency || 'MONTHLY'}>
              <option value="WEEKLY">Weekly</option><option value="MONTHLY">Monthly</option><option value="QUARTERLY">Quarterly</option><option value="YEARLY">Yearly</option>
            </Select>
          </div>
          <div className="finance-form-grid">
            <Input label="Next due date" name="nextDueDate" type="date" defaultValue={modal.nextDueDate || todayInIndia()} required />
            <Input label="Reminder days (0–60)" name="reminderDays" type="number" min="0" max="60" defaultValue={modal.reminderDays ?? 0} required />
          </div>
          <Select label="Status" name="active" defaultValue={modal.active === false ? 'false' : 'true'}>
            <option value="true">Active</option><option value="false">Inactive</option>
          </Select>
        </fieldset>
        {error && <p className="form-alert" role="alert">{error}</p>}
        <Button type="submit" disabled={busy}>{busy ? 'Saving…' : 'Save bill'}</Button>
      </form>
    </Modal>}

    {history && <Modal open title={`Payment history: ${history.bill.name}`} onClose={() => setHistory(null)}>
      {history.loading ? <Loader label="Loading payment history…" /> : history.error ?
        <ErrorState title="Could not load payment history" onRetry={() => setHistory(current => ({ ...current, retry: current.retry + 1, loading: true, error: '' }))}>{history.error}</ErrorState> :
        history.items?.length ? <div className="contribution-list">{history.items.map(payment => <div key={payment.id}>
          <span><strong>{formatCurrency(payment.amount)}</strong><small>Billing occurrence: {formatDate(payment.dueDate)} · Expense date: {formatDate(payment.transactionDate)}</small></span>
          <small>Expense #{payment.transactionId}</small>
        </div>)}</div> : <EmptyState title="No payments recorded">Recorded bill payments will appear here. Unpaid bills remain planning information.</EmptyState>}
      <Button variant="secondary" onClick={() => setHistory(null)}>Close</Button>
    </Modal>}

    {deleting && <ConfirmDialog open title="Deactivate bill?" busy={busy} onCancel={() => !busy && setDeleting(null)} onConfirm={remove} confirmLabel="Deactivate">
      Deactivate <strong>{deleting.name}</strong>? Existing payment history and expense transactions will be preserved.
    </ConfirmDialog>}
    {paymentConfirm && <ConfirmDialog open title="Record bill payment?" busy={busy} onCancel={() => !busy && setPaymentConfirm(null)} onConfirm={recordPayment} confirmLabel="Record payment">
      This records one expense of <strong>{formatCurrency(paymentConfirm.amount)}</strong> for the due occurrence on {formatDate(paymentConfirm.nextDueDate)}. Continue only if this payment has been made.
    </ConfirmDialog>}
  </div>
}
