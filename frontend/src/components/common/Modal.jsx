import { useEffect, useId, useRef } from 'react'
import { X } from 'lucide-react'
import { Button } from './Button'

export function Modal({ open, onClose, title, children, role = 'dialog' }) {
  const ref = useRef(null)
  const titleId = useId()
  useEffect(() => {
    const dialog = ref.current
    if (!open) return
    dialog.showModal()
    return () => dialog.close()
  }, [open])

  return <dialog ref={ref} role={role} aria-labelledby={titleId} onCancel={event => { event.preventDefault(); onClose() }}>
    <div className="dialog-heading"><h2 id={titleId}>{title}</h2>
      <Button variant="quiet" aria-label="Close dialog" onClick={onClose}><X size={18} /></Button>
    </div>
    {children}
  </dialog>
}
