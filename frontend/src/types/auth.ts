export interface RegisterRequest {
  email: string
  password: string
  firstName: string
  lastName: string
  /** The terms and the privacy policy that this person agrees to */
  policiesVersion: string
}

export interface LoginRequest {
  email: string
  password: string
  /** Stay signed in after the browser is closed */
  remember: boolean
}

export interface LoginResponse {
  accessToken: string
  tokenType: string
  /** Seconds */
  expiresIn: number
  userId: number
  email: string
  role: string
}

/** A browser in which this person is signed in */
export interface Device {
  id: number
  name: string
  lastUsedAt: string
  current: boolean
}
