import { useId, useState } from 'react'
import { Eye, EyeOff } from 'lucide-react'

export function PasswordInput({ label, error, hint, ...props }) {
  const [visible, setVisible] = useState(false)
  const id = useId()
  const Icon = visible ? EyeOff : Eye
  return <div className="field"><label htmlFor={id}>{label}</label>
    <div className="password-control"><input {...props} id={id} type={visible ? 'text' : 'password'}
      aria-invalid={Boolean(error)} aria-describedby={hint || error ? id + '-detail' : undefined} />
      <button type="button" disabled={props.disabled} aria-pressed={visible} aria-label={`${visible ? 'Hide' : 'Show'} ${label.toLowerCase()}`} onClick={() => setVisible(!visible)}>
        <Icon size={18} aria-hidden="true" /></button></div>
    {(error || hint) && <small id={id + '-detail'} className={error ? 'field-error' : ''}>{error || hint}</small>}
  </div>
}
