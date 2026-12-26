import { useCallback } from 'react'
import { useNavigate, useParams } from 'react-router-dom'

import { Card, Hint, primaryButton, Problem } from '../components/ui/basics'
import { useAuth } from '../context/AuthContext'
import { useAction } from '../hooks/useAction'
import { useLoad } from '../hooks/useLoad'
import { acceptInvitation, getInvitation } from '../services/tripDetailsService'

function JoinTripPage() {
  const { invitation = '' } = useParams()
  const token = useAuth().token ?? ''
  const navigate = useNavigate()
  const action = useAction()
  const load = useCallback(
    () => getInvitation(invitation, token),
    [invitation, token],
  )
  const { data, error } = useLoad(load)

  function join() {
    void action.run(async () => {
      const { tripId } = await acceptInvitation(invitation, token)
      navigate(`/trips/${tripId}`, { replace: true })
    })
  }

  return (
    <div className="mx-auto max-w-md pt-10">
      <Card title="You are invited">
        {!data && <Hint>{error ?? 'Loading...'}</Hint>}
        {data && (
          <div className="space-y-4">
            <p className="text-slate-700">
              Join <strong>{data.tripTitle}</strong>. You will be able to{' '}
              {data.role === 'EDITOR'
                ? 'change the plan, vote and comment.'
                : 'see the plan, vote and comment.'}
            </p>
            <Problem text={action.error} />
            <button
              type="button"
              className={primaryButton}
              disabled={action.isBusy}
              onClick={join}
            >
              Join the trip
            </button>
          </div>
        )}
      </Card>
    </div>
  )
}

export default JoinTripPage
