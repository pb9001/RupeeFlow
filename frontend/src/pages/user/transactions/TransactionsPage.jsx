import { useEffect, useRef, useState } from 'react'
import { Link } from 'react-router-dom'
import { useOutletContext } from 'react-router-dom'
import { ArrowDownLeft, ArrowUpRight, Pencil, Plus, Search, Trash2, X } from 'lucide-react'
import toast from 'react-hot-toast'
import { Button } from '../../../components/common/Button'
import { Card } from '../../../components/common/Card'
import { ConfirmDialog } from '../../../components/common/ConfirmDialog'
import { EmptyState } from '../../../components/common/EmptyState'
import { ErrorState } from '../../../components/common/ErrorState'
import { Loader } from '../../../components/common/Loader'
import { QuickTransaction } from '../../../components/forms/QuickTransaction'
import { Input } from '../../../components/forms/Input'
import { Select } from '../../../components/forms/Select'
import { getCategories } from '../../../services/categoryApi'
import { deleteTransaction, getAllTransactions, getTransaction, getTransactions } from '../../../services/transactionApi'
import { formatCurrency, formatDate } from '../../../utils/format'
import '../../../styles/transactions.css'

const sortOptions = [
  ['transactionDate', 'Date'],
  ['amount', 'Amount'],
  ['description', 'Description'],
  ['type', 'Type'],
  ['id', 'Newest record'],
]

function filtersToParams(filters) {
  const params = {}
  if (filters.type) params.type = filters.type
  if (filters.categoryId) params.categoryId = Number(filters.categoryId)
  if (filters.from) params.from = filters.from
  if (filters.to) params.to = filters.to
  if (filters.search.trim()) params.search = filters.search.trim()
  return params
}

function TransactionSummary({ rows, filters }) {
  const income = rows.filter(row => row.type === 'INCOME').reduce((sum, row) => sum + Math.round(row.amount * 100), 0) / 100
  const expenses = rows.filter(row => row.type === 'EXPENSE').reduce((sum, row) => sum + Math.round(row.amount * 100), 0) / 100
  const active = filters.type || filters.categoryId || filters.from || filters.to || filters.search.trim()
  const period = filters.from || filters.to
    ? `${filters.from ? formatDate(filters.from) : 'First record'} – ${filters.to ? formatDate(filters.to) : 'Latest record'}`
    : 'All matching records'
  return <section className="transaction-summary" aria-label="Transaction summary">
    <Card><span>Filtered total income</span><strong className="positive">{formatCurrency(income)}</strong></Card>
    <Card><span>Filtered total expenses</span><strong className="negative">{formatCurrency(expenses)}</strong></Card>
    <Card><span>Filtered net cash flow</span><strong className={income - expenses >= 0 ? 'positive' : 'negative'}>{formatCurrency(income - expenses)}</strong></Card>
    <p className="transaction-period">{period}{active ? ' · Filtered records' : ' · Complete transaction history'}</p>
  </section>
}

