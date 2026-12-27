import type { Location } from 'react-router-dom'

import { readPlanLink } from '../../lib/planLink'
import { Notice } from '../ui/basics'

/** Tells visitors who started a plan on the home page why they are asked to sign in. */
function NextStepNotice({ from }: { from?: Location }) {
  const wanted = from?.pathname === '/plan' && readPlanLink(new URLSearchParams(from.search))
  if (!wanted || !wanted.destination) return null

  return (
    <Notice tone="info">
      One more step to your plan for {wanted.destination.split(',')[0]}. Your answers are kept.
    </Notice>
  )
}

export default NextStepNotice
