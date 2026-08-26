export type Role = 'LANDLORD' | 'TENANT'

export interface AuthUser {
  id: number
  email: string
  fullName?: string
  role: Role
}

export interface AuthSession {
  accessToken: string
  tokenType: string
  expiresInSeconds: number
  user: AuthUser
}
