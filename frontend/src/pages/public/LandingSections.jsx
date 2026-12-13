import {
  LayoutDashboard, ArrowLeftRight, Tags, Wallet, Target, Trophy, CalendarDays,
  BellRing, Users, ChartNoAxesCombined, FileDown, UserRound, GraduationCap,
  BriefcaseBusiness, Store, Laptop, ShieldCheck, Check,
} from 'lucide-react'
import { Card } from '../../components/common/Card'

const features = [
  [LayoutDashboard, 'Financial Dashboard', 'See balances, spending and recent activity together.'],
  [ArrowLeftRight, 'Income and Expense Tracking', 'Keep a running record of what comes in and what goes out.'],
  [Tags, 'Custom Categories', 'Group transactions in ways that make sense to you.'],
  [Wallet, 'Budget Management', 'Set spending limits and follow your progress.'],
  [Target, 'Savings Goals', 'Set money aside for the things you’re planning.'],
  [Trophy, 'Saving Challenges', 'Build a regular saving habit with small challenges.'],
  [CalendarDays, 'Smart Daily Allowance', 'See how much room is left for everyday spending.'],
  [BellRing, 'Recurring Bills and Reminders', 'Keep track of due dates and regular payments.'],
  [Users, 'Split Expenses', 'Organize shared costs and see who owes what.'],
  [ChartNoAxesCombined, 'Financial Analytics and Smart Insights', 'Spot patterns in your income and spending.'],
  [FileDown, 'PDF and CSV Reports', 'Export your records for review or analysis.'],
  [UserRound, 'Personalized Financial Profile', 'Shape your profile around your income and priorities.'],
]
const audiences = [
  [GraduationCap, 'Students', 'Plan pocket money, track education expenses and try saving challenges.'],
  [BriefcaseBusiness, 'Working Professionals', 'Organize your salary, monthly budgets, bills and savings goals.'],
  [Store, 'Business Owners', 'Keep your personal income and expenses organized.'],
  [Laptop, 'Freelancers', 'Plan around irregular income, manage spending and set financial goals.'],
]
function IconCards({ items }) {
  return <div className="public-cards">{items.map(([Icon, title, description]) =>
    <Card key={title}><span className="feature-icon"><Icon size={21} /></span><h3>{title}</h3><p>{description}</p></Card>)}</div>
}
export function Features() {
  return <section className="public-width landing-section" id="features" tabIndex={-1}><h2>Features</h2><IconCards items={features} /></section>
}
export function Personalization() {
  return <section className="audience-band" id="about" tabIndex={-1}><div className="public-width landing-section">
    <h2>Personal finance for every occupation.</h2><p className="section-intro">Your occupation shapes your profile. Every feature is available to everyone.</p>
    <IconCards items={audiences} />
  </div></section>
}
export function HowItWorks() {
  const steps = ['Create your account.', 'Personalize your financial profile.', 'Track income and expenses.', 'Build better financial habits.']
  return <section className="public-width landing-section"><h2>How it works</h2><ol className="steps">{steps.map((step, index) =>
    <li key={step}><span aria-hidden="true">{String(index + 1).padStart(2, '0')}</span>{step}</li>)}</ol></section>
}
export function Privacy() {
  return <section className="public-width privacy-block"><div><ShieldCheck size={30} /><h2>Privacy and your records</h2></div>
    <ul>{['No bank account connection is required.', 'RupeeFlow does not integrate with UPI or payment gateways.', 'You record your financial activity manually.', 'Authentication and access controls protect personal financial records.'].map(item =>
      <li key={item}><Check size={16} />{item}</li>)}</ul>
  </section>
}
