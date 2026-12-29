import { HeartHandshake } from 'lucide-react'
import { Link } from 'react-router-dom'

import FullPageMessage from '../components/common/FullPageMessage'
import { primaryButton } from '../components/ui/basics'

/** Shown once an account is deleted. */
function GoodbyePage() {
  return (
    <FullPageMessage
      icon={HeartHandshake}
      title="Your account is deleted"
      text="Your data is deleted too. Only what you shared with others stays with them, without your name. Thank you for travelling with us."
    >
      <Link to="/" className={primaryButton}>
        Go to the start page
      </Link>
    </FullPageMessage>
  )
}

export default GoodbyePage
