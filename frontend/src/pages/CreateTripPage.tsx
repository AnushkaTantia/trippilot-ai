import { useLocation, useNavigate } from 'react-router-dom'

import TripForm from '../components/trips/TripForm'
import { emptyTripForm } from '../components/trips/tripFormValues'
import { Notice, Page } from '../components/ui/basics'
import { useAuth } from '../context/AuthContext'
import { errorText } from '../lib/format'
import { placeName, toActivity } from '../lib/places'
import { addTripActivities } from '../services/tripActivityService'
import { createTrip } from '../services/tripService'
import type { PlaceSearchResult } from '../types/destination'
import type { CreateTripRequest } from '../types/trip'

interface CreateTripState {
  selectedPlaces?: PlaceSearchResult[]
}

function CreateTripPage() {
  const token = useAuth().token ?? ''
  const navigate = useNavigate()
  const places = (useLocation().state as CreateTripState | null)?.selectedPlaces ?? []

  async function create(request: CreateTripRequest) {
    const trip = await createTrip(request, token)
    let warningMessage: string | undefined
    if (places.length > 0) {
      try {
        await addTripActivities(trip.id, { activities: places.map(toActivity) }, token)
      } catch (error) {
        warningMessage = `Your chosen places could not be saved. ${errorText(error)}`
      }
    }
    navigate(`/trips/${trip.id}`, {
      replace: true,
      state: { successMessage: 'Your trip is saved.', warningMessage },
    })
  }

  return (
    <Page
      title="Add a trip by hand"
      text="For a trip you have planned yourself. You can keep its bookings, costs and group here."
      back={{ to: '/trips', label: 'My trips' }}
      isNarrow
    >
      <div className="space-y-6">
        {places.length > 0 && (
          <Notice tone="info">
            These places are saved with the trip: {places.map(placeName).join(', ')}.
          </Notice>
        )}
        <TripForm
          initialValues={emptyTripForm}
          submitLabel="Save trip"
          cancelTo="/trips"
          onSubmit={create}
        />
      </div>
    </Page>
  )
}

export default CreateTripPage
