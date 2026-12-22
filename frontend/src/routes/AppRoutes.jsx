import { lazy, Suspense, useEffect } from 'react'
import { useLocation } from 'react-router-dom'
import { Navigate, Route, Routes } from 'react-router-dom'
import { Loader } from '../components/common/Loader'
import { PublicLayout } from '../layouts/PublicLayout'
import { LandingPage } from '../pages/public/LandingPage'
import { PublicNotice } from '../pages/public/PublicNotice'
import { AuthLayout } from '../layouts/AuthLayout'
import { AuthForm } from '../pages/auth/AuthForm'
import { LoginPage } from '../pages/auth/LoginPage'
import { AccountPage } from '../pages/auth/AccountPage'
import { OnboardingPage } from '../pages/user/onboarding/OnboardingPage'
import { UserLayout } from '../layouts/UserLayout'
import { SessionBoundary, GuestOnly, RequireRole } from './AuthGuards'

const Showcase = import.meta.env.DEV ? lazy(() => import('../App')) : null
const DashboardPage = lazy(() => import('../pages/user/dashboard/DashboardPage'))
const TransactionsPage = lazy(() => import('../pages/user/transactions/TransactionsPage'))
const CategoriesPage = lazy(() => import('../pages/user/categories/CategoriesPage'))
const BudgetsPage = lazy(() => import('../pages/user/budgets/BudgetsPage'))
const SavingsPage = lazy(() => import('../pages/user/savings/SavingsPage'))
const ChallengesPage = lazy(() => import('../pages/user/challenges/ChallengesPage'))
const AllowancePage = lazy(() => import('../pages/user/allowance/AllowancePage'))
const BillsPage = lazy(() => import('../pages/user/bills/BillsPage'))
const SplitsPage = lazy(() => import('../pages/user/splits/SplitsPage'))
const AnalyticsPage = lazy(() => import('../pages/user/analytics/AnalyticsPage'))
const ReportsPage = lazy(() => import('../pages/user/reports/ReportsPage'))
const NotificationsPage = lazy(() => import('../pages/user/notifications/NotificationsPage'))
const MoneyObligationsPage = lazy(() => import('../pages/user/money/MoneyObligationsPage'))
const ProfilePage = lazy(() => import('../pages/user/profile/ProfilePage'))
const SettingsPage = lazy(() => import('../pages/user/settings/SettingsPage'))
const AdminLayout = lazy(() => import('../layouts/AdminLayout').then(module => ({default: module.AdminLayout})))
const AdminDashboardPage = lazy(() => import('../pages/admin/AdminDashboardPage'))
const AdminUsersPage = lazy(() => import('../pages/admin/AdminUsersPage'))
const AdminCategoriesPage = lazy(() => import('../pages/admin/AdminCategoriesPage'))
const AdminStatisticsPage = lazy(() => import('../pages/admin/AdminStatisticsPage'))
const AdminHealthPage = lazy(() => import('../pages/admin/AdminHealthPage'))
const AdminProfilePage = lazy(() => import('../pages/admin/AdminProfilePage'))

function DocumentTitle() {
  const { pathname } = useLocation()
  useEffect(() => {
    const titles = {
      '/': 'RupeeFlow · Every rupee matters',
      '/features': 'Features · RupeeFlow',
      '/about': 'About · RupeeFlow',
      '/privacy': 'Privacy · RupeeFlow',
      '/login': 'Sign in · RupeeFlow',
      '/register': 'Create account · RupeeFlow',
      '/forgot-password': 'Password recovery · RupeeFlow',
      '/reset-password': 'Reset password · RupeeFlow',
      '/dashboard': 'Dashboard · RupeeFlow',
      '/transactions': 'Transactions · RupeeFlow',
      '/categories': 'Categories · RupeeFlow',
      '/budgets': 'Budgets · RupeeFlow',
      '/savings': 'Savings goals · RupeeFlow',
      '/challenges': 'Saving challenges · RupeeFlow',
      '/allowance': 'Daily allowance · RupeeFlow',
      '/bills': 'Recurring bills · RupeeFlow',
      '/splits': 'Split expenses · RupeeFlow',
      '/analytics': 'Analytics · RupeeFlow',
      '/reports': 'Reports · RupeeFlow',
      '/notifications': 'Notifications · RupeeFlow',
      '/money': 'Borrowed & lent · RupeeFlow',
      '/profile': 'Profile · RupeeFlow',
      '/settings': 'Settings · RupeeFlow',
      '/admin/dashboard': 'Admin dashboard · RupeeFlow',
      '/admin/users': 'Manage users · RupeeFlow',
      '/admin/categories': 'Default categories · RupeeFlow',
      '/admin/statistics': 'Platform statistics · RupeeFlow',
      '/admin/health': 'System health · RupeeFlow',
      '/admin/profile': 'Admin profile · RupeeFlow',
    }
    document.title = titles[pathname.replace(/\/$/, '') || '/'] || 'RupeeFlow · Every rupee matters'
  }, [pathname])
  return null
}

