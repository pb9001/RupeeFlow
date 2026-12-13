import { Modal } from './Modal'
import { Button } from './Button'

export function ConfirmDialog({ open, title, children, onCancel, onConfirm, confirmLabel = 'Confirm' }) {
  return <Modal open={open} title={title} onClose={onCancel} role="alertdialog">
    <p>{children}</p><div className="actions"><Button variant="secondary" onClick={onCancel}>Cancel</Button>
      <Button variant="danger" onClick={onConfirm}>{confirmLabel}</Button></div>
  </Modal>
}
