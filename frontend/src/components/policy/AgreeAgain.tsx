import type { FormEvent } from 'react'
import { Link } from 'react-router-dom'

import { useAuth } from '../../context/AuthContext'
import { useAction } from '../../hooks/useAction'
import { agreeToPolicies } from '../../services/authService'
import { Card, Page, primaryButton, Problem, textButton } from '../ui/basics'
import ConsentBoxes from './ConsentBoxes'

/** Takes the place of a page until somebody has agreed to the newest terms. */
function AgreeAgain() {
  const { token, reloadUser, logout } = useAuth()
  const agreeing = useAction()
  const leaving = useAction()

  function submit(event: FormEvent) {
    event.preventDefault()
    void agreeing.run(async () => {
      await agreeToPolicies(token ?? '')
      await reloadUser()
    })
  }

  return (
    <Page
      title="Please have a look at our terms"
      text="They are new, or they have changed. Your trips are safe and wait for you."
      isNarrow
    >
      <Card>
        <form onSubmit={submit} className="space-y-6">
          <ConsentBoxes />
          <Problem text={agreeing.error ?? leaving.error} />
          <button type="submit" disabled={agreeing.isBusy} className={primaryButton}>
            {agreeing.isBusy ? 'One moment...' : 'Agree and go on'}
          </button>
          <p className="border-t border-slate-200 pt-5 text-slate-600">
            You do not agree? Then you can{' '}
            <Link to="/account" className={textButton}>
              download or delete your data
            </Link>
            , or{' '}
            <button
              type="button"
              disabled={leaving.isBusy}
              className={textButton}
              onClick={() => void leaving.run(() => logout())}
            >
              sign out
            </button>
            .
          </p>
        </form>
      </Card>
    </Page>
  )
}

export default AgreeAgain
