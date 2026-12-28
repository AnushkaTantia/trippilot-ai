import { KeyRound } from 'lucide-react'
import { useState } from 'react'
import { Link, useLocation, useNavigate } from 'react-router-dom'

import { AccountForm, NewPasswordFields } from '../components/account/parts'
import FullPageMessage from '../components/common/FullPageMessage'
import { primaryButton, Problem, textButton } from '../components/ui/basics'
import { useAuth } from '../context/AuthContext'
import { useAction } from '../hooks/useAction'
import { chooseNewPassword } from '../services/authService'

/** Opened by the link in the email. The secret is behind the "#", so it never reaches a server's log. */
function ResetPasswordPage() {
  const { enter } = useAuth()
  const linkToken = useLocation().hash.slice(1)
  const navigate = useNavigate()
  const action = useAction()
  const [mismatch, setMismatch] = useState<string | null>(null)

  if (!linkToken) {
    return (
      <FullPageMessage
        icon={KeyRound}
        title="This link is not complete"
        text="Open the link in the email again, or ask for a new one."
      >
        <Link to="/forgot-password" className={primaryButton}>
          Send me a new link
        </Link>
      </FullPageMessage>
    )
  }

  function submit(form: FormData) {
    const password = String(form.get('password'))
    if (password !== form.get('repeated')) {
      setMismatch('The two passwords are not the same.')
      return
    }
    setMismatch(null)
    void action.run(async () => {
      await enter(await chooseNewPassword(linkToken, password))
      navigate('/dashboard', { replace: true })
    })
  }

  return (
    <AccountForm
      title="Choose a new password"
      text="You are signed in here afterwards, and signed out on all other devices."
      onSubmit={submit}
    >
      <NewPasswordFields />
      <Problem text={mismatch ?? action.error} />
      <button type="submit" disabled={action.isBusy} className={`${primaryButton} w-full`}>
        {action.isBusy ? 'Saving...' : 'Save my new password'}
      </button>
      <p className="text-center text-slate-600">
        Link too old?{' '}
        <Link to="/forgot-password" className={textButton}>
          Get a new one
        </Link>
      </p>
    </AccountForm>
  )
}

export default ResetPasswordPage
