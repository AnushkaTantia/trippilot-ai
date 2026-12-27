import type { Location } from 'react-router-dom'

const KEY = 'trippilot_guest_plan'

export interface GuestPlanNote {
  key: string
  title: string
}

/** Remembers the last plan of a visitor in this browser. The plan itself is on the server. */
export function rememberGuestPlan(note: GuestPlanNote) {
  try {
    localStorage.setItem(KEY, JSON.stringify(note))
  } catch {
    // Some browsers do not allow it. The address of the page still opens the plan.
  }
}

export function lastGuestPlan(): GuestPlanNote | null {
  try {
    const note = JSON.parse(localStorage.getItem(KEY) ?? 'null') as Partial<GuestPlanNote> | null
    return typeof note?.key === 'string' && typeof note.title === 'string'
      ? { key: note.key, title: note.title }
      : null
  } catch {
    return null
  }
}

export function forgetGuestPlan(key: string) {
  if (lastGuestPlan()?.key !== key) return
  try {
    localStorage.removeItem(KEY)
  } catch {
    // Nothing was remembered then.
  }
}

export const guestPlanPath = (key: string) => `/plan/guest/${encodeURIComponent(key)}`

/** What to do with a visitor's plan once they are signed in. */
export interface GuestPlanIntent {
  title: string
  /** Save it as a trip, because they pressed "Save this trip". */
  save: boolean
}

/** Where to go after signing up: back to the plan, which is then moved into the account. */
export function backToGuestPlan(note: GuestPlanNote, save: boolean): { from: Partial<Location> } {
  const intent: GuestPlanIntent = { title: note.title, save }
  return { from: { pathname: guestPlanPath(note.key), search: '', hash: '', state: intent } }
}
