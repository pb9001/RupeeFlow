import { Plus, X } from 'lucide-react'
import { Button } from '../../../components/common/Button'
import { Input } from '../../../components/forms/Input'
import { Select } from '../../../components/forms/Select'
import { formatCurrency } from '../../../utils/format'
import { occupations } from './occupations'
import { blankSource } from './sourceDrafts'

export function IncomeStep({ occupation, saved, drafts, onChange }) {
  function edit(key, field, value) {
    onChange(drafts.map(row => row.key === key ? { ...row, [field]: value } : row))
  }
  return <>
    {saved.length > 0 && <div className="saved-sources"><h2>Saved income sources</h2><ul>{saved.map(source =>
      <li key={source.id}><strong>{source.sourceName}</strong> · {source.frequency.toLowerCase()}
        {source.expectedAmount != null && <> · {formatCurrency(source.expectedAmount)}</>}{!source.active && ' · Inactive'}</li>)}</ul></div>}
    {drafts.map((row, index) => {
      const started = Boolean(row.sourceName || row.expectedAmount || row.frequency)
      return <fieldset key={row.key} className="income-row"><legend>Income source {index + 1}</legend>
        <Input label="Source name" name="sourceName" value={row.sourceName} maxLength={100} required={started} pattern={'.*\\S.*'}
          onChange={event => edit(row.key, 'sourceName', event.target.value)} />
        <div className="source-suggestions" aria-label="Suggested source names">{occupations[occupation].sources.map(name =>
          <button type="button" key={name} onClick={() => edit(row.key, 'sourceName', name)}>{name}</button>)}</div>
        <div className="income-fields">
          <Input name="expectedAmount" label="Expected amount in ₹ (optional)" inputMode="decimal" value={row.expectedAmount}
            hint="Enter zero or more, with up to two decimal places."
            pattern={'[0-9]{1,13}(\\.[0-9]{1,2})?'} title="Enter a non-negative amount with up to 13 digits and two decimal places."
            onChange={event => edit(row.key, 'expectedAmount', event.target.value)} />
          <Select label="Income frequency" name="frequency" value={row.frequency} required={started}
            onChange={event => edit(row.key, 'frequency', event.target.value)}>
            <option value="">Choose frequency</option>{['Daily', 'Weekly', 'Monthly', 'Irregular'].map(name =>
              <option key={name} value={name.toUpperCase()}>{name}</option>)}</Select>
        </div>
        <Button variant="quiet" onClick={() => onChange(drafts.filter(item => item.key !== row.key))}><X size={14} />Remove source</Button>
      </fieldset>
    })}
    <Button variant="secondary" onClick={() => onChange([...drafts, blankSource()])}><Plus size={15} />Add income source</Button>
  </>
}
