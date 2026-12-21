import axios from 'axios'

export const GATEWAY_URL = import.meta.env.VITE_GATEWAY_URL || 'http://localhost:9000'
export const KEYCLOAK_TOKEN_URL = import.meta.env.VITE_KEYCLOAK_URL || 'http://localhost:8180/realms/FixiGo/protocol/openid-connect/token'

export const api = axios.create({ baseURL: GATEWAY_URL })

api.interceptors.request.use((config) => {
  const token = localStorage.getItem('fixigo_token')
  if (token) config.headers.Authorization = `Bearer ${token}`
  return config
})

export async function loginKeycloak(username, password) {
  const params = new URLSearchParams()
  params.append('grant_type', 'password')
  params.append('client_id', 'fixigo-frontend')
  params.append('username', username)
  params.append('password', password)
  const { data } = await axios.post(KEYCLOAK_TOKEN_URL, params, {
    headers: { 'Content-Type': 'application/x-www-form-urlencoded' }
  })
  const payload = JSON.parse(atob(data.access_token.split('.')[1]))
  const roles = (payload.realm_access?.roles || []).filter((r) => ['CLIENT', 'ARTISAN', 'ADMIN'].includes(r))
  localStorage.setItem('fixigo_token', data.access_token)
  localStorage.setItem('fixigo_user', JSON.stringify({ username: payload.preferred_username, roles }))
  return { username: payload.preferred_username, roles, token: data.access_token }
}

export function logoutKeycloak() {
  localStorage.removeItem('fixigo_token')
  localStorage.removeItem('fixigo_user')
}

export function getSavedUser() {
  try { return JSON.parse(localStorage.getItem('fixigo_user') || 'null') } catch { return null }
}
