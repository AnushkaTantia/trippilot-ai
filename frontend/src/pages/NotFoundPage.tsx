import { Signpost } from 'lucide-react'
import { Link } from 'react-router-dom'

import FullPageMessage from '../components/common/FullPageMessage'
import { primaryButton, secondaryButton } from '../components/ui/basics'

function NotFoundPage() {
  return (
    <FullPageMessage
      icon={Signpost}
      title="This page does not exist"
      text="The address may be mistyped, or the page has moved."
    >
      <Link to="/" className={primaryButton}>
        Go to the home page
      </Link>
      <Link to="/plan" className={secondaryButton}>
        Plan a trip
      </Link>
      <Link to="/help" className={secondaryButton}>
        Get help
      </Link>
    </FullPageMessage>
  )
}

export default NotFoundPage
