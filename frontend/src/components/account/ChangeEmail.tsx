import { useState, type FormEvent } from 'react'

import { useAuth } from '../../context/AuthContext'
import { useAction } from '../../hooks/useAction'
import { askForEmail, confirmEmail } from '../../services/authService'
import EmailNote from '../common/EmailNote'
import { inputClass, labelClass, Notice, primaryButton, Problem, secondaryButton, textButton } from '../ui/basics'
import PasswordInput from '../ui/PasswordInput'
import { CodeInput } from './parts'

/** The address changes once the code from the new mailbox is typed. */
function ChangeEmail() {
  const { user, token, reloadUser } = useAuth()
  const action = useAction()
  const [step, setStep] = useState<'closed' | 'address' | 'code' | 'done'>('closed')
  const [wanted, setWanted] = useState('')

  function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    const form = new FormData(event.currentTarget)
    void action.run(async () => {
      if (step === 'address') {
        await askForEmail(wanted, String(form.get('password')), token ?? '')
        setStep('code')
      } else {
        await confirmEmail(String(form.get('code')), token ?? '')
        await reloadUser()
        setStep('done')
      }
    })
  }

  function close() {
    action.clearError()
    setStep('closed')
  }

  if (step === 'closed' || step === 'done') {
    return (
      <div className="space-y-4">
        {step === 'done' && (
          <Notice tone="success">Done. Please sign in with this address from now on.</Notice>
        )}
        <div className="flex flex-wrap items-center justify-between gap-3">
          <p className="min-w-0 break-words text-lg text-slate-900">{user?.email}</p>
          <button type="button" className={secondaryButton} onClick={() => setStep('address')}>
            Change address
          </button>
        </div>
      </div>
    )
  }

  return (
    <form onSubmit={submit} className="space-y-5">
      {step === 'address' ? (
        <>
          <label className={labelClass}>
            New email address
            <input
              type="email"
              autoComplete="email"
              required
              value={wanted}
              onChange={(event) => setWanted(event.target.value.trim())}
              className={`${inputClass} mt-1.5`}
            />
          </label>
          <div>
            <label htmlFor="email-password" className={labelClass}>
              Your password
            </label>
            <PasswordInput id="email-password" name="password" autoComplete="current-password" />
          </div>
        </>
      ) : (
        <>
          <p className="text-slate-700">
            We sent an email with a 6-digit code to <strong className="break-words">{wanted}</strong>.
            Look in your spam folder too.
          </p>
          <EmailNote />
          <CodeInput />
        </>
      )}
      <Problem text={action.error} />
      <div className="flex flex-wrap items-center gap-x-6 gap-y-3">
        <button type="submit" disabled={action.isBusy} className={primaryButton}>
          {action.isBusy ? 'One moment...' : step === 'address' ? 'Send me a code' : 'Finish'}
        </button>
        {step === 'code' && (
          <button type="button" className={textButton} onClick={() => setStep('address')}>
            Send a new code
          </button>
        )}
        <button type="button" className={textButton} onClick={close}>
          Keep my old address
        </button>
      </div>
    </form>
  )
}

export default ChangeEmail
