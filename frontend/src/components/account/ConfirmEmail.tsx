import { useState } from 'react'

import { useAuth } from '../../context/AuthContext'
import { useAction } from '../../hooks/useAction'
import { confirmAccount, sendNewCode } from '../../services/authService'
import { inputClass, labelClass, Notice, primaryButton, Problem, textButton } from '../ui/basics'
import { AccountForm, StaySignedIn } from './parts'

interface ConfirmEmailProps {
  registrationId: string
  email: string
  onStartAgain: () => void
  onDone: () => void
}

/** The last step to an account: typing the code from the email. */
function ConfirmEmail({ registrationId, email, onStartAgain, onDone }: ConfirmEmailProps) {
  const { enter } = useAuth()
  const confirming = useAction()
  const sending = useAction()
  const [isSentAgain, setIsSentAgain] = useState(false)

  return (
    <AccountForm
      title="Check your email"
      text={
        <>
          We sent an email with a 6-digit code to <strong className="break-words">{email}</strong>.
        </>
      }
      onSubmit={(form) =>
        void confirming.run(async () => {
          const code = String(form.get('code'))
          const login = await confirmAccount(registrationId, code, form.has('remember'))
          onDone()
          await enter(login)
        })
      }
    >
      <label className={labelClass}>
        Code from the email
        <input
          name="code"
          inputMode="numeric"
          autoComplete="one-time-code"
          required
          autoFocus
          maxLength={10}
          pattern="[0-9 ]*"
          title="Six numbers"
          className={`${inputClass} mt-1.5 text-center text-2xl font-semibold tracking-[0.4em]`}
        />
      </label>
      <StaySignedIn />
      <Problem text={confirming.error} />
      <button type="submit" disabled={confirming.isBusy} className={`${primaryButton} w-full`}>
        {confirming.isBusy ? 'One moment...' : 'Finish'}
      </button>

      <div className="space-y-3 border-t border-slate-200 pt-5 text-slate-600">
        <p>
          No email after a minute? Look in your spam folder too. If you have an account already, the
          email says so instead.
        </p>
        <Problem text={sending.error} />
        {isSentAgain && !sending.error && (
          <Notice tone="success">We sent a new email. Only the newest code works.</Notice>
        )}
        <div className="flex flex-wrap gap-x-6 gap-y-2">
          <button
            type="button"
            disabled={sending.isBusy}
            className={textButton}
            onClick={() => {
              setIsSentAgain(false)
              void sending.run(async () => {
                await sendNewCode(registrationId)
                setIsSentAgain(true)
              })
            }}
          >
            {sending.isBusy ? 'Sending...' : 'Send a new code'}
          </button>
          <button type="button" className={textButton} onClick={onStartAgain}>
            Use another email address
          </button>
        </div>
      </div>
    </AccountForm>
  )
}

export default ConfirmEmail
