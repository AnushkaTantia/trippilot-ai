import { apiRequest } from '../lib/api'
import type { Device, LoginRequest, LoginResponse, RegisterRequest } from '../types/auth'

function post<T>(path: string, body?: unknown): Promise<T> {
  return apiRequest<T>(`/api/v1/auth${path}`, {
    method: 'POST',
    body: body === undefined ? undefined : JSON.stringify(body),
    // Lets the server set the cookie that keeps people signed in
    credentials: 'include',
  })
}

/** Sends a code to the address. The account is made once the code is typed. */
export async function askForAccount(request: RegisterRequest): Promise<string> {
  const { registrationId } = await post<{ registrationId: string }>('/register', request)
  return registrationId
}

export const sendNewCode = (registrationId: string) =>
  post<void>(`/register/${registrationId}/code`)

export const confirmAccount = (registrationId: string, code: string, remember: boolean) =>
  post<LoginResponse>(`/register/${registrationId}/confirm`, { code, remember })

export const loginUser = (request: LoginRequest) => post<LoginResponse>('/login', request)

export const sendPasswordLink = (email: string) => post<void>('/password/forgot', { email })

export const chooseNewPassword = (linkToken: string, password: string) =>
  post<LoginResponse>('/password/reset', { token: linkToken, password })

export const getDevices = (token: string) =>
  apiRequest<Device[]>('/api/v1/auth/sessions', { token })

export const signOutDevice = (id: number, token: string) =>
  apiRequest<void>(`/api/v1/auth/sessions/${id}`, { method: 'DELETE', token })

export const signOutOtherDevices = (token: string) =>
  apiRequest<void>('/api/v1/auth/sessions', { method: 'DELETE', token })
