import { amountReader, listReader } from './financialReads'

export const getSummary = amountReader('/dashboard/summary', ['cashBalance', 'totalIncome', 'totalExpenses', 'allocatedSavings', 'availableSpendingBalance'])
export const getRecentTransactions = listReader('/dashboard/recent-transactions')
export const getSpending = listReader('/dashboard/spending-breakdown')
