import type { Location } from 'react-router-dom'

import type { GuestPlanIntent } from '../../lib/guestPlan'
import { Notice } from '../ui/basics'

/** What happens to the things a visitor made or chose, or null when there is nothing to say. */
function nextStep(from?: Partial<Location>): string | null {
  if (from?.pathname?.startsWith('/plan/guest/')) {
    const intent = from.state as Partial<GuestPlanIntent> | null
    if (!intent?.title) return null
    return intent.save
      ? `One more step, then "${intent.title}" is in your trips.`
      : `Your plan "${intent.title}" is kept.`
  }
  if (from?.pathname === '/trips/new') {
    const chosen = (from.state as { selectedPlaces?: unknown[] } | null)?.selectedPlaces
    return chosen?.length ? 'One more step to your trip. The places you chose are kept.' : null
  }
  return null
}

/** Tells visitors why they are asked to sign in, and that nothing is lost. */
function NextStepNotice({ from }: { from?: Location }) {
  const text = nextStep(from)
  return text && <Notice tone="info">{text}</Notice>
}

export default NextStepNotice
