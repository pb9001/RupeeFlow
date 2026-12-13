import { useId } from 'react'

export function Field({ control: Control, id, label, hint, error, children, ...props }) {
  const generated = useId()
  const fieldId = id || generated
  const descriptionId = `${fieldId}-description`
  const describedBy = [props['aria-describedby'], (error || hint) && descriptionId].filter(Boolean).join(' ')
  return <div className="field"><label htmlFor={fieldId}>{label}</label>
    <Control {...props} id={fieldId} aria-invalid={error ? true : props['aria-invalid']} aria-describedby={describedBy || undefined}>{children}</Control>
    {(error || hint) && <small className={error ? 'field-error' : ''} id={descriptionId}>{error || hint}</small>}
  </div>
}