export default function TransactionsPage() {
  const { revision, openTransaction } = useOutletContext()
  const [filters, setFilters] = useState({ search: '', type: '', categoryId: '', from: '', to: '' })
  const [sort, setSort] = useState('transactionDate')
  const [page, setPage] = useState(0)
  const [size, setSize] = useState(20)
  const [list, setList] = useState(null)
  const [summaryRows, setSummaryRows] = useState(null)
  const [summaryError, setSummaryError] = useState('')
  const [categories, setCategories] = useState(null)
  const [categoriesError, setCategoriesError] = useState('')
  const [categoryBusy, setCategoryBusy] = useState(true)
  const [editing, setEditing] = useState(null)
  const [deleting, setDeleting] = useState(null)
  const [deleteBusy, setDeleteBusy] = useState(false)
  const [deleteError, setDeleteError] = useState('')
  const [uncertainDelete, setUncertainDelete] = useState(null)
  const [refreshRevision, setRefreshRevision] = useState(0)
  const deleteLock = useRef(false)

  useEffect(() => {
    const request = new AbortController()
    getCategories(request.signal).then(rows => {
      if (!request.signal.aborted) setCategories(rows)
    }).catch(error => {
      if (!request.signal.aborted) setCategoriesError(error.message)
    }).finally(() => {
      if (!request.signal.aborted) setCategoryBusy(false)
    })
    return () => request.abort()
  }, [])

  useEffect(() => {
    const timer = window.setTimeout(() => setPage(0), 250)
    return () => window.clearTimeout(timer)
  }, [filters.search])

  useEffect(() => {
    const request = new AbortController()
    const params = { ...filtersToParams(filters), page, size, sort }
    getTransactions({ ...params }).then(data => {
      if (!request.signal.aborted) setList(data)
    }).catch(error => {
      if (!request.signal.aborted) setList({ error: error.message })
    })
    return () => request.abort()
  }, [filters, page, size, sort, revision, refreshRevision])

  useEffect(() => {
    const request = new AbortController()
    getAllTransactions(filtersToParams(filters)).then(rows => {
      if (!request.signal.aborted) setSummaryRows(rows)
    }).catch(error => {
      if (!request.signal.aborted) setSummaryError(error.message)
    })
    return () => request.abort()
  }, [filters, revision, refreshRevision])

  function refresh() {
    setRefreshRevision(value => value + 1)
  }

  function updateFilter(name, value) {
    setList(null)
    setFilters(previous => ({ ...previous, [name]: value }))
  }

  function clearFilters() {
    setList(null)
    setSummaryRows(null)
    setSummaryError('')
    setPage(0)
    setFilters({ search: '', type: '', categoryId: '', from: '', to: '' })
  }

  async function confirmDelete() {
    if (!deleting || deleteLock.current) return
    deleteLock.current = true
    setDeleteBusy(true)
    setDeleteError('')
    try {
      await deleteTransaction(deleting.id)
      toast.success('Transaction deleted.')
      setDeleting(null)
      refresh()
    } catch (error) {
      if (!error.status || error.status >= 500 || error.status === 408) {
        setUncertainDelete(deleting)
        setDeleting(null)
      } else {
        setDeleteError(error.message)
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
      await getTransaction(uncertainDelete.id)
      setDeleteError('The transaction is still present. It was not confirmed as deleted.')
    } catch (error) {
      if (error.status === 404) {
        toast.success('Deletion confirmed.')
        setUncertainDelete(null)
        refresh()
      } else {
        setDeleteError(error.message)
      }
    } finally {
      setDeleteBusy(false)
    }
  }

  const activeCategories = (categories || []).filter(category => category.active &&
    (!filters.type || category.type === filters.type))
  const rows = list?.content || []
  const totalPages = list?.totalPages || 0

  return <div className="transactions-page">
    <div className="transactions-header">
      <div><h1>Transactions</h1><p>Manage your income and expenses. Borrowed and lent money is tracked separately.</p></div>
      <div className="actions"><Link className="button button--secondary" to="/money?kind=BORROWED">Borrowed money</Link><Link className="button button--secondary" to="/money?kind=LENT">Lent money</Link>
        <Button onClick={() => openTransaction('EXPENSE')}><Plus size={16} />Add transaction</Button></div>
    </div>

    {summaryError ? <ErrorState title="Could not calculate transaction totals" onRetry={refresh}>{summaryError}</ErrorState> :
      summaryRows ? <TransactionSummary rows={summaryRows} filters={filters} /> :
      <Card><Loader label="Calculating transaction totals…" /></Card>}

    <Card className="transaction-toolbar">
      <div className="transaction-search">
        <Input label="Search transactions" value={filters.search} onChange={event => updateFilter('search', event.target.value)}
          placeholder="Description" /><Search size={17} aria-hidden="true" />
      </div>
      <Select label="Type" value={filters.type} onChange={event => {
        setList(null)
        setFilters(previous => ({ ...previous, type: event.target.value, categoryId: '' }))
      }}>
        <option value="">All types</option><option value="INCOME">Income</option><option value="EXPENSE">Expense</option>
      </Select>
      <Select label="Category" value={filters.categoryId} onChange={event => updateFilter('categoryId', event.target.value)} disabled={categoryBusy}>
        <option value="">All categories</option>{activeCategories.map(category => <option key={category.id} value={category.id}>{category.name}</option>)}
      </Select>
      <Input type="date" label="From" value={filters.from} onChange={event => updateFilter('from', event.target.value)} />
      <Input type="date" label="To" value={filters.to} onChange={event => updateFilter('to', event.target.value)} />
      <Select label="Sort by" value={sort} onChange={event => { setList(null); setSort(event.target.value) }}>
        {sortOptions.map(([value, label]) => <option key={value} value={value}>{label}</option>)}
      </Select>
      <div className="clear-filters"><Button variant="quiet" onClick={clearFilters}><X size={15} />Clear Filters</Button></div>
      {categoriesError && <p className="form-alert" role="alert">{categoriesError}</p>}
    </Card>

    <Card className="transaction-list-card">
      {!list ? <Loader label="Loading transactions…" /> :
        list.error ? <ErrorState title="Could not load transactions" onRetry={refresh}>{list.error}</ErrorState> :
        !rows.length ? <EmptyState title="No transactions found">Add a transaction or clear the filters to see records.</EmptyState> :
        <>
          <div className="transaction-table-wrap">
            <table className="transaction-table">
              <thead><tr><th>Description</th><th>Category</th><th>Type</th><th>Amount</th><th>Date</th><th><span className="sr-only">Actions</span></th></tr></thead>
              <tbody>{rows.map(row => {
                const income = row.type === 'INCOME'
                return <tr key={row.id}>
                  <td><strong>{row.description || 'No description'}</strong>{row.incomeSourceName && <small>Income source: {row.incomeSourceName}</small>}</td>
                  <td>{row.categoryName}</td>
                  <td><span className={`transaction-type ${income ? 'positive' : 'negative'}`}>{income ? <ArrowDownLeft size={14} /> : <ArrowUpRight size={14} />}{income ? 'Income' : 'Expense'}</span></td>
                  <td className={income ? 'positive' : 'negative'}>{income ? '+' : '−'}{formatCurrency(row.amount)}</td>
                  <td>{formatDate(row.transactionDate)}</td>
                  <td><div className="transaction-actions"><Button variant="quiet" aria-label={`Edit ${row.description || row.categoryName}`} onClick={() => setEditing(row)}><Pencil size={16} /></Button>
                    <Button variant="quiet" aria-label={`Delete ${row.description || row.categoryName}`} onClick={() => setDeleting(row)}><Trash2 size={16} /></Button></div></td>
                </tr>
              })}</tbody>
            </table>
          </div>
          <ul className="transaction-cards" aria-label="Transactions">{rows.map(row => {
            const income = row.type === 'INCOME'
            return <li key={row.id}><div><span className={`tx-icon ${income ? 'positive' : 'negative'}`}>{income ? <ArrowDownLeft size={18} /> : <ArrowUpRight size={18} />}</span>
              <div><strong>{row.description || 'No description'}</strong><small>{row.categoryName} · {formatDate(row.transactionDate)}</small>
                {row.incomeSourceName && <small>Income source: {row.incomeSourceName}</small>}</div></div>
              <b className={income ? 'positive' : 'negative'}>{income ? '+' : '−'}{formatCurrency(row.amount)}</b>
              <div className="transaction-actions"><Button variant="quiet" onClick={() => setEditing(row)}><Pencil size={15} />Edit</Button>
                <Button variant="quiet" onClick={() => setDeleting(row)}><Trash2 size={15} />Delete</Button></div>
            </li>
          })}</ul>
        </>}

      {list && !list.error && list.totalElements > 0 && <div className="transaction-pagination">
        <label>Rows<select value={size} onChange={event => { setSize(Number(event.target.value)); setPage(0) }}><option value="10">10</option><option value="20">20</option><option value="50">50</option><option value="100">100</option></select></label>
        <span>{page * size + 1}–{Math.min((page + 1) * size, list.totalElements)} of {list.totalElements}</span>
        <div><Button variant="secondary" disabled={page === 0} onClick={() => setPage(value => value - 1)}>Previous</Button>
          <Button variant="secondary" disabled={page + 1 >= totalPages} onClick={() => setPage(value => value + 1)}>Next</Button></div>
      </div>}
    </Card>

    {editing && <QuickTransaction initialType={editing.type} transaction={editing} close={() => setEditing(null)} refresh={refresh} />}
    {deleting && <ConfirmDialog open title="Delete transaction?" confirmLabel={deleteBusy ? 'Deleting…' : 'Delete transaction'} onCancel={() => { if (!deleteBusy) { setDeleting(null); setDeleteError('') } }}
      onConfirm={confirmDelete}>
      Delete <strong>{deleting.description || deleting.categoryName}</strong> for {formatCurrency(deleting.amount)}? This affects your financial totals. Linked bill or split transactions cannot be deleted.
      {deleteError && <span className="form-alert" role="alert">{deleteError}</span>}
    </ConfirmDialog>}
    {uncertainDelete && <ConfirmDialog open title="Check deletion status" confirmLabel={deleteBusy ? 'Checking…' : 'Check transaction'} onCancel={() => setUncertainDelete(null)} onConfirm={reconcileDelete}>
      RupeeFlow could not confirm whether <strong>{uncertainDelete.description || uncertainDelete.categoryName}</strong> was deleted. It will not be deleted again automatically.
      {deleteError && <span className="form-alert" role="alert">{deleteError}</span>}
    </ConfirmDialog>}
  </div>
}
