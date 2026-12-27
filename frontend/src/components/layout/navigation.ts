import { CircleUserRound, Compass, House, Luggage, Route, type LucideIcon } from 'lucide-react'

interface NavigationItem {
  label: string
  path: string
  icon: LucideIcon
}

export const PLAN: NavigationItem = { label: 'Plan a trip', path: '/plan', icon: Route }
export const TRIPS: NavigationItem = { label: 'My trips', path: '/trips', icon: Luggage }
export const EXPLORE: NavigationItem = { label: 'Explore', path: '/destinations', icon: Compass }
export const HOME: NavigationItem = { label: 'Home', path: '/dashboard', icon: House }
export const START: NavigationItem = { label: 'Home', path: '/', icon: House }
export const SIGN_IN: NavigationItem = { label: 'Sign in', path: '/login', icon: CircleUserRound }
