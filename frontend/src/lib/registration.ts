/** An account that waits for its code. Phones may load the page again after a look at the email. */
export interface PendingRegistration {
  id: string
  email: string
}

const KEY = 'trippilot_registration'

export function readRegistration(): PendingRegistration | null {
  try {
    const saved = JSON.parse(sessionStorage.getItem(KEY) ?? 'null') as Partial<PendingRegistration> | null
    return saved?.id && saved.email ? { id: saved.id, email: saved.email } : null
  } catch {
    return null
  }
}

export function saveRegistration(registration: PendingRegistration | null) {
  try {
    if (registration) sessionStorage.setItem(KEY, JSON.stringify(registration))
    else sessionStorage.removeItem(KEY)
  } catch {
    // Without storage, the form has to be filled in again after loading the page.
  }
}
