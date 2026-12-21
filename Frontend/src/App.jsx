import React, { useEffect, useState } from 'react'
import { NavLink, Route, Routes } from 'react-router-dom'
import { api, GATEWAY_URL, getSavedUser, loginKeycloak, logoutKeycloak } from './api'

function AuthBar({ user, onAuth }) {
  const [busy, setBusy] = useState(false)
  const quickLogin = async (u, p) => {
    setBusy(true)
    try { onAuth(await loginKeycloak(u, p)) } catch (e) { alert('Erreur Keycloak: ' + (e.response?.data?.error_description || e.message)) }
    setBusy(false)
  }
  return (
    <div className="row">
      {user ? (
        <>
          <span className="badge">{user.username} ({user.roles.join(', ')})</span>
          <button className="btn sm outline" onClick={() => { logoutKeycloak(); onAuth(null) }}>Deconnexion</button>
        </>
      ) : (
        <>
          <button className="btn sm" disabled={busy} onClick={() => quickLogin('client1', 'client123')}>Login Client</button>
          <button className="btn sm outline" disabled={busy} onClick={() => quickLogin('artisan1', 'artisan123')}>Login Artisan</button>
          <button className="btn sm outline" disabled={busy} onClick={() => quickLogin('admin1', 'admin123')}>Login Admin</button>
        </>
      )}
    </div>
  )
}

function ClientHome({ user }) {
  const [offers, setOffers] = useState([])
  const [q, setQ] = useState('')
  const [city, setCity] = useState('')
  const [msg, setMsg] = useState(null)

  const load = async () => {
    const params = {}
    if (q) params.q = q
    if (city) params.city = city
    const { data } = await api.get('/api/offers', { params })
    setOffers(data)
  }
  useEffect(() => { load() }, [])

  const book = async (offer) => {
    if (!user) return setMsg({ err: true, text: 'Connectez-vous d abord (Login Client) pour reserver.' })
    try {
      const { data } = await api.post('/api/bookings', {
        clientId: user.username, offerId: offer.id, address: 'Tunis, Centre Ville', notes: 'Reservation depuis FixiGo Web'
      })
      setMsg({ err: false, text: `Reservation creee (#${data.id.slice(0,8)}) — ${offer.title} (${data.amount} DT)` })
    } catch (e) { setMsg({ err: true, text: e.response?.data?.message || e.message }) }
  }

  return (
    <div>
      <div className="hero">
        <div>
          <h1>FixiGo — Vos artisans de confiance</h1>
          <p>Catalogue, reservations en temps reel, paiements securises, factures PDF et notifications RabbitMQ sur une architecture microservices Spring Cloud.</p>
        </div>
        <div className="row">
          <input placeholder="Rechercher un service..." value={q} onChange={(e) => setQ(e.target.value)} />
          <input placeholder="Ville (ex: Tunis)" value={city} onChange={(e) => setCity(e.target.value)} />
          <button className="btn" onClick={load}>Filtrer</button>
        </div>
      </div>
      {msg && <div className={`alert ${msg.err ? 'err' : ''}`}>{msg.text}</div>}
      <div className="grid">
        {offers.map((o) => (
          <div className="card" key={o.id}>
            <div className="row" style={{ justifyContent: 'space-between', marginBottom: 8 }}>
              <span className="badge">{o.categoryName}</span>
              <span className="badge navy">{o.city}</span>
            </div>
            <h3>{o.title}</h3>
            <p style={{ color: '#64748B', fontSize: '0.88rem', marginBottom: 12 }}>{o.description || 'Intervention professionnelle garantie'} — par <b>{o.professionalName}</b></p>
            <div className="row" style={{ justifyContent: 'space-between' }}>
              <span className="price">{o.price} DT</span>
              <button className="btn sm" onClick={() => book(o)}>Reserver</button>
            </div>
          </div>
        ))}
      </div>
    </div>
  )
}

