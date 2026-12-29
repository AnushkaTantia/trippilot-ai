import { useState } from 'react'
import { Link, Navigate, useLocation, type Location } from 'react-router-dom'

import ConfirmEmail from '../components/account/ConfirmEmail'
import { AccountForm, NewPasswordFields } from '../components/account/parts'
import NextStepNotice from '../components/common/NextStepNotice'
import { inputClass, labelClass, primaryButton, Problem, textButton } from '../components/ui/basics'
import ConsentBoxes from '../components/policy/ConsentBoxes'
import { useAuth } from '../context/AuthContext'
import { useAction } from '../hooks/useAction'
import { POLICIES_VERSION } from '../lib/policies'
import { readRegistration, saveRegistration, type PendingRegistration } from '../lib/registration'
import { askForAccount } from '../services/authService'

function RegisterPage() {
  const { isAuthenticated } = useAuth()
  const location = useLocation()
  const action = useAction()
  const [mismatch, setMismatch] = useState<string | null>(null)
  const [waiting, setWaiting] = useState(readRegistration)
  // Where the visitor was going, such as an invitation to a trip
  const state = location.state as { from?: Location } | null

  if (isAuthenticated) {
    return <Navigate to={state?.from ?? '/dashboard'} replace state={state?.from?.state} />
  }

  function waitFor(registration: PendingRegistration | null) {
    saveRegistration(registration)
    setWaiting(registration)
  }

  if (waiting) {
    return (
      <ConfirmEmail
        registrationId={waiting.id}
        email={waiting.email}
        onStartAgain={() => waitFor(null)}
        onDone={() => saveRegistration(null)}
      />
    )
  }

  function submit(form: FormData) {
    const email = String(form.get('email')).trim()
    const password = String(form.get('password'))

    if (password !== form.get('repeated')) {
      setMismatch('The two passwords are not the same.')
      return
    }
    setMismatch(null)
    void action.run(async () => {
      const id = await askForAccount({
        firstName: String(form.get('firstName')).trim(),
        lastName: String(form.get('lastName')).trim(),
        email,
        password,
        policiesVersion: POLICIES_VERSION,
      })
      waitFor({ id, email })
    })
  }

  return (
    <AccountForm
      title="Create an account"
      text="Free. You need it to save trips and share them."
      onSubmit={submit}
    >
      <NextStepNotice from={state?.from} />
      <div className="grid gap-5 sm:grid-cols-2">
        <label className={labelClass}>
          First name
          <input
            name="firstName"
            autoComplete="given-name"
            required
            maxLength={100}
            className={`${inputClass} mt-1.5`}
          />
        </label>
        <label className={labelClass}>
          Last name
          <input
            name="lastName"
            autoComplete="family-name"
            maxLength={100}
            className={`${inputClass} mt-1.5`}
          />
        </label>
      </div>
      <div>
        <label htmlFor="email" className={labelClass}>
          Email address
        </label>
        <input
          id="email"
          name="email"
          type="email"
          autoComplete="email"
          aria-describedby="email-rule"
          required
          className={`${inputClass} mt-1.5`}
        />
        <p id="email-rule" className="mt-1.5 text-sm text-slate-600">
          We send a code there, to be sure that it is yours.
        </p>
      </div>
      <NewPasswordFields />
      <ConsentBoxes />
      <Problem text={mismatch ?? action.error} />
      <button type="submit" disabled={action.isBusy} className={`${primaryButton} w-full`}>
        {action.isBusy ? 'Sending you a code...' : 'Create account'}
      </button>
      <p className="text-center text-slate-600">
        Already have an account?{' '}
        <Link to="/login" state={state} className={textButton}>
          Sign in
        </Link>
      </p>
    </AccountForm>
  )
}

export default RegisterPage
