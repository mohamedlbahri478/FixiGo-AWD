export const KEYCLOAK_BASE_URL =
  import.meta.env.VITE_KEYCLOAK_BASE_URL || 'http://localhost:8181'
export const KEYCLOAK_REALM = 'FixiGo'
export const KEYCLOAK_CLIENT_ID = 'fixigo-frontend'

export const OIDC_BASE = `${KEYCLOAK_BASE_URL}/realms/${KEYCLOAK_REALM}/protocol/openid-connect`
export const KEYCLOAK_AUTH_URL = `${OIDC_BASE}/auth`
export const KEYCLOAK_TOKEN_URL = `${OIDC_BASE}/token`
export const KEYCLOAK_LOGOUT_URL = `${OIDC_BASE}/logout`

function base64UrlEncode(bytes) {
  let str = ''
  bytes.forEach((b) => { str += String.fromCharCode(b) })
  return btoa(str).replace(/\+/g, '-').replace(/\//g, '_').replace(/=+$/, '')
}

function randomString(len = 64) {
  const arr = new Uint8Array(len)
  crypto.getRandomValues(arr)
  return base64UrlEncode(arr)
}

async function sha256(plain) {
  const data = new TextEncoder().encode(plain)
  const hash = await crypto.subtle.digest('SHA-256', data)
  return base64UrlEncode(new Uint8Array(hash))
}

export function parseJwtUser(accessToken) {
  const payload = JSON.parse(atob(accessToken.split('.')[1].replace(/-/g, '+').replace(/_/g, '/')))
  const roles = (payload.realm_access?.roles || []).filter((r) =>
    ['CLIENT', 'ARTISAN', 'ADMIN'].includes(r)
  )
  return {
    username: payload.preferred_username,
    name: payload.name || payload.preferred_username,
    email: payload.email || '',
    roles,
    exp: payload.exp
  }
}

export async function startKeycloakLogin() {
  const verifier = randomString(48)
  const challenge = await sha256(verifier)
  const state = randomString(16)
  sessionStorage.setItem('fixigo_pkce_verifier', verifier)
  sessionStorage.setItem('fixigo_pkce_state', state)
  const redirectUri = window.location.origin + '/'
  const params = new URLSearchParams({
    client_id: KEYCLOAK_CLIENT_ID,
    response_type: 'code',
    scope: 'openid profile email',
    redirect_uri: redirectUri,
    code_challenge: challenge,
    code_challenge_method: 'S256',
    state
  })
  window.location.href = `${KEYCLOAK_AUTH_URL}?${params.toString()}`
}

export async function handleKeycloakCallback() {
  const url = new URL(window.location.href)
  const code = url.searchParams.get('code')
  const state = url.searchParams.get('state')
  if (!code) return null

  const savedState = sessionStorage.getItem('fixigo_pkce_state')
  const verifier = sessionStorage.getItem('fixigo_pkce_verifier')
  sessionStorage.removeItem('fixigo_pkce_state')
  sessionStorage.removeItem('fixigo_pkce_verifier')

  // Clean query params from URL bar
  url.searchParams.delete('code')
  url.searchParams.delete('state')
  url.searchParams.delete('session_state')
  url.searchParams.delete('iss')
  window.history.replaceState({}, document.title, url.pathname + url.search)

  if (!verifier || (savedState && state && savedState !== state)) {
    throw new Error('PKCE state mismatch')
  }

  const body = new URLSearchParams({
    grant_type: 'authorization_code',
    client_id: KEYCLOAK_CLIENT_ID,
    code,
    redirect_uri: window.location.origin + '/',
    code_verifier: verifier
  })

  const resp = await fetch(KEYCLOAK_TOKEN_URL, {
    method: 'POST',
    headers: { 'Content-Type': 'application/x-www-form-urlencoded' },
    body
  })
  if (!resp.ok) {
    const txt = await resp.text()
    throw new Error(`Token exchange failed (${resp.status}): ${txt}`)
  }
  const data = await resp.json()
  const user = parseJwtUser(data.access_token)
  localStorage.setItem('fixigo_token', data.access_token)
  if (data.id_token) localStorage.setItem('fixigo_id_token', data.id_token)
  localStorage.setItem('fixigo_user', JSON.stringify(user))
  return { ...user, token: data.access_token }
}

export function logoutKeycloakRedirect() {
  const idToken = localStorage.getItem('fixigo_id_token')
  localStorage.removeItem('fixigo_token')
  localStorage.removeItem('fixigo_id_token')
  localStorage.removeItem('fixigo_user')
  const params = new URLSearchParams({
    client_id: KEYCLOAK_CLIENT_ID,
    post_logout_redirect_uri: window.location.origin + '/'
  })
  if (idToken) params.set('id_token_hint', idToken)
  window.location.href = `${KEYCLOAK_LOGOUT_URL}?${params.toString()}`
}
