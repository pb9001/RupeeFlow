import { Input } from '../../../components/forms/Input'
import { occupations } from './occupations'

export function OccupationStep({ occupation, custom, onSelect, onCustom }) {
  return <>
    <fieldset className="occupation-options"><legend className="wizard-sr">Choose one occupation</legend>
      {Object.entries(occupations).map(([value, { label, detail, icon: Icon }]) =>
        <label className="occupation-option" key={value}>
          <Icon size={22} aria-hidden="true" /><span><strong>{label}</strong><small>{detail}</small></span>
          <input type="radio" name="occupation" required value={value} checked={occupation === value} onChange={() => onSelect(value)} />
        </label>)}
    </fieldset>
    {occupation === 'OTHER' && <Input label="Custom occupation (optional)" name="customOccupation" value={custom}
      maxLength={100} onChange={event => onCustom(event.target.value)} hint="Up to 100 characters." />}
  </>
}