export function AppRoutes() {
  return <><DocumentTitle /><Routes>
    <Route element={<PublicLayout />}>
      {['/', '/features', '/about'].map(path => <Route key={path} path={path} element={<LandingPage />} />)}
      <Route path="privacy" element={<PublicNotice page="privacy" />} />
      <Route path="*" element={<PublicNotice page="missing" />} />
    </Route>
    <Route element={<SessionBoundary />}>
      <Route element={<RequireRole role="USER" />}>
        <Route path="onboarding" element={<OnboardingPage />} />
        <Route element={<UserLayout />}>
          <Route path="dashboard" element={<Suspense fallback={<Loader />}><DashboardPage /></Suspense>} />
          <Route path="transactions" element={<Suspense fallback={<Loader />}><TransactionsPage /></Suspense>} />
          <Route path="categories" element={<Suspense fallback={<Loader />}><CategoriesPage /></Suspense>} />
          <Route path="budgets" element={<Suspense fallback={<Loader />}><BudgetsPage /></Suspense>} />
          <Route path="savings" element={<Suspense fallback={<Loader />}><SavingsPage /></Suspense>} />
          <Route path="challenges" element={<Suspense fallback={<Loader />}><ChallengesPage /></Suspense>} />
          <Route path="allowance" element={<Suspense fallback={<Loader />}><AllowancePage /></Suspense>} />
          <Route path="bills" element={<Suspense fallback={<Loader />}><BillsPage /></Suspense>} />
          <Route path="splits" element={<Suspense fallback={<Loader />}><SplitsPage /></Suspense>} />
          <Route path="analytics" element={<Suspense fallback={<Loader />}><AnalyticsPage /></Suspense>} />
          <Route path="reports" element={<Suspense fallback={<Loader />}><ReportsPage /></Suspense>} />
          <Route path="notifications" element={<Suspense fallback={<Loader />}><NotificationsPage /></Suspense>} />
          <Route path="money" element={<Suspense fallback={<Loader />}><MoneyObligationsPage /></Suspense>} />
          <Route path="profile" element={<Suspense fallback={<Loader />}><ProfilePage /></Suspense>} />
          <Route path="settings" element={<Suspense fallback={<Loader />}><SettingsPage /></Suspense>} />
        </Route>
      </Route>
      <Route element={<RequireRole role="ADMIN" />}>
        <Route path="admin/*" element={<Navigate to="/admin/dashboard" replace />} />
        <Route element={<Suspense fallback={<Loader />}><AdminLayout /></Suspense>}>
          <Route path="admin/dashboard" element={<Suspense fallback={<Loader />}><AdminDashboardPage /></Suspense>} />
          <Route path="admin/users" element={<Suspense fallback={<Loader />}><AdminUsersPage /></Suspense>} />
          <Route path="admin/categories" element={<Suspense fallback={<Loader />}><AdminCategoriesPage /></Suspense>} />
          <Route path="admin/statistics" element={<Suspense fallback={<Loader />}><AdminStatisticsPage /></Suspense>} />
          <Route path="admin/health" element={<Suspense fallback={<Loader />}><AdminHealthPage /></Suspense>} />
          <Route path="admin/profile" element={<Suspense fallback={<Loader />}><AdminProfilePage /></Suspense>} />
        </Route>
      </Route>
      <Route element={<GuestOnly />}>
        <Route path="login" element={<LoginPage />} />
      </Route>
      <Route element={<AuthLayout />}>
        <Route element={<GuestOnly />}>
          {[['register', 'register'], ['forgot-password', 'forgot'], ['reset-password', 'reset']].map(([path, mode]) =>
            <Route key={path} path={path} element={<AuthForm key={mode} mode={mode} />} />)}
        </Route>
        <Route path="403" element={<AccountPage page="forbidden" />} />
      </Route>
    </Route>
    {Showcase && <Route path="/dev/components" element={<div className="showcase">
      <Suspense fallback={<Loader />}><Showcase /></Suspense>
    </div>} />}
  </Routes></>
}
