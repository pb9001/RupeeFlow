import { LayoutDashboard, ArrowLeftRight, Tags, Wallet, PiggyBank, Trophy, CalendarDays, Receipt, Users, ChartColumn, FileText, Bell, UserRound, Settings, HandCoins } from 'lucide-react'

export const navGroups = [
  ['Overview', [['dashboard', 'Dashboard', LayoutDashboard]]],
  ['Money Management', [['transactions', 'Transactions', ArrowLeftRight], ['money', 'Borrowed & lent', HandCoins], ['categories', 'Categories', Tags], ['bills', 'Bills', Receipt], ['splits', 'Split expenses', Users]]],
  ['Financial Planning', [['budgets', 'Budgets', Wallet], ['savings', 'Savings goals', PiggyBank], ['challenges', 'Challenges', Trophy], ['allowance', 'Daily allowance', CalendarDays]]],
  ['Insights', [['analytics', 'Analytics', ChartColumn], ['reports', 'Reports', FileText]]],
  ['Account', [['notifications', 'Notifications', Bell], ['profile', 'Profile', UserRound], ['settings', 'Settings', Settings]]],
]
export const userLinks = navGroups.flatMap(([, links]) => links)
