const currency = new Intl.NumberFormat('en-IN', { style: 'currency', currency: 'INR' })
const date = new Intl.DateTimeFormat('en-IN', { dateStyle: 'medium', timeZone: 'Asia/Kolkata' })

export function formatCurrency(amount) {
  return typeof amount === 'number' && Number.isFinite(amount) ? currency.format(amount) : '—'
}

export function formatDate(value) {
  if (value == null || value === '') return '—'
  const parsed = new Date(value)
  return Number.isNaN(parsed.getTime()) ? '—' : date.format(parsed)
}
