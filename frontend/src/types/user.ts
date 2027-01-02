
export interface UserProfile {
  userId: number
  email: string
  firstName: string
  lastName: string
  phone: string | null
  profileImageUrl: string | null
  bio: string | null
  /** To the newest terms and privacy policy */
  agreedToPolicies: boolean
  /** May open the admin area */
  admin: boolean
}
