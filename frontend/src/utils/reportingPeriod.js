export const reportingPeriods = [
  { value: 'last12Months', label: 'Last 12 months' },
  { value: 'currentMonth', label: 'Current month' },
  { value: 'previousMonth', label: 'Previous month' },
  { value: 'currentQuarter', label: 'Current quarter' },
  { value: 'currentYear', label: 'Current year' },
  { value: 'custom', label: 'Custom range' },
]

function dateValue(value) {
  const [year, month, day] = value.split('-').map(Number)
  return new Date(Date.UTC(year, month - 1, day))
}

function isoDate(value) {
  return value.toISOString().slice(0, 10)
}

export function getReportingPeriodRange(period, today) {
  const end = dateValue(today)
  const year = end.getUTCFullYear()
  const month = end.getUTCMonth()
  let start

  switch (period) {
    case 'last12Months':
      start = new Date(Date.UTC(year, month - 11, 1))
      break
    case 'currentMonth':
      start = new Date(Date.UTC(year, month, 1))
      break
    case 'previousMonth':
      start = new Date(Date.UTC(year, month - 1, 1))
      end.setUTCDate(0)
      break
    case 'currentQuarter':
      start = new Date(Date.UTC(year, Math.floor(month / 3) * 3, 1))
      break
    case 'currentYear':
      start = new Date(Date.UTC(year, 0, 1))
      break
    default:
      return null
  }
  return { from: isoDate(start), to: isoDate(end) }
}

export function matchingReportingPeriod(from, to, today) {
  const match = reportingPeriods.find(({ value }) => {
    if (value === 'custom') return false
    const range = getReportingPeriodRange(value, today)
    return range.from === from && range.to === to
  })
  return match?.value || 'custom'
}
