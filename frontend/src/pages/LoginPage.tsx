import { Link, Navigate, useLocation, type Location } from 'react-router-dom'

import { AccountForm, StaySignedIn } from '../components/account/parts'
import NextStepNotice from '../components/common/NextStepNotice'
import { inputClass, labelClass, Notice, primaryButton, Problem, textButton } from '../components/ui/basics'
import PasswordInput from '../components/ui/PasswordInput'
import { useAuth } from '../context/AuthContext'
import { useAction } from '../hooks/useAction'
import { loginUser } from '../services/authService'

function LoginPage() {
  const { enter, isAuthenticated, hasExpired } = useAuth()
  const location = useLocation()
  const action = useAction()
  const state = location.state as { from?: Location } | null

  if (isAuthenticated) {
    return <Navigate to={state?.from ?? '/dashboard'} replace state={state?.from?.state} />
  }

  function submit(form: FormData) {
    void action.run(async () =>
      enter(
        await loginUser({
          email: String(form.get('email')).trim(),
          password: String(form.get('password')),
          remember: form.has('remember'),
        }),
      ),
    )
  }

  return (
    <AccountForm title="Sign in" text="Your trips are waiting for you." onSubmit={submit}>
      <NextStepNotice from={state?.from} />
      {hasExpired && !action.error && (
        <Notice tone="info">You are signed out now. Please sign in again to go on.</Notice>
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
        <p className="mt-2">
          <Link to="/forgot-password" className={textButton}>
            Forgot your password?
          </Link>
        </p>
      </div>
      <StaySignedIn />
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
    </AccountForm>
  )
}

export default LoginPage
