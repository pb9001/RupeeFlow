import { amountReader } from './financialReads'

export const getAllowance = amountReader('/allowance', ['allowance', 'remainingBudget', 'remainingDays'])