function ClientBookingsPayments({ user }) {
  const [bookings, setBookings] = useState([])
  const [payments, setPayments] = useState([])
  const [msg, setMsg] = useState(null)

  const load = async () => {
    if (!user) return
    try {
      const [b, p] = await Promise.all([api.get('/api/bookings'), api.get('/api/payments')])
      setBookings(b.data); setPayments(p.data)
    } catch (e) { setMsg({ err: true, text: 'Erreur API (verifiez votre connexion Keycloak): ' + (e.response?.status || e.message) }) }
  }
  useEffect(() => { load() }, [user])

  const pay = async (b) => {
    try {
      const { data } = await api.post('/api/payments', { bookingId: b.id, paymentMethod: 'CARD_SIMULATED', amount: b.amount })
      setMsg({ err: false, text: `Paiement valide ! Facture ${data.invoiceNumber} generee.` })
      load()
    } catch (e) { setMsg({ err: true, text: e.response?.data?.message || e.message }) }
  }

  const downloadPdf = async (invoiceId) => {
    const res = await api.get(`/api/invoices/${invoiceId}/pdf`, { responseType: 'blob' })
    const url = URL.createObjectURL(new Blob([res.data], { type: 'application/pdf' }))
    window.open(url, '_blank')
  }

  if (!user) return <div className="card">Connectez-vous via Keycloak (bouton en haut a droite) pour voir vos reservations et paiements.</div>
  return (
    <div>
      {msg && <div className={`alert ${msg.err ? 'err' : ''}`}>{msg.text}</div>}
      <div className="card" style={{ marginBottom: 20 }}>
        <h3>Mes Reservations ({bookings.length})</h3>
        <table>
          <thead><tr><th>Service</th><th>Client</th><th>Montant</th><th>Statut</th><th>Paye</th><th>Action</th></tr></thead>
          <tbody>
            {bookings.slice(0, 12).map((b) => (
              <tr key={b.id}>
                <td>{b.offerTitle || b.offerId.slice(0,8)}</td>
                <td>{b.clientId}</td>
                <td><b>{b.amount} DT</b></td>
                <td><span className="badge navy">{b.status}</span></td>
                <td>{b.paid ? 'Oui' : 'Non'}</td>
                <td>{b.status === 'COMPLETED' && !b.paid && <button className="btn sm" onClick={() => pay(b)}>Payer</button>}</td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>
      <div className="card">
        <h3>Mes Paiements & Factures ({payments.length})</h3>
        <table>
          <thead><tr><th>Facture</th><th>Client</th><th>Montant</th><th>Statut</th><th>PDF</th></tr></thead>
          <tbody>
            {payments.slice(0, 12).map((p) => (
              <tr key={p.id}>
                <td><b>{p.invoiceNumber}</b></td>
                <td>{p.clientId}</td>
                <td>{p.amount} DT</td>
                <td><span className="badge">{p.status}</span></td>
                <td>{p.invoiceId && <button className="btn sm navy" onClick={() => downloadPdf(p.invoiceId)}>Facture PDF</button>}</td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>
    </div>
  )
}

function ArtisanSpace({ user }) {
  const [bookings, setBookings] = useState([])
  const [slots, setSlots] = useState([])
  const [notifs, setNotifs] = useState([])
  const [msg, setMsg] = useState(null)

  const load = async () => {
    if (!user) return
    try {
      const [b, s, n] = await Promise.all([api.get('/api/bookings'), api.get('/api/slots'), api.get('/api/notifications')])
      setBookings(b.data); setSlots(s.data); setNotifs(n.data)
    } catch (e) { setMsg({ err: true, text: e.response?.status === 403 ? 'Acces reserve aux artisans/admins.' : e.message }) }
  }
  useEffect(() => { load() }, [user])

  const transition = async (id, action) => {
    try {
      await api.patch(`/api/bookings/${id}/${action}`, { changedBy: user.username })
      setMsg({ err: false, text: `Reservation ${action} avec succes !` })
      load()
    } catch (e) { setMsg({ err: true, text: e.response?.data?.message || `Erreur ${e.response?.status}` }) }
  }

  if (!user) return <div className="card">Connectez-vous en tant qu'Artisan (<code>artisan1</code>) pour gerer vos interventions et creneaux.</div>
  return (
    <div>
      {msg && <div className={`alert ${msg.err ? 'err' : ''}`}>{msg.text}</div>}
      <div className="card" style={{ marginBottom: 20 }}>
        <h3>Interventions Artisan ({bookings.length})</h3>
        <table>
          <thead><tr><th>Service</th><th>Adresse</th><th>Montant</th><th>Statut</th><th>Actions</th></tr></thead>
          <tbody>
            {bookings.slice(0, 12).map((b) => (
              <tr key={b.id}>
                <td>{b.offerTitle}</td>
                <td>{b.address}</td>
                <td>{b.amount} DT</td>
                <td><span className="badge navy">{b.status}</span></td>
                <td className="row">
                  {b.status === 'PENDING' && <button className="btn sm" onClick={() => transition(b.id, 'accept')}>Accepter</button>}
                  {b.status === 'ACCEPTED' && <button className="btn sm navy" onClick={() => transition(b.id, 'complete')}>Terminer</button>}
                </td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>
      <div className="grid">
        <div className="card">
          <h3>Agenda & Creneaux MongoDB ({slots.length})</h3>
          {slots.slice(0, 6).map((s) => (
            <div key={s.id} style={{ padding: '8px 0', borderBottom: '1px solid #E2E8F0' }}>
              <b>{s.date}</b> ({s.startTime} - {s.endTime}) — <span className={`badge ${s.available ? '' : 'warn'}`}>{s.available ? 'Disponible' : 'Bloque'}</span>
            </div>
          ))}
        </div>
        <div className="card">
          <h3>Notifications RabbitMQ ({notifs.length})</h3>
          {notifs.slice(0, 6).map((n) => (
            <div key={n.id} style={{ padding: '8px 0', borderBottom: '1px solid #E2E8F0' }}>
              <span className="badge navy">{n.type}</span> <b>{n.title}</b>
            </div>
          ))}
        </div>
      </div>
    </div>
  )
}

function AdminSpace({ user }) {
  const [stats, setStats] = useState(null)
  const [payments, setPayments] = useState([])
  const [complaints, setComplaints] = useState([])
  const [msg, setMsg] = useState(null)

  const load = async () => {
    if (!user) return
    try {
      const [st, p, c] = await Promise.all([api.get('/api/payments/stats'), api.get('/api/payments'), api.get('/api/complaints')])
      setStats(st.data); setPayments(p.data); setComplaints(c.data)
    } catch (e) { setMsg({ err: true, text: e.response?.status === 403 ? 'Acces 403 Forbidden : connectez-vous en ADMIN (admin1)!' : e.message }) }
  }
  useEffect(() => { load() }, [user])

  const refund = async (id) => {
    try {
      await api.post(`/api/payments/${id}/refunds`, { amount: 10, reason: 'Remboursement Admin' })
      setMsg({ err: false, text: 'Remboursement 10 DT effectue !' }); load()
    } catch (e) { setMsg({ err: true, text: e.response?.data?.message || e.message }) }
  }

  if (!user) return <div className="card">Connectez-vous en tant qu'Administrateur (<code>admin1</code>) pour acceder au tableau de bord financier.</div>
  return (
    <div>
      {msg && <div className={`alert ${msg.err ? 'err' : ''}`}>{msg.text}</div>}
      {stats && (
        <div className="stat-grid">
          <div className="stat-card"><div>Transactions</div><div className="val">{stats.totalPayments}</div></div>
          <div className="stat-card"><div>Revenu Brut</div><div className="val">{stats.totalGrossAmount} DT</div></div>
          <div className="stat-card"><div>Remboursements</div><div className="val">{stats.totalRefundedAmount} DT</div></div>
          <div className="stat-card"><div>Revenu Net</div><div className="val">{stats.netRevenue} DT</div></div>
        </div>
      )}
      <div className="card" style={{ marginBottom: 20 }}>
        <h3>Transactions & Remboursements</h3>
        <table>
          <thead><tr><th>Facture</th><th>Client</th><th>Montant</th><th>Statut</th><th>Action</th></tr></thead>
          <tbody>
            {payments.slice(0, 10).map((p) => (
              <tr key={p.id}>
                <td>{p.invoiceNumber}</td><td>{p.clientId}</td><td>{p.amount} DT</td><td><span className="badge">{p.status}</span></td>
                <td>{p.status !== 'REFUNDED' && <button className="btn sm outline" onClick={() => refund(p.id)}>Rembourser 10 DT</button>}</td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>
      <div className="card">
        <h3>Reclamations Clients ({complaints.length})</h3>
        <table>
          <thead><tr><th>Sujet</th><th>Client</th><th>Statut</th><th>Resolution</th></tr></thead>
          <tbody>
            {complaints.map((c) => (
              <tr key={c.id}><td>{c.subject}</td><td>{c.clientId}</td><td><span className="badge navy">{c.status}</span></td><td>{c.resolutionNote || '-'}</td></tr>
            ))}
          </tbody>
        </table>
      </div>
    </div>
  )
}

export default function App() {
  const [user, setUser] = useState(getSavedUser())
  return (
    <>
      <nav className="navbar">
        <div className="brand">Fixi<span>Go</span></div>
        <div className="nav-links">
          <NavLink to="/" end>Catalogue</NavLink>
          <NavLink to="/client">Espace Client</NavLink>
          <NavLink to="/artisan">Espace Artisan</NavLink>
          <NavLink to="/admin">Administration</NavLink>
          <a href={`${GATEWAY_URL}/swagger-ui/index.html`} target="_blank" rel="noreferrer">Swagger</a>
        </div>
        <AuthBar user={user} onAuth={setUser} />
      </nav>
      <div className="container">
        <Routes>
          <Route path="/" element={<ClientHome user={user} />} />
          <Route path="/client" element={<ClientBookingsPayments user={user} />} />
          <Route path="/artisan" element={<ArtisanSpace user={user} />} />
          <Route path="/admin" element={<AdminSpace user={user} />} />
        </Routes>
      </div>
    </>
  )
}
