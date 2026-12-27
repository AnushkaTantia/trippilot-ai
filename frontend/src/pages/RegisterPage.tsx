import { useState, type FormEvent } from 'react'
import { Link, Navigate, useLocation, type Location } from 'react-router-dom'

import NextStepNotice from '../components/common/NextStepNotice'
import { inputClass, labelClass, Page, primaryButton, Problem, textButton } from '../components/ui/basics'
import PasswordInput from '../components/ui/PasswordInput'
import { useAuth } from '../context/AuthContext'
import { useAction } from '../hooks/useAction'

function RegisterPage() {
  const { register, login, isAuthenticated } = useAuth()
  const location = useLocation()
  const action = useAction()
  const [mismatch, setMismatch] = useState<string | null>(null)
  // Where the visitor was going, such as an invitation to a trip
  const state = location.state as { from?: Location } | null

  if (isAuthenticated) {
    return <Navigate to={state?.from ?? '/dashboard'} replace state={state?.from?.state} />
  }

  function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    const form = new FormData(event.currentTarget)
    const email = String(form.get('email')).trim()
    const password = String(form.get('password'))

    if (password !== form.get('repeated')) {
      setMismatch('The two passwords are not the same.')
      return
    }
    setMismatch(null)
    void action.run(async () => {
      await register({
        firstName: String(form.get('firstName')).trim(),
        lastName: String(form.get('lastName')).trim(),
        email,
        password,
      })
      await login({ email, password })
    })
  }

  return (
    <div className="mx-auto max-w-lg">
      <Page title="Create an account" text="Free. You need it to save trips and share them.">
        <form
          onSubmit={submit}
          className="space-y-5 rounded-2xl border border-slate-200 bg-white p-6 sm:p-8"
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
          <div>
            <label htmlFor="password" className={labelClass}>
              Password
            </label>
            <PasswordInput
              id="password"
              name="password"
              autoComplete="new-password"
              describedBy="password-rule"
              minLength={8}
              maxLength={72}
            />
            <p id="password-rule" className="mt-1.5 text-sm text-slate-600">
              At least 8 characters.
            </p>
          </div>
          <div>
            <label htmlFor="repeated" className={labelClass}>
              Password again
            </label>
            <PasswordInput id="repeated" name="repeated" autoComplete="new-password" />
          </div>
          <Problem text={mismatch ?? action.error} />
          <button type="submit" disabled={action.isBusy} className={`${primaryButton} w-full`}>
            {action.isBusy ? 'Creating your account...' : 'Create account'}
          </button>
          <p className="text-center text-slate-600">
            Already have an account?{' '}
            <Link to="/login" state={state} className={textButton}>
              Sign in
            </Link>
          </p>
        </form>
      </Page>
    </div>
  )
}

export default RegisterPage
