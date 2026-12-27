import { useState } from 'react'
import { Link } from 'react-router-dom'

import { guestPlanPath, lastGuestPlan, type GuestPlanIntent } from '../../lib/guestPlan'
import { Notice } from '../ui/basics'

/** Reminds people of the plan they made in this browser before they signed in. */
function GuestPlanOffer() {
  const [note] = useState(lastGuestPlan)
  if (!note) return null

  const intent: GuestPlanIntent = { title: note.title, save: false }
  return (
    <Notice tone="info">
      You made a plan before you signed in: {note.title}.{' '}
      <Link to={guestPlanPath(note.key)} state={intent} className="font-semibold underline">
        Open it
      </Link>
    </Notice>
  )
}

export default GuestPlanOffer
