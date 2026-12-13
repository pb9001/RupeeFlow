import { api } from './api'

export async function createTransaction(fields) {
  const { data } = await api.post('/transactions', fields)
  if (!data?.id) throw new Error('Could not confirm the recorded transaction.')
  return data
}

export async function getTransactions(params = {}) {
  const { data } = await api.get('/transactions', { params })
  if (!Array.isArray(data?.content) || !Number.isFinite(data?.totalElements)) {
    throw new Error('RupeeFlow returned an unreadable transaction list.')
  }
  return data
}

export async function getTransaction(id) {
  const { data } = await api.get(`/transactions/${id}`)
  return data
}

export async function updateTransaction(id, fields) {
  const { data } = await api.put(`/transactions/${id}`, fields)
  if (!data?.id) throw new Error('Could not confirm the updated transaction.')
  return data
}

export async function deleteTransaction(id) {
  await api.delete(`/transactions/${id}`)
}

export async function getAllTransactions(filters = {}) {
  const size = 100
  let page = 0
  let totalPages = 1
  const rows = []
  while (page < totalPages) {
    const data = await getTransactions({ ...filters, page, size, sort: 'transactionDate' })
    rows.push(...data.content)
    totalPages = data.totalPages
    page += 1
  }
  return rows
}

export async function checkTransactions(fields) {
  const { data } = await api.get('/transactions', { params: { type: fields.type, categoryId: fields.categoryId,
    from: fields.transactionDate, to: fields.transactionDate, size: 100, sort: 'id' } })
  return data.content.filter(row => row.amount === fields.amount &&
    (row.incomeSourceId ?? null) === fields.incomeSourceId && (row.description || null) === fields.description)
}
