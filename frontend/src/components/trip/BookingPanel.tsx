import DemoBooking from './DemoBooking'
import OwnBookings from './OwnBookings'

interface BookingPanelProps {
  tripId: number
  canEdit: boolean
  onStatusChange: () => void
}

function BookingPanel({ tripId, canEdit, onStatusChange }: BookingPanelProps) {
  return (
    <div className="space-y-8">
      <OwnBookings tripId={tripId} canEdit={canEdit} />
      <DemoBooking tripId={tripId} onStatusChange={onStatusChange} />
    </div>
  )
}

export default BookingPanel
