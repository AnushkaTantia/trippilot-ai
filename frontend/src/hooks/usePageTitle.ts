import { useEffect } from 'react'

import { newPageIsHere } from '../lib/newPage'

/** Names the browser tab, and tells screen readers about a new page. */
export function usePageTitle(title: string) {
  useEffect(() => {
    document.title = `${title} | TripPilot`
    newPageIsHere()
  }, [title])
}
