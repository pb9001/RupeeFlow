import { Modal } from './Modal'
import { Button } from './Button'

export function ConfirmDialog({ open, title, children, onCancel, onConfirm, confirmLabel = 'Confirm', busy = false }) {
  return <Modal open={open} title={title} onClose={onCancel} role="alertdialog">
    <p>{children}</p><div className="actions"><Button variant="secondary" disabled={busy} onClick={onCancel}>Cancel</Button>
      <Button variant="danger" disabled={busy} onClick={onConfirm}>{confirmLabel}</Button></div>
  </Modal>
}
