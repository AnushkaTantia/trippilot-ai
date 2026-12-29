import { useState } from 'react'
import { Link } from 'react-router-dom'

import { AccountForm } from '../components/account/parts'
import EmailNote from '../components/common/EmailNote'
import { inputClass, labelClass, Notice, primaryButton, Problem, textButton } from '../components/ui/basics'
import { useAction } from '../hooks/useAction'
import { sendPasswordLink } from '../services/authService'

function ForgotPasswordPage() {
  const action = useAction()
  const [sentTo, setSentTo] = useState<string | null>(null)

  function submit(form: FormData) {
    const email = String(form.get('email')).trim()
    setSentTo(null)
    void action.run(async () => {
      await sendPasswordLink(email)
      setSentTo(email)
    })
  }

  return (
    <AccountForm
      title="Forgot your password?"
      text="Tell us your email address. We send you a link to choose a new one."
      onSubmit={submit}
    >
      <label className={labelClass}>
        Email address
        <input
          name="email"
          type="email"
          autoComplete="email"
          required
          className={`${inputClass} mt-1.5`}
        />
      </label>
      <Problem text={action.error} />
      {sentTo && (
        <Notice tone="success">
          If <strong className="break-words">{sentTo}</strong> has an account, the email is on its
          way. Open the link in it within 30 minutes. Look in your spam folder too.
        </Notice>
      )}
      {sentTo && <EmailNote />}
      <button type="submit" disabled={action.isBusy} className={`${primaryButton} w-full`}>
        {action.isBusy ? 'Sending...' : sentTo ? 'Send it again' : 'Send me a link'}
      </button>
      <p className="text-center text-slate-600">
        <Link to="/login" className={textButton}>
          Back to sign in
        </Link>
      </p>
    </AccountForm>
  )
}

export default ForgotPasswordPage
