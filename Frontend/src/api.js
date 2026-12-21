import axios from 'axios'
import { KEYCLOAK_TOKEN_URL, parseJwtUser } from './keycloak'

export const GATEWAY_URL = import.meta.env.VITE_GATEWAY_URL || 'http://localhost:9090'

export const api = axios.create({ baseURL: GATEWAY_URL })

api.interceptors.request.use((config) => {
  const token = localStorage.getItem('fixigo_token')
  if (token) config.headers.Authorization = `Bearer ${token}`
  return config
})

export async function loginKeycloakDirect(username, password) {
  const params = new URLSearchParams()
  params.append('grant_type', 'password')
  params.append('client_id', 'fixigo-frontend')
  params.append('username', username)
  params.append('password', password)
  const { data } = await axios.post(KEYCLOAK_TOKEN_URL, params, {
    headers: { 'Content-Type': 'application/x-www-form-urlencoded' }
  })
  const user = parseJwtUser(data.access_token)
  localStorage.setItem('fixigo_token', data.access_token)
  localStorage.setItem('fixigo_user', JSON.stringify(user))
  return { ...user, token: data.access_token }
}

export function logoutLocal() {
  localStorage.removeItem('fixigo_token')
  localStorage.removeItem('fixigo_id_token')
  localStorage.removeItem('fixigo_user')
}

export function getSavedUser() {
  try {
    const raw = localStorage.getItem('fixigo_user')
    const token = localStorage.getItem('fixigo_token')
    if (!raw || !token) return null
    const user = JSON.parse(raw)
    if (user.exp && user.exp * 1000 < Date.now()) {
      logoutLocal()
      return null
    }
    return user
  } catch {
    return null
  }
}
