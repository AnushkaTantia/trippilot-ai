import {
  createContext,
  useCallback,
  useContext,
  useEffect,
  useState,
  type ReactNode,
} from 'react'

import { ApiError, apiRequest } from '../lib/api'
import { freshToken, keepSession, onSessionEnd, signOut, wasSignedIn } from '../lib/session'
import type { LoginResponse } from '../types/auth'
import type { UserProfile } from '../types/user'

interface AuthContextType {
  user: UserProfile | null
  /** Stays the same while somebody is signed in. Requests replace it with the newest one. */
  token: string | null
  isAuthenticated: boolean
  isLoading: boolean
  /** Someone was signed in, but the server does not answer. */
  isUnreachable: boolean
  /** The login ended by itself, or on another device. */
  hasExpired: boolean
  /** Signs somebody in with what the server answered to a password, a code or a link. */
  enter: (login: LoginResponse) => Promise<void>
  /** Loads the name and the address again after a change. */
  reloadUser: () => Promise<void>
  logout: (nextPage?: string) => Promise<void>
}

const AuthContext = createContext<AuthContextType | undefined>(undefined)

interface Session {
  user: UserProfile
  token: string
}

const getProfile = (token: string) => apiRequest<UserProfile>('/api/v1/users/me', { token })

export function AuthProvider({ children }: { children: ReactNode }) {
  const [session, setSession] = useState<Session | null>(null)
  const [isLoading, setIsLoading] = useState(wasSignedIn)
  const [isUnreachable, setIsUnreachable] = useState(false)
  const [hasExpired, setHasExpired] = useState(false)

  useEffect(() => {
    onSessionEnd(() => {
      setSession(null)
      setHasExpired(true)
    })
  }, [])

  // Somebody who was signed in still is, after loading the site again.
  useEffect(() => {
    if (!wasSignedIn()) return
    let cancelled = false

    async function restore() {
      try {
        const token = await freshToken()
        const user = await getProfile(token)
        if (!cancelled) setSession({ user, token })
      } catch (error) {
        // Only the server's "no" ends the login, not a lost connection.
        const isRefused = error instanceof ApiError && error.status === 401
        if (!cancelled && !isRefused) setIsUnreachable(true)
      } finally {
        if (!cancelled) setIsLoading(false)
      }
    }

    void restore()

    return () => {
      cancelled = true
    }
  }, [])

  const enter = useCallback(async (login: LoginResponse) => {
    keepSession(login)
    const user = await getProfile(login.accessToken)
    setSession({ user, token: login.accessToken })
    setHasExpired(false)
    setIsUnreachable(false)
  }, [])

  // Loading the site again leaves nothing of this user in memory.
  const logout = useCallback(async (nextPage = '/') => {
    await signOut()
    window.location.assign(nextPage)
  }, [])

  const reloadUser = useCallback(async () => {
    const user = await getProfile('newest')
    setSession((old) => old && { ...old, user })
  }, [])

  const value: AuthContextType = {
    user: session?.user ?? null,
    token: session?.token ?? null,
    isAuthenticated: session !== null,
    isLoading,
    isUnreachable,
    hasExpired,
    enter,
    reloadUser,
    logout,
  }

  return (
    <AuthContext.Provider value={value}>
      {children}
    </AuthContext.Provider>
  )
}

// Custom hook for accessing authentication state.
// eslint-disable-next-line react-refresh/only-export-components -- the hook belongs to its provider
export function useAuth(): AuthContextType {
  const context = useContext(AuthContext)

  if (!context) {
    throw new Error('useAuth must be used within an AuthProvider')
  }

  return context
}
