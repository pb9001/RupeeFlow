import { useRef, useState } from 'react'
import { useOutletContext } from 'react-router-dom'
import toast from 'react-hot-toast'

export function useAdminMutation() {
  const { invalidate } = useOutletContext()
  const lock = useRef(false)
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState(null)

  async function submit(write, message, done) {
    if (lock.current) return
    lock.current = true
    setBusy(true)
    setError(null)
    try {
      const result = await write()
      invalidate()
      done(result)
      toast.success(message)
    } catch (failure) {
      setError(failure)
    } finally {
      lock.current = false
      setBusy(false)
    }
  }

  return { busy, error, clear: () => setError(null), submit }
}
