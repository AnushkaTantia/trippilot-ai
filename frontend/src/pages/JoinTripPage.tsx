import { Users } from 'lucide-react'
import { useCallback } from 'react'
import { Link, useNavigate, useParams } from 'react-router-dom'

import FullPageMessage from '../components/common/FullPageMessage'
import { Loading, Page, primaryButton, Problem } from '../components/ui/basics'
import { useAuth } from '../context/AuthContext'
import { useAction } from '../hooks/useAction'
import { useLoad } from '../hooks/useLoad'
import { acceptInvitation, getInvitation } from '../services/tripDetailsService'

function JoinTripPage() {
  const { invitation = '' } = useParams()
  const token = useAuth().token ?? ''
  const navigate = useNavigate()
  const action = useAction()
  const load = useCallback(() => getInvitation(invitation, token), [invitation, token])
  const { data, error } = useLoad(load)

  if (error) {
    return (
      <FullPageMessage icon={Users} title="This invitation cannot be used" text={error}>
        <Link to="/dashboard" className={primaryButton}>
          Go to the home page
        </Link>
      </FullPageMessage>
    )
  }

  if (!data) {
    return (
      <Page title="You are invited" isNarrow>
        <Loading />
      </Page>
    )
  }

  function join() {
    void action.run(async () => {
      const { tripId } = await acceptInvitation(invitation, token)
      navigate(`/trips/${tripId}`, { replace: true })
    })
  }

  return (
    <FullPageMessage
      icon={Users}
      title={`Join "${data.tripTitle}"`}
      text={
        data.role === 'EDITOR'
          ? 'You are invited to this trip. You can change the plan, vote and comment.'
          : 'You are invited to this trip. You can see the plan, vote and comment.'
      }
    >
      <Problem text={action.error} />
      <button type="button" className={primaryButton} disabled={action.isBusy} onClick={join}>
        {action.isBusy ? 'Joining...' : 'Join the trip'}
      </button>
    </FullPageMessage>
  )
}

export default JoinTripPage
