import { amountReader, listReader } from './financialReads'

export const getSummary = amountReader('/dashboard/summary', [
  'periodIncome', 'periodExpenses', 'periodNetCashFlow', 'periodSavingsContributions',
  'currentCashBalance', 'currentAllocatedSavings', 'currentAvailableCash',
])
export const getRecentTransactions = listReader('/dashboard/recent-transactions')
export const getSpending = listReader('/dashboard/spending-breakdown')
