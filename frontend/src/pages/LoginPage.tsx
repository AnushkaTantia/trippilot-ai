import type { FormEvent } from 'react'
import { Link, Navigate, useLocation, type Location } from 'react-router-dom'

import NextStepNotice from '../components/common/NextStepNotice'
import { inputClass, labelClass, Notice, Page, primaryButton, Problem, textButton } from '../components/ui/basics'
import PasswordInput from '../components/ui/PasswordInput'
import { useAuth } from '../context/AuthContext'
import { useAction } from '../hooks/useAction'

function LoginPage() {
  const { login, isAuthenticated, hasExpired } = useAuth()
  const location = useLocation()
  const action = useAction()
  const state = location.state as { from?: Location } | null

  if (isAuthenticated) {
    return <Navigate to={state?.from ?? '/dashboard'} replace state={state?.from?.state} />
  }

  function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    const form = new FormData(event.currentTarget)
    void action.run(() =>
      login({
        email: String(form.get('email')).trim(),
        password: String(form.get('password')),
      }),
    )
  }

  return (
    <div className="mx-auto max-w-lg">
      <Page title="Sign in" text="Your trips are waiting for you.">
        <form
          onSubmit={submit}
          className="space-y-5 rounded-2xl border border-slate-200 bg-white p-6 sm:p-8"
        >
          <NextStepNotice from={state?.from} />
          {hasExpired && !action.error && (
            <Notice tone="info">You were signed out after a while. Please sign in again.</Notice>
          )}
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
            <PasswordInput id="password" name="password" autoComplete="current-password" />
          </div>
          <Problem text={action.error} />
          <button type="submit" disabled={action.isBusy} className={`${primaryButton} w-full`}>
            {action.isBusy ? 'Signing in...' : 'Sign in'}
          </button>
          <p className="text-center text-slate-600">
            New here?{' '}
            <Link to="/register" state={state} className={textButton}>
              Create an account
            </Link>
          </p>
        </form>
      </Page>
    </div>
  )
}

export default LoginPage
