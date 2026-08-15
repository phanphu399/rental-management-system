export interface Tenant {
  id: number
  fullName: string
  dob: string | null
  phone: string | null
  email: string | null
  userId: number | null
  createdBy: number
  createdAt: string
  updatedAt: string
}
