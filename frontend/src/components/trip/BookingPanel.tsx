import { useCallback } from 'react'

import { useAuth } from '../../context/AuthContext'
import { useLoad } from '../../hooks/useLoad'
import { getTripTravellers } from '../../services/travellerService'
import { Loading, Problem } from '../ui/basics'
import DemoBooking from './DemoBooking'
import OwnBookings from './OwnBookings'
import TripPeople from './TripPeople'

interface BookingPanelProps {
  tripId: number
  canEdit: boolean
  onStatusChange: () => void
}

function BookingPanel({ tripId, canEdit, onStatusChange }: BookingPanelProps) {
  const token = useAuth().token ?? ''
  const load = useCallback(() => getTripTravellers(tripId, token), [tripId, token])
  const { data, error, reload } = useLoad(load)

  return (
    <div className="space-y-8">
      <OwnBookings tripId={tripId} canEdit={canEdit} people={data?.travellers ?? []}>
        <Problem text={error} onRetry={reload} />
        {!data && !error && <Loading />}
        {data && <TripPeople tripId={tripId} canEdit={canEdit} onTrip={data} onChange={reload} />}
      </OwnBookings>
      <DemoBooking tripId={tripId} onStatusChange={onStatusChange} />
    </div>
  )
}

export default BookingPanel
