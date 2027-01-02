import { useId, useState, type FormEvent, type ReactNode } from 'react'

import { useAction } from '../../hooks/useAction'
import type { Step } from '../../services/adminService'
import { dangerButton, inputClass, labelClass, primaryButton, Problem, secondaryButton } from '../ui/basics'
import PasswordInput from '../ui/PasswordInput'

interface StepFormProps {
  /** Of the button that opens the form, and of the one that does it */
  label: string
  explanation: ReactNode
  reasonLabel: string
  isDanger?: boolean
  /** More to fill in, above the reason */
  children?: ReactNode
  onDo: (step: Step, form: FormData) => Promise<void>
}

/** Something that matters to a person: closed at first, and never without a reason and the password. */
function StepForm({ label, explanation, reasonLabel, isDanger, children, onDo }: StepFormProps) {
  const id = useId()
  const action = useAction()
  const [isOpen, setIsOpen] = useState(false)

  if (!isOpen) {
    return (
      <button type="button" className={secondaryButton} onClick={() => setIsOpen(true)}>
        {label}
      </button>
    )
  }

  function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    const form = new FormData(event.currentTarget)
    void action.run(async () => {
      await onDo({ reason: String(form.get('reason')).trim(), password: String(form.get('password')) }, form)
      setIsOpen(false)
    })
  }

  function close() {
    action.clearError()
    setIsOpen(false)
  }

  return (
    <form onSubmit={submit} className="w-full space-y-4 rounded-xl border border-slate-300 bg-slate-50 p-4">
      <h3 className="text-lg font-semibold text-slate-900">{label}</h3>
      <div className="text-slate-700">{explanation}</div>
      {children}
      <label className={labelClass}>
        {reasonLabel}
        <textarea name="reason" required maxLength={500} rows={2} className={`${inputClass} mt-1.5`} />
      </label>
      <div>
        <label htmlFor={`${id}-password`} className={labelClass}>
          Your own password
        </label>
        <PasswordInput id={`${id}-password`} name="password" autoComplete="current-password" />
      </div>
      <Problem text={action.error} />
      <div className="flex flex-wrap gap-3">
        <button type="submit" disabled={action.isBusy} className={isDanger ? dangerButton : primaryButton}>
          {action.isBusy ? 'One moment...' : label}
        </button>
        <button type="button" disabled={action.isBusy} className={secondaryButton} onClick={close}>
          Go back
        </button>
      </div>
    </form>
  )
}

export default StepForm
