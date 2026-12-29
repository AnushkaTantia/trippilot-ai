export type Gender = 'FEMALE' | 'MALE' | 'OTHER'
export type Berth = 'LOWER' | 'MIDDLE' | 'UPPER' | 'SIDE_LOWER' | 'SIDE_UPPER'
export type Seat = 'WINDOW' | 'AISLE'
export type Meal = 'VEGETARIAN' | 'NON_VEGETARIAN' | 'JAIN'

export interface TravellerDetails {
  /** As on the ID card */
  name: string
  /** For example "1960-05-01" */
  birthDate: string
  gender: Gender
  /** Wishes are null if they do not matter. */
  berth: Berth | null
  seat: Seat | null
  meal: Meal | null
}

/** Somebody whom the user saved, to fill in for every trip */
export interface Traveller extends TravellerDetails {
  id: number
}
