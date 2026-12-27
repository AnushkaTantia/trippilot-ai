
import {
  createContext,
  useCallback,
  useContext,
  useEffect,
  useState,
  type ReactNode,
} from 'react'

import { ApiError, apiRequest, onSessionExpired } from '../lib/api'
import { loginUser, registerUser } from '../services/authService'

import type {
  LoginRequest,
  RegisterRequest,
  RegisterResponse,
} from '../types/auth'

import type { UserProfile } from '../types/user'

interface AuthContextType {
  user: UserProfile | null
  token: string | null
  isAuthenticated: boolean
  isLoading: boolean
  /** Someone was signed in, but the server does not answer. */
  isUnreachable: boolean
  /** The user was signed out because too much time had passed. */
  hasExpired: boolean
  login: (request: LoginRequest) => Promise<void>
  register: (request: RegisterRequest) => Promise<RegisterResponse>
  logout: () => void
}

const AuthContext = createContext<AuthContextType | undefined>(undefined)

const TOKEN_KEY = 'trippilot_access_token'

interface AuthProviderProps {
  children: ReactNode
}

export function AuthProvider({ children }: AuthProviderProps) {
  const [user, setUser] = useState<UserProfile | null>(null)
  const [token, setToken] = useState<string | null>(null)
  const [isLoading, setIsLoading] = useState(true)

  const [isUnreachable, setIsUnreachable] = useState(false)
  const [hasExpired, setHasExpired] = useState(false)

  // Loading the site again leaves nothing of this user in memory.
  const logout = useCallback(() => {
    sessionStorage.removeItem(TOKEN_KEY)
    window.location.assign('/')
  }, [])

  useEffect(() => {
    onSessionExpired(() => {
      sessionStorage.removeItem(TOKEN_KEY)
      setToken(null)
      setUser(null)
      setHasExpired(true)
    })
  }, [])

  // Restore the session when the application loads.
  useEffect(() => {
    let cancelled = false

    async function restoreSession() {
      const savedToken = sessionStorage.getItem(TOKEN_KEY)

      if (!savedToken) {
        setIsLoading(false)
        return
      }

      try {
        const profile = await apiRequest<UserProfile>('/api/v1/users/me', {
          method: 'GET',
          token: savedToken,
        })

        if (!cancelled) {
          setToken(savedToken)
          setUser(profile)
        }
      } catch (error) {
        if (cancelled) return
        // Only the server's "no" ends the session, not a lost connection.
        if (error instanceof ApiError && error.status >= 400 && error.status < 500) {
          sessionStorage.removeItem(TOKEN_KEY)
        } else {
          setIsUnreachable(true)
        }
      } finally {
        if (!cancelled) {
          setIsLoading(false)
        }
      }
    }

    restoreSession()

    return () => {
      cancelled = true
    }
  }, [])

  // Login and retrieve the user's profile.
  const login = useCallback(async (request: LoginRequest) => {
    const response = await loginUser(request)

    sessionStorage.setItem(TOKEN_KEY, response.accessToken)

    try {
      const profile = await apiRequest<UserProfile>('/api/v1/users/me', {
        method: 'GET',
        token: response.accessToken,
      })

      setToken(response.accessToken)
      setUser(profile)
      setHasExpired(false)
      setIsUnreachable(false)
    } catch (error) {
      sessionStorage.removeItem(TOKEN_KEY)
      setToken(null)
      setUser(null)
      throw error
    }
  }, [])

  // Registration does not automatically log in the user.
  const register = useCallback(
    async (request: RegisterRequest) => {
      return registerUser(request)
    },
    [],
  )

  const value: AuthContextType = {
    user,
    token,
    isAuthenticated: Boolean(user && token),
    isLoading,
    isUnreachable,
    hasExpired,
    login,
    register,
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
