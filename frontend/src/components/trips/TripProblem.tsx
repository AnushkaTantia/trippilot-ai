import { Luggage } from 'lucide-react'
import { Link } from 'react-router-dom'

import FullPageMessage from '../common/FullPageMessage'
import { primaryButton, secondaryButton } from '../ui/basics'

interface TripProblemProps {
  text: string
  isMissing?: boolean
  onRetry?: () => void
}

/** Shown instead of a trip that cannot be opened. */
function TripProblem({ text, isMissing, onRetry }: TripProblemProps) {
  return (
    <FullPageMessage
      icon={Luggage}
      title="We cannot open this trip"
      text={
        isMissing
          ? 'It may have been deleted, or it belongs to another account. Ask the person who planned it for an invitation.'
          : text
      }
    >
      <Link to="/trips" className={primaryButton}>
        My trips
      </Link>
      {onRetry && !isMissing && (
        <button type="button" onClick={onRetry} className={secondaryButton}>
          Try again
        </button>
      )}
    </FullPageMessage>
  )
}

export default TripProblem
