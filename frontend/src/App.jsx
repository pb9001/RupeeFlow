import { useState } from 'react'
import toast from 'react-hot-toast'
import { Activity, ArrowUpRight, Bell, Blocks, Check, CircleDollarSign, Layers, LayoutGrid, Palette, SlidersHorizontal, Type } from 'lucide-react'
import { Logo } from './components/common/Logo'
import { Button } from './components/common/Button'
import { Card } from './components/common/Card'
import { Badge } from './components/common/Badge'
import { ProgressBar } from './components/common/ProgressBar'
import { ThemeToggle } from './components/common/ThemeToggle'
import { Modal } from './components/common/Modal'
import { ConfirmDialog } from './components/common/ConfirmDialog'
import { EmptyState } from './components/common/EmptyState'
import { ErrorState } from './components/common/ErrorState'
import { Loader } from './components/common/Loader'
import { Skeleton } from './components/common/Skeleton'
import { Input } from './components/forms/Input'
import { Select } from './components/forms/Select'
import { BackendHealth } from './components/BackendHealth'
import { useTheme } from './context/theme'
import { formatCurrency, formatDate } from './utils/format'
import notes from './assets/images/ribbon-notes.svg'
import './App.css'

const sections = [
  ['foundations', 'Foundations', Palette],
  ['controls', 'Controls', SlidersHorizontal],
  ['feedback', 'Feedback', Activity],
  ['dialogs', 'Dialogs', Layers],
]
const swatches = [
  ['Primary', 'primary'], ['Accent', 'accent'], ['Expense', 'expense'], ['Warning', 'warning'],
]

function Panel({ icon: Icon, title, children }) {
  return <Card><div className="panel-title"><Icon size={19} aria-hidden="true" /><h3>{title}</h3></div>{children}</Card>
}

export default function App() {
  const { theme } = useTheme()
  const [dialog, setDialog] = useState(null)
  const [amount, setAmount] = useState('125000')
  const [category, setCategory] = useState('Savings')
  const [showError, setShowError] = useState(true)
  const validAmount = amount.trim() !== '' && Number.isFinite(Number(amount)) && Number(amount) >= 0
  function reset() {
    setAmount('125000')
    setCategory('Savings')
    setShowError(true)
    setDialog(null)
    toast.success('Preview reset')
  }

  return <>
    <header><div className="frame topbar"><Logo /><span className="header-label">Design system</span><ThemeToggle /></div></header>
    <main className="frame">
      <section className="hero"><div><span className="eyebrow"><Blocks size={14} />Component showcase</span>
        <h1>Every rupee matters<span>.</span></h1><p>Explore the foundations and components of RupeeFlow.</p></div>
        <img className="hero-art" src={notes} alt="" /></section>
      <nav className="section-nav" aria-label="Showcase sections">{sections.map(([id, label, Icon]) =>
        <a href={`#${id}`} key={id}><Icon size={16} />{label}</a>)}</nav>
      <section id="foundations"><h2>Foundations</h2><div className="gallery">
        <Panel icon={Palette} title="Color palette"><div className="swatches">{swatches.map(([label, token]) =>
          <div key={token}><span className="swatch" style={{ background: `var(--${token})` }} /><strong>{label}</strong></div>)}</div>
          <div className="panel-foot">{theme === 'dark' ? 'Dark' : 'Light'} theme</div>
        </Panel>
        <Panel icon={Type} title="Typography"><div className="type-sample">Aa<span>Bb</span></div>
          <div className="panel-foot">Plus Jakarta Sans <span> / </span> Inter</div></Panel>
      </div></section>
      <section id="controls"><h2>Controls</h2><div className="gallery">
        <Panel icon={SlidersHorizontal} title="Form fields"><div className="stack">
          <Input type="number" min="0" label="Amount (₹)" value={amount} onChange={e => setAmount(e.target.value)}
            error={validAmount ? '' : 'Enter an amount of zero or more.'} />
          <Select label="Category" value={category} onChange={e => setCategory(e.target.value)}>
            {['Savings', 'Income', 'Expense'].map(option => <option key={option}>{option}</option>)}</Select>
        </div></Panel>
        <Panel icon={CircleDollarSign} title="Amount preview"><p>{category}</p>
          <strong className="amount">{formatCurrency(validAmount ? Number(amount) : NaN)}</strong>
          <div className="panel-foot">{formatDate(new Date())}</div>
          <ProgressBar label="Example savings goal" value={65} /></Panel>
      </div></section>
      <section id="feedback"><h2>Feedback</h2><div className="gallery">
        <Panel icon={Activity} title="Status & loading"><div className="stack">
          <div className="actions"><Badge tone="success"><Check size={13} />Completed</Badge><Badge tone="warning">Pending</Badge><Badge tone="expense">Failed</Badge></div>
          <Loader label="Loading transactions…" /><Skeleton width="78%" /><Skeleton width="55%" />
        </div></Panel>
        <Panel icon={Bell} title="Notifications"><Button onClick={() => toast.success('Sample notification delivered')}><Bell size={16} />Show toast</Button></Panel>
        <Panel icon={LayoutGrid} title="Empty state"><EmptyState title="No transactions yet">Your transactions will appear here.</EmptyState></Panel>
        <Panel icon={Activity} title="Error state">{showError
          ? <ErrorState title="Unable to load sample" onRetry={() => setShowError(false)}>Try loading the sample again.</ErrorState>
          : <div className="stack"><Badge tone="success">Sample loaded</Badge><Button variant="secondary" onClick={() => setShowError(true)}>Show error again</Button></div>}</Panel>
      </div></section>
      <section id="dialogs"><h2>Dialogs</h2><Card><div className="actions">
        <Button onClick={() => setDialog('preview')}>Open modal <ArrowUpRight size={16} /></Button>
        <Button variant="secondary" onClick={() => setDialog('confirm')}>Reset preview</Button>
      </div></Card></section>
      <section aria-label="Integration"><Card><BackendHealth /></Card></section>
    </main>
    <Modal open={dialog === 'preview'} title="Amount preview" onClose={() => setDialog(null)}>
      <p>{category}</p><strong className="amount">{formatCurrency(validAmount ? Number(amount) : NaN)}</strong>
    </Modal>
    <ConfirmDialog open={dialog === 'confirm'} title="Reset this preview?" confirmLabel="Reset preview" onCancel={() => setDialog(null)} onConfirm={reset}>
      Restore the sample amount, category, and error state.
    </ConfirmDialog>
  </>
}
