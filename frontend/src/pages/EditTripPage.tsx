import { useCallback } from 'react'
import { useNavigate, useParams } from 'react-router-dom'

import TripForm from '../components/trips/TripForm'
import { tripToFormValues } from '../components/trips/tripFormValues'
import TripProblem from '../components/trips/TripProblem'
import { Loading, Page } from '../components/ui/basics'
import { useAuth } from '../context/AuthContext'
import { useLoad } from '../hooks/useLoad'
import { getTripById, updateTrip } from '../services/tripService'

function EditTripPage() {
  const tripId = Number(useParams().tripId)
  const token = useAuth().token ?? ''
  const navigate = useNavigate()
  const load = useCallback(() => getTripById(tripId, token), [tripId, token])
  const { data: trip, error, isMissing, reload } = useLoad(load)

  if (!trip && error) {
    return <TripProblem text={error} isMissing={isMissing} onRetry={reload} />
  }

  return (
    <Page
      title="Edit trip"
      text={trip?.title}
      back={{ to: `/trips/${tripId}`, label: 'Back to the trip' }}
      isNarrow
    >
      {trip ? (
        <TripForm
          initialValues={tripToFormValues(trip)}
          submitLabel="Save changes"
          cancelTo={`/trips/${tripId}`}
          onSubmit={async (request) => {
            await updateTrip(tripId, request, token)
            navigate(`/trips/${tripId}`, {
              replace: true,
              state: { successMessage: 'Your changes are saved.' },
            })
          }}
        />
      ) : (
        <Loading cards={2} />
      )}
    </Page>
  )
}

export default EditTripPage
