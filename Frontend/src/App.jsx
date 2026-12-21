import React, { useEffect, useState } from 'react'
import { NavLink, Route, Routes, useNavigate } from 'react-router-dom'
import { api, GATEWAY_URL, getSavedUser, loginKeycloakDirect, logoutLocal } from './api'
import { handleKeycloakCallback, logoutKeycloakRedirect, startKeycloakLogin } from './keycloak'

function hasRole(user, allowed) {
  if (!user || !user.roles) return false
  return allowed.some((r) => user.roles.includes(r))
}

function RequireRole({ user, roles, children }) {
  if (!user) {
    return (
      <div className="forbidden-box">
        <h2>Authentification requise (401)</h2>
        <p>Connectez-vous via Keycloak pour accéder à cet espace ({roles.join(' / ')}).</p>
        <button className="btn" onClick={() => startKeycloakLogin()}>Se connecter avec Keycloak</button>
      </div>
    )
  }
  if (!hasRole(user, roles)) {
    return (
      <div className="forbidden-box">
        <h2>403 — Accès refusé</h2>
        <p>
          Votre compte <b>{user.username}</b> ({user.roles.join(', ')}) n&apos;a pas le role requis :{' '}
          <b>{roles.join(' ou ')}</b>.
        </p>
        <span className="badge err">Protection RBAC Keycloak</span>
      </div>
    )
  }
  return children
}

function AuthBar({ user, onAuth }) {
  const [busy, setBusy] = useState(false)
  const quick = async (u, p) => {
    setBusy(true)
    try { onAuth(await loginKeycloakDirect(u, p)) } catch (e) { alert('Erreur Keycloak: ' + (e.response?.data?.error_description || e.message)) }
    setBusy(false)
  }
  return (
    <div className="row">
      {user ? (
        <>
          <span className="badge" style={{ background: 'rgba(6,182,212,0.25)', color: '#67E8F9' }}>
            {user.username} — {user.roles.join(', ')}
          </span>
          <button className="btn sm outline" onClick={() => logoutKeycloakRedirect()}>Déconnexion Keycloak</button>
        </>
      ) : (
        <>
          <button className="btn sm" disabled={busy} onClick={() => startKeycloakLogin()}>
            Connexion Keycloak
          </button>
          <button className="btn sm outline" disabled={busy} onClick={() => quick('client1', 'client123')}>Client</button>
          <button className="btn sm outline" disabled={busy} onClick={() => quick('artisan1', 'artisan123')}>Artisan</button>
          <button className="btn sm outline" disabled={busy} onClick={() => quick('admin1', 'admin123')}>Admin</button>
        </>
      )}
    </div>
  )
}

function ClientHome({ user }) {
  const [offers, setOffers] = useState([])
  const [categories, setCategories] = useState([])
  const [reviews, setReviews] = useState([])
  const [q, setQ] = useState('')
  const [city, setCity] = useState('')
  const [catId, setCatId] = useState('')
  const [bookingOffer, setBookingOffer] = useState(null)
  // Creneau de disponibilite choisi par le client (bloque a la creation, libere a l'annulation via RabbitMQ)
  const [freeSlots, setFreeSlots] = useState([])
  const [slotId, setSlotId] = useState('')
  const [address, setAddress] = useState('Tunis, Centre Ville')
  const [notes, setNotes] = useState('Intervention rapide souhaitée')
  const [msg, setMsg] = useState(null)
  const navigate = useNavigate()

  const load = async () => {
    const params = {}
    if (q) params.q = q
    if (city) params.city = city
    if (catId) params.categoryId = catId
    const [oRes, cRes, rRes] = await Promise.all([
      api.get('/api/offers', { params }),
      api.get('/api/categories'),
      api.get('/api/reviews')
    ])
    setOffers(oRes.data)
    setCategories(cRes.data)
    setReviews(rRes.data)
  }
  useEffect(() => { load() }, [])

  const openBooking = async (o) => {
    setBookingOffer(o)
    setSlotId('')
    try {
      const { data } = await api.get('/api/slots', { params: { professionalId: o.professionalId, availableOnly: true } })
      const list = [...data].sort((a, b) => (a.date + a.startTime).localeCompare(b.date + b.startTime))
      setFreeSlots(list)
      if (list.length) setSlotId(list[0].id)
    } catch (e) { setFreeSlots([]) }
  }

  const confirmBooking = async (e) => {
    e.preventDefault()
    if (!user) return setMsg({ err: true, text: 'Connectez-vous via Keycloak pour réserver.' })
    try {
      const slot = freeSlots.find((x) => x.id === slotId)
      const { data } = await api.post('/api/bookings', {
        clientId: user.username,
        offerId: bookingOffer.id,
        slotId: slotId || null,
        scheduledAt: slot ? slot.date + 'T' + slot.startTime : null,
        address,
        notes
      })
      setSlotId('')
      setMsg({ err: false, text: `Réservation créée (#${data.id.slice(0, 8)}) — ${bookingOffer.title} (${data.amount} DT)` })
      setBookingOffer(null)
    } catch (err) {
      setMsg({ err: true, text: err.response?.data?.message || err.message })
    }
  }

  return (
    <div>
      <div className="hero">
        <div>
          <h1>FixiGo — Vos artisans de confiance en Tunisie</h1>
          <p>Catalogue de services, réservations temps réel, paiements sécurisés, factures PDF, avis vérifiés et notifications RabbitMQ — propulsé par Spring Cloud &amp; Keycloak.</p>
        </div>
        <div className="row">
          <input placeholder="Rechercher un service..." value={q} onChange={(e) => setQ(e.target.value)} style={{ minWidth: 220 }} />
          <input placeholder="Ville (ex: Tunis, Ariana)" value={city} onChange={(e) => setCity(e.target.value)} />
          <select value={catId} onChange={(e) => setCatId(e.target.value)}>
            <option value="">Toutes catégories</option>
            {categories.map((c) => <option key={c.id} value={c.id}>{c.name}</option>)}
          </select>
          <button className="btn" onClick={load}>Filtrer</button>
          {user && hasRole(user, ['CLIENT', 'ADMIN']) && (
            <button className="btn outline" onClick={() => navigate('/client')}>Mes réservations</button>
          )}
        </div>
      </div>

      {msg && <div className={`alert ${msg.err ? 'err' : ''}`}>{msg.text}</div>}

      {bookingOffer && (
        <div className="card section-gap" style={{ border: '2px solid var(--turq)' }}>
          <h3>Confirmer la réservation : {bookingOffer.title} ({bookingOffer.price} DT)</h3>
          <form onSubmit={confirmBooking} className="form-grid">
            <input required placeholder="Adresse d'intervention" value={address} onChange={(e) => setAddress(e.target.value)} />
            <input placeholder="Notes pour l'artisan" value={notes} onChange={(e) => setNotes(e.target.value)} />
            <select value={slotId} onChange={(e) => setSlotId(e.target.value)} title="Créneau de disponibilité de l'artisan">
              <option value="">Sans créneau précis</option>
              {freeSlots.map((x) => <option key={x.id} value={x.id}>Créneau {x.date} de {String(x.startTime).slice(0, 5)} à {String(x.endTime).slice(0, 5)}</option>)}
            </select>
            <div className="row">
              <button className="btn" type="submit">Confirmer la réservation</button>
              <button className="btn outline" type="button" onClick={() => setBookingOffer(null)}>Annuler</button>
            </div>
          </form>
        </div>
      )}

      <div className="grid section-gap">
        {offers.map((o) => {
          const proReviews = reviews.filter((r) => r.professionalId === o.professionalId)
          const avg = proReviews.length ? (proReviews.reduce((s, r) => s + r.rating, 0) / proReviews.length).toFixed(1) : null
          return (
            <div className="card" key={o.id}>
              <div className="row between" style={{ marginBottom: 8 }}>
                <span className="badge">{o.categoryName}</span>
                <span className="badge navy">{o.city}</span>
              </div>
              <h3>{o.title}</h3>
              <p style={{ color: '#64748B', fontSize: '0.88rem', marginBottom: 10 }}>
                {o.description || 'Intervention professionnelle garantie'} — par <b>{o.professionalName}</b>
              </p>
              {avg && (
                <div style={{ fontSize: '0.82rem', marginBottom: 10 }}>
                  <span className="stars">{'★'.repeat(Math.round(Number(avg)))}</span> <b>{avg}/5</b> ({proReviews.length} avis)
                </div>
              )}
              <div className="row between">
                <span className="price">{o.price} DT</span>
                <button className="btn sm" onClick={() => user ? openBooking(o) : startKeycloakLogin()}>
                  Réserver
                </button>
              </div>
            </div>
          )
        })}
      </div>
    </div>
  )
}

// Notifications : messages lisibles (compatible avec les anciens messages stockes en JSON brut)
const NOTIF_LABELS = {
  BOOKING_CREATED: 'Réservation créée',
  BOOKING_ACCEPTED: 'Réservation acceptée',
  BOOKING_COMPLETED: 'Intervention terminée',
  BOOKING_CANCELLED: 'Réservation annulée',
  PAYMENT_COMPLETED: 'Paiement confirmé',
  PAYMENT_REFUNDED: 'Remboursement effectué'
}
const notifLabel = (type) => NOTIF_LABELS[type] || type
const notifText = (n, artisan = false) => {
  const raw = n.message || ''
  if (!raw.trim().startsWith('{')) return raw
  try {
    const p = JSON.parse(raw)
    const ev = p.event || ''
    const ref = p.bookingId ? 'réservation #' + String(p.bookingId).slice(0, 8) : 'réservation'
    const money = p.amount != null ? ' (' + p.amount + ' DT)' : ''
    const who = p.clientId ? ' du client ' + p.clientId : ''
    if (artisan) {
      return ({
        'booking.created': 'Nouvelle demande : ' + ref + who + money + '.',
        'booking.accepted': 'Intervention acceptée : ' + ref + who + '.',
        'booking.completed': 'Intervention terminée : ' + ref + who + money + '.',
        'booking.cancelled': 'Réservation annulée : ' + ref + who + '.',
        'payment.completed': 'Paiement reçu pour la ' + ref + money + '.',
        'payment.refunded': 'Remboursement' + money + ' pour la ' + ref + '.'
      })[ev] || ('Mise à jour de la ' + ref + '.')
    }
    return ({
      'booking.created': 'Votre ' + ref + ' a été enregistrée' + money + '.',
      'booking.accepted': 'Votre ' + ref + ' a été acceptée par l\'artisan.',
      'booking.completed': 'L\'intervention de votre ' + ref + ' est terminée. Vous pouvez la payer.',
      'booking.cancelled': 'Votre ' + ref + ' a été annulée.',
      'payment.completed': 'Votre paiement pour la ' + ref + money + ' a été confirmé.',
      'payment.refunded': 'Un remboursement' + money + ' a été effectué pour la ' + ref + '.'
    })[ev] || ('Mise à jour de votre ' + ref + '.')
  } catch { return raw }
}
const notifDate = (n) => n.createdAt ? new Date(n.createdAt).toLocaleString('fr-FR') : ''
function ClientSpace({ user }) {
  const [bookings, setBookings] = useState([])
  const [payments, setPayments] = useState([])
  const [reviews, setReviews] = useState([])
  const [reviewTarget, setReviewTarget] = useState(null)
  const [rating, setRating] = useState(5)
  const [comment, setComment] = useState('Excellent travail, ponctuel et professionnel !')
  const [complaintTarget, setComplaintTarget] = useState(null)
  const [subject, setSubject] = useState('')
  const [description, setDescription] = useState('')
  const [notifs, setNotifs] = useState([])
  const [msg, setMsg] = useState(null)

  const load = async () => {
    try {
      const [b, p, r, n] = await Promise.all([
        api.get('/api/bookings'),
        api.get('/api/payments'),
        api.get('/api/reviews'),
        api.get('/api/notifications')
      ])
      setBookings(b.data)
      setPayments(p.data)
      setReviews(r.data)
      setNotifs(n.data)
    } catch (e) {
      setMsg({ err: true, text: 'Erreur API : ' + (e.response?.status || e.message) })
    }
  }
  useEffect(() => { load() }, [user])

  const pay = async (b) => {
    try {
      const { data } = await api.post('/api/payments', {
        bookingId: b.id,
        paymentMethod: 'CARD_SIMULATED',
        amount: b.amount
      })
      setMsg({ err: false, text: `Paiement valide ! Facture ${data.invoiceNumber} générée.` })
      load()
    } catch (e) { setMsg({ err: true, text: e.response?.data?.message || e.message }) }
  }

  const downloadPdf = async (invoiceId) => {
    try {
      const res = await api.get(`/api/invoices/${invoiceId}/pdf`, { responseType: 'blob' })
      const url = URL.createObjectURL(new Blob([res.data], { type: 'application/pdf' }))
      window.open(url, '_blank')
    } catch (e) { setMsg({ err: true, text: 'Erreur téléchargement PDF: ' + e.message }) }
  }

  const cancelBooking = async (b) => {
    if (!window.confirm('Annuler la réservation « ' + b.offerTitle + ' » ?')) return
    try {
      const { data } = await api.patch('/api/bookings/' + b.id + '/cancel', { changedBy: user.username, reason: 'Annulation par le client' })
      setMsg({ err: false, text: 'Réservation « ' + b.offerTitle + ' » annulée (statut : ' + data.status + ').' })
      load()
    } catch (e) { setMsg({ err: true, text: e.response?.data?.message || e.message }) }
  }

  const markRead = async (id) => {
    try { await api.patch('/api/notifications/' + id + '/read'); load() } catch (e) { setMsg({ err: true, text: e.message }) }
  }

  const submitReview = async (e) => {
    e.preventDefault()
    try {
      await api.post('/api/reviews', {
        bookingId: reviewTarget.id,
        clientId: user.username,
        rating: Number(rating),
        comment
      })
      setMsg({ err: false, text: 'Avis publié avec succès !' })
      setReviewTarget(null)
      load()
    } catch (err) { setMsg({ err: true, text: err.response?.data?.message || err.message }) }
  }

  const submitComplaint = async (e) => {
    e.preventDefault()
    try {
      await api.post('/api/complaints', {
        bookingId: complaintTarget.id,
        clientId: user.username,
        subject,
        description
      })
      setMsg({ err: false, text: 'Réclamation envoyée à l\'administration.' })
      setComplaintTarget(null); setSubject(''); setDescription('')
    } catch (err) { setMsg({ err: true, text: err.response?.data?.message || err.message }) }
  }

  return (
    <div>
      {msg && <div className={`alert ${msg.err ? 'err' : ''}`}>{msg.text}</div>}

      <div className="stat-grid">
        <div className="stat-card"><div className="label">Réservations</div><div className="val">{bookings.length}</div></div>
        <div className="stat-card"><div className="label">Paiements</div><div className="val">{payments.length}</div></div>
        <div className="stat-card"><div className="label">Avis publiés</div><div className="val">{reviews.length}</div></div>
      </div>

      {reviewTarget && (
        <div className="card section-gap" style={{ border: '2px solid var(--turq)' }}>
          <h3>Laisser un avis pour : {reviewTarget.offerTitle}</h3>
          <form onSubmit={submitReview} className="form-grid">
            <select value={rating} onChange={(e) => setRating(e.target.value)}>
              {[5, 4, 3, 2, 1].map((n) => <option key={n} value={n}>{n} / 5 étoiles</option>)}
            </select>
            <input required placeholder="Votre commentaire" value={comment} onChange={(e) => setComment(e.target.value)} />
            <div className="row">
              <button className="btn" type="submit">Publier l&apos;avis</button>
              <button className="btn outline" type="button" onClick={() => setReviewTarget(null)}>Annuler</button>
            </div>
          </form>
        </div>
      )}

      {complaintTarget && (
        <div className="card section-gap" style={{ border: '2px solid var(--warn)' }}>
          <h3>Déposer une réclamation : {complaintTarget.offerTitle}</h3>
          <form onSubmit={submitComplaint} className="form-grid">
            <input required placeholder="Sujet" value={subject} onChange={(e) => setSubject(e.target.value)} />
            <input required placeholder="Description détaillée" value={description} onChange={(e) => setDescription(e.target.value)} />
            <div className="row">
              <button className="btn" type="submit">Envoyer</button>
              <button className="btn outline" type="button" onClick={() => setComplaintTarget(null)}>Annuler</button>
            </div>
          </form>
        </div>
      )}

      <div className="card section-gap">
        <h3>Mes Réservations ({bookings.length})</h3>
        <table>
          <thead><tr><th>Service</th><th>Adresse</th><th>Montant</th><th>Statut</th><th>Payé</th><th>Actions</th></tr></thead>
          <tbody>
            {bookings.slice(0, 15).map((b) => (
              <tr key={b.id}>
                <td><b>{b.offerTitle || b.offerId.slice(0, 8)}</b></td>
                <td>{b.address}</td>
                <td><b>{b.amount} DT</b></td>
                <td><span className={`badge ${b.status === 'COMPLETED' ? 'ok' : 'navy'}`}>{b.status}</span></td>
                <td>{b.paid ? <span className="badge ok">Oui</span> : <span className="badge warn">Non</span>}</td>
                <td className="row">
                  {b.status === 'COMPLETED' && !b.paid && (
                    <button className="btn sm" onClick={() => pay(b)}>Payer</button>
                  )}
                  {b.status === 'COMPLETED' && (
                    <button className="btn sm navy" onClick={() => setReviewTarget(b)}>Avis ★</button>
                  )}
                  {(b.status === 'PENDING' || b.status === 'ACCEPTED') && (
                    <button className="btn sm danger" onClick={() => cancelBooking(b)}>Annuler la réservation</button>
                  )}
                  <button className="btn sm outline" onClick={() => setComplaintTarget(b)}>Réclamer</button>
                </td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>

      <div className="card section-gap">
        <h3>Mes Notifications ({notifs.length}) — {notifs.filter((n) => !n.read).length} non lue(s)</h3>
        {notifs.length === 0 ? <p style={{ color: '#64748B' }}>Aucune notification pour le moment.</p> : notifs.slice(0, 10).map((n) => (
          <div key={n.id} className="row between" style={{ padding: '8px 0', borderBottom: '1px solid #E2E8F0' }}>
            <div>
              <span className={'badge ' + (n.read ? '' : 'navy')}>{notifLabel(n.type)}</span>{' '}
              <span style={{ fontSize: '0.86rem', color: '#475569' }}>{notifText(n)}</span>
              {n.createdAt && <span style={{ fontSize: '0.78rem', color: '#94A3B8', marginLeft: 8 }}>{new Date(n.createdAt).toLocaleString('fr-FR')}</span>}
            </div>
            {!n.read && <button className="btn sm outline" onClick={() => markRead(n.id)}>Marquer comme lue</button>}
          </div>
        ))}
      </div>

      <div className="grid-2">
        <div className="card">
          <h3>Mes Paiements &amp; Factures PDF ({payments.length})</h3>
          <table>
            <thead><tr><th>Facture</th><th>Réservation</th><th>Montant</th><th>Statut</th><th>PDF</th></tr></thead>
            <tbody>
              {payments.slice(0, 12).map((p) => (
                <tr key={p.id}>
                  <td><b>{p.invoiceNumber}</b></td>
                  <td title={p.bookingId}>#{String(p.bookingId || '').slice(0, 8)}{bookings.some((b) => b.id === p.bookingId) ? '' : ''}</td>
                  <td>{p.amount} DT</td>
                  <td><span className="badge ok">{p.status}</span></td>
                  <td>{p.invoiceId && <button className="btn sm navy" onClick={() => downloadPdf(p.invoiceId)}>Facture PDF</button>}</td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>

        <div className="card">
          <h3>Avis Clients ({reviews.length})</h3>
          {reviews.length === 0 ? <p style={{ color: '#64748B' }}>Aucun avis pour le moment.</p> : reviews.slice(0, 8).map((r) => (
            <div key={r.id} style={{ padding: '10px 0', borderBottom: '1px solid #E2E8F0' }}>
              <div className="row between">
                <b>{r.clientId}</b>
                <span className="stars">{'★'.repeat(r.rating)}{'☆'.repeat(5 - r.rating)}</span>
              </div>
              <p style={{ fontSize: '0.86rem', color: '#475569' }}>{r.comment}</p>
            </div>
          ))}
        </div>
      </div>
    </div>
  )
}

function ArtisanSpace({ user }) {
  const [bookings, setBookings] = useState([])
  const [offers, setOffers] = useState([])
  const [professionals, setProfessionals] = useState([])
  const [categories, setCategories] = useState([])
  const [slots, setSlots] = useState([])
  const [notifs, setNotifs] = useState([])
  const [me, setMe] = useState(null)
  const [msg, setMsg] = useState(null)
  const isAdmin = hasRole(user, ['ADMIN'])

  // New offer form
  const [title, setTitle] = useState('')
  const [price, setPrice] = useState('95')
  const [duration, setDuration] = useState('60')
  // Edition d'une offre (bouton Modifier)
  const [editing, setEditing] = useState(null)
  const [editForm, setEditForm] = useState({ title: '', description: '', price: '', durationMinutes: '', categoryId: '' })
  const [proId, setProId] = useState('')
  const [catId, setCatId] = useState('')

  // New slot form
  const [slotDate, setSlotDate] = useState('2026-12-28')
  const [slotStart, setSlotStart] = useState('09:00')
  const [slotEnd, setSlotEnd] = useState('11:00')

  const load = async () => {
    try {
      // /api/offers/mine : le backend filtre par l'artisan identifié dans le JWT (ADMIN : toutes les offres)
      const [b, o, pr, ca, s, n] = await Promise.all([
        api.get('/api/bookings'),
        api.get('/api/offers/mine'),
        api.get('/api/professionals'),
        api.get('/api/categories'),
        api.get('/api/slots'),
        api.get('/api/notifications')
      ])
      setBookings(b.data); setOffers(o.data); setProfessionals(pr.data); setCategories(ca.data)
      setSlots(s.data); setNotifs(n.data)
      if (!isAdmin) {
        try {
          const mine = await api.get('/api/professionals/me')
          setMe(mine.data)
          setProId(mine.data.id)
        } catch (e) { setMe(null); setMsg({ err: true, text: e.response?.data?.message || 'Profil artisan introuvable pour ce compte.' }) }
      } else if (!proId && pr.data.length) setProId(pr.data[0].id)
      if (!catId && ca.data.length) setCatId(ca.data[0].id)
    } catch (e) { setMsg({ err: true, text: e.response?.status === 403 ? 'Accès 403 réservé aux artisans/admins.' : e.message }) }
  }
  useEffect(() => { load() }, [user])

  const transition = async (id, action) => {
    try {
      await api.patch(`/api/bookings/${id}/${action}`, { changedBy: user.username })
      setMsg({ err: false, text: `Intervention ${action === 'accept' ? 'acceptée' : 'terminée'} !` })
      load()
    } catch (e) { setMsg({ err: true, text: e.response?.data?.message || `Erreur ${e.response?.status}` }) }
  }

  const createOffer = async (e) => {
    e.preventDefault()
    try {
      await api.post('/api/offers', {
        title,
        price: Number(price),
        durationMinutes: Number(duration),
        description: 'Prestation ajoutée par ' + user.username,
        professionalId: proId,
        categoryId: catId,
        active: true
      })
      setMsg({ err: false, text: `Offre "${title}" créée !` })
      setTitle('')
      load()
    } catch (err) { setMsg({ err: true, text: err.response?.data?.message || err.message }) }
  }

  const deleteOffer = async (o) => {
    if (!window.confirm('Supprimer l\'offre « ' + o.title + ' » ?')) return
    try {
      await api.delete('/api/offers/' + o.id)
      setMsg({ err: false, text: 'Offre « ' + o.title + ' » supprimée.' })
      load()
    } catch (err) { setMsg({ err: true, text: err.response?.status === 403 ? 'Accès refusé (403) : cette offre appartient à un autre artisan.' : (err.response?.data?.message || err.message) }) }
  }

  const startEdit = (o) => {
    setEditing(o)
    setEditForm({ title: o.title || '', description: o.description || '', price: String(o.price ?? ''), durationMinutes: String(o.durationMinutes ?? ''), categoryId: o.categoryId || '' })
  }

  const saveEdit = async (e) => {
    e.preventDefault()
    try {
      // PUT /api/offers/{id} via le Gateway 9090 ; le backend renvoie 403 si l'offre appartient a un autre artisan
      await api.put('/api/offers/' + editing.id, {
        title: editForm.title,
        price: Number(editForm.price),
        durationMinutes: editForm.durationMinutes ? Number(editForm.durationMinutes) : null,
        description: editForm.description,
        professionalId: editing.professionalId,
        categoryId: editForm.categoryId,
        active: editing.active !== false
      })
      setMsg({ err: false, text: 'Offre « ' + editForm.title + ' » modifiée.' })
      setEditing(null)
      load()
    } catch (err) { setMsg({ err: true, text: err.response?.status === 403 ? 'Accès refusé (403) : cette offre appartient à un autre artisan.' : (err.response?.data?.message || err.message) }) }
  }

  const createSlot = async (e) => {
    e.preventDefault()
    try {
      await api.post('/api/slots', {
        professionalId: proId || 'artisan1',
        date: slotDate,
        startTime: slotStart,
        endTime: slotEnd
      })
      setMsg({ err: false, text: `Créneau ${slotDate} (${slotStart}-${slotEnd}) ajouté !` })
      load()
    } catch (err) { setMsg({ err: true, text: err.response?.data?.message || err.message }) }
  }

  const deleteSlot = async (id) => {
    try { await api.delete(`/api/slots/${id}`); load() } catch (e) { setMsg({ err: true, text: e.message }) }
  }

  const markRead = async (id) => {
    try { await api.patch(`/api/notifications/${id}/read`); load() } catch (e) { setMsg({ err: true, text: e.message }) }
  }

  const completed = bookings.filter((b) => b.status === 'COMPLETED')
  const paidBookings = bookings.filter((b) => b.paid)
  const revenue = paidBookings.reduce((s, b) => s + Number(b.amount || 0), 0)

  return (
    <div>
      {msg && <div className={`alert ${msg.err ? 'err' : ''}`}>{msg.text}</div>}

      <div className="stat-grid">
        <div className="stat-card"><div className="label">Interventions</div><div className="val">{bookings.length}</div></div>
        <div className="stat-card"><div className="label">Terminées</div><div className="val">{completed.length}</div></div>
        <div className="stat-card"><div className="label">Revenus encaissés</div><div className="val">{revenue.toFixed(2)} DT</div></div>
        <div className="stat-card"><div className="label">Notifications</div><div className="val">{notifs.filter((n) => !n.read).length}</div></div>
      </div>

      <div className="card section-gap">
        <h3>Interventions Artisan ({bookings.length}){me && !isAdmin ? ' — ' + me.name : ''}{isAdmin ? ' — vue administrateur (tous les artisans)' : ''}</h3>
        <table>
          <thead><tr><th>Service</th><th>Client</th><th>Adresse</th><th>Montant</th><th>Statut</th><th>Actions</th></tr></thead>
          <tbody>
            {bookings.slice(0, 12).map((b) => (
              <tr key={b.id}>
                <td><b>{b.offerTitle}</b></td>
                <td>{b.clientId}</td>
                <td>{b.address}</td>
                <td>{b.amount} DT</td>
                <td><span className={`badge ${b.status === 'COMPLETED' ? 'ok' : 'navy'}`}>{b.status}</span></td>
                <td className="row">
                  {b.status === 'PENDING' && <button className="btn sm" onClick={() => transition(b.id, 'accept')}>Accepter</button>}
                  {b.status === 'ACCEPTED' && <button className="btn sm navy" onClick={() => transition(b.id, 'complete')}>Terminer</button>}
                </td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>

      <div className="card section-gap">
        <h3>Mes Offres de Services ({offers.length}){me && !isAdmin ? ' — ' + me.name : ''}{isAdmin ? ' — vue administrateur (tous les artisans)' : ''}</h3>
        <form onSubmit={createOffer} className="form-grid">
          <input required placeholder="Titre de la prestation" value={title} onChange={(e) => setTitle(e.target.value)} />
          <input required type="number" placeholder="Prix (DT)" value={price} onChange={(e) => setPrice(e.target.value)} />
          {isAdmin ? (
            <select value={proId} onChange={(e) => setProId(e.target.value)}>
              {professionals.map((p) => <option key={p.id} value={p.id}>{p.name} ({p.city})</option>)}
            </select>
          ) : (
            <input readOnly value={me ? me.name + ' (' + me.city + ')' : 'Profil artisan…'} title="Vos offres sont rattachées à votre profil artisan" />
          )}
          <select value={catId} onChange={(e) => setCatId(e.target.value)}>
            {categories.map((c) => <option key={c.id} value={c.id}>{c.name}</option>)}
          </select>
          <button className="btn" type="submit">+ Ajouter une offre</button>
        </form>
        <table>
          <thead><tr><th>Titre</th><th>Artisan</th><th>Catégorie</th><th>Ville</th><th>Prix</th><th>Actions</th></tr></thead>
          <tbody>
            {offers.map((o) => (
              <tr key={o.id}><td><b>{o.title}</b></td><td>{o.professionalName}</td><td>{o.categoryName}</td><td>{o.city}</td><td><b>{o.price} DT</b></td>
                <td className="row"><button className="btn sm navy" onClick={() => startEdit(o)}>Modifier</button><button className="btn sm danger" onClick={() => deleteOffer(o)}>Supprimer</button></td></tr>
            ))}
          </tbody>
        </table>
        {editing && (
          <form onSubmit={saveEdit} className="form-grid section-gap" style={{ marginTop: '1rem', border: '1px solid #cbd5e1', borderRadius: 8, padding: '0.8rem' }}>
            <h4 style={{ gridColumn: '1 / -1', margin: 0 }}>Modifier l'offre « {editing.title} »</h4>
            <input required placeholder="Titre" value={editForm.title} onChange={(e) => setEditForm({ ...editForm, title: e.target.value })} />
            <input required type="number" step="0.01" min="0.01" placeholder="Prix (DT)" value={editForm.price} onChange={(e) => setEditForm({ ...editForm, price: e.target.value })} />
            <input type="number" min="1" placeholder="Durée (min)" value={editForm.durationMinutes} onChange={(e) => setEditForm({ ...editForm, durationMinutes: e.target.value })} />
            <select value={editForm.categoryId} onChange={(e) => setEditForm({ ...editForm, categoryId: e.target.value })}>
              {categories.map((c) => <option key={c.id} value={c.id}>{c.name}</option>)}
            </select>
            <input placeholder="Description" value={editForm.description} onChange={(e) => setEditForm({ ...editForm, description: e.target.value })} />
            <div className="row">
              <button className="btn" type="submit">Enregistrer les modifications</button>
              <button className="btn sm" type="button" onClick={() => setEditing(null)}>Annuler</button>
            </div>
          </form>
        )}
      </div>

      <div className="grid-2">
        <div className="card">
          <h3>Agenda &amp; Créneaux MongoDB ({slots.length})</h3>
          <form onSubmit={createSlot} className="form-grid">
            <input type="date" value={slotDate} onChange={(e) => setSlotDate(e.target.value)} />
            <input type="time" value={slotStart} onChange={(e) => setSlotStart(e.target.value)} />
            <input type="time" value={slotEnd} onChange={(e) => setSlotEnd(e.target.value)} />
            <button className="btn sm" type="submit">+ Créneau</button>
          </form>
          {slots.slice(0, 8).map((s) => (
            <div key={s.id} className="row between" style={{ padding: '8px 0', borderBottom: '1px solid #E2E8F0' }}>
              <div><b>{s.date}</b> ({s.startTime} - {s.endTime}) — <span className={`badge ${s.available ? 'ok' : 'warn'}`}>{s.available ? 'Disponible' : 'Bloqué'}</span></div>
              {s.available && <button className="btn sm outline" onClick={() => deleteSlot(s.id)}>Suppr.</button>}
            </div>
          ))}
        </div>

        <div className="card">
          <h3>Mes Notifications ({notifs.length}) — {notifs.filter((n) => !n.read).length} non lue(s)</h3>
          {notifs.slice(0, 8).map((n) => (
            <div key={n.id} className="row between" style={{ padding: '8px 0', borderBottom: '1px solid #E2E8F0' }}>
              <div>
                <span className={'badge ' + (n.read ? '' : 'navy')}>{notifLabel(n.type)}</span>{' '}
                <span style={{ fontSize: '0.86rem', color: '#475569' }}>{notifText(n, true)}</span>
                {n.createdAt && <span style={{ fontSize: '0.78rem', color: '#94A3B8', marginLeft: 8 }}>{notifDate(n)}</span>}
              </div>
              {!n.read && <button className="btn sm outline" onClick={() => markRead(n.id)}>Marquer comme lue</button>}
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
  const [professionals, setProfessionals] = useState([])
  const [refundAmount, setRefundAmount] = useState('10')
  const [msg, setMsg] = useState(null)

  const load = async () => {
    try {
      const [st, p, c, pr] = await Promise.all([
        api.get('/api/payments/stats'),
        api.get('/api/payments'),
        api.get('/api/complaints'),
        api.get('/api/professionals')
      ])
      setStats(st.data); setPayments(p.data); setComplaints(c.data); setProfessionals(pr.data)
    } catch (e) { setMsg({ err: true, text: e.response?.status === 403 ? 'Accès 403 Forbidden : connectez-vous en ADMIN (admin1) !' : e.message }) }
  }
  useEffect(() => { load() }, [user])

  const refund = async (id) => {
    try {
      await api.post(`/api/payments/${id}/refunds`, { amount: Number(refundAmount) || 10, reason: 'Remboursement Admin FixiGo' })
      setMsg({ err: false, text: `Remboursement de ${refundAmount} DT effectué !` })
      load()
    } catch (e) { setMsg({ err: true, text: e.response?.data?.message || e.message }) }
  }

  const approvePro = async (id) => {
    try {
      await api.patch(`/api/professionals/${id}/approve`)
      setMsg({ err: false, text: 'Artisan approuvé avec succès !' })
      load()
    } catch (e) { setMsg({ err: true, text: e.response?.data?.message || e.message }) }
  }

  const updateComplaint = async (id, status) => {
    try {
      await api.patch(`/api/complaints/${id}/status`, { status, resolutionNote: 'Traité par ' + user.username })
      setMsg({ err: false, text: `Réclamation mise à jour -> ${status}` })
      load()
    } catch (e) { setMsg({ err: true, text: e.response?.data?.message || e.message }) }
  }

  return (
    <div>
      {msg && <div className={`alert ${msg.err ? 'err' : ''}`}>{msg.text}</div>}

      {stats && (
        <div className="stat-grid">
          <div className="stat-card"><div className="label">Transactions</div><div className="val">{stats.totalPayments}</div></div>
          <div className="stat-card"><div className="label">Revenu Brut</div><div className="val">{stats.grossRevenue} DT</div></div>
          <div className="stat-card"><div className="label">Remboursements</div><div className="val">{stats.totalRefunded} DT</div></div>
          <div className="stat-card"><div className="label">Revenu Net</div><div className="val">{stats.netRevenue} DT</div></div>
        </div>
      )}

      <div className="card section-gap">
        <h3>Artisans &amp; Utilisateurs ({professionals.length} artisans)</h3>
        <table>
          <thead><tr><th>Nom</th><th>Ville</th><th>Email</th><th>Statut</th><th>Action</th></tr></thead>
          <tbody>
            {professionals.map((p) => (
              <tr key={p.id}>
                <td><b>{p.name}</b></td>
                <td>{p.city}</td>
                <td>{p.email || '-'}</td>
                <td><span className={`badge ${p.status === 'APPROVED' ? 'ok' : 'warn'}`}>{p.status}</span></td>
                <td>{p.status !== 'APPROVED' && <button className="btn sm" onClick={() => approvePro(p.id)}>Approuver</button>}</td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>

      <div className="card section-gap">
        <div className="row between" style={{ marginBottom: 10 }}>
          <h3 style={{ margin: 0 }}>Transactions &amp; Remboursements ({payments.length})</h3>
          <div className="row">
            <span style={{ fontSize: '0.84rem', color: '#64748B' }}>Montant remb. (DT) :</span>
            <input type="number" value={refundAmount} onChange={(e) => setRefundAmount(e.target.value)} style={{ width: 90 }} />
          </div>
        </div>
        <table>
          <thead><tr><th>Facture</th><th>Client</th><th>Montant</th><th>Statut</th><th>Action</th></tr></thead>
          <tbody>
            {payments.slice(0, 12).map((p) => (
              <tr key={p.id}>
                <td><b>{p.invoiceNumber}</b></td>
                <td>{p.clientId}</td>
                <td>{p.amount} DT</td>
                <td><span className="badge">{p.status}</span></td>
                <td>{p.status !== 'REFUNDED' && <button className="btn sm outline" onClick={() => refund(p.id)}>Rembourser {refundAmount} DT</button>}</td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>

      <div className="card">
        <h3>Réclamations Clients ({complaints.length})</h3>
        <table>
          <thead><tr><th>Sujet</th><th>Client</th><th>Statut</th><th>Resolution</th><th>Actions</th></tr></thead>
          <tbody>
            {complaints.length === 0 ? (
              <tr><td colSpan={5} style={{ color: '#64748B' }}>Aucune réclamation enregistrée.</td></tr>
            ) : complaints.map((c) => (
              <tr key={c.id}>
                <td><b>{c.subject}</b></td>
                <td>{c.clientId}</td>
                <td><span className={`badge ${c.status === 'RESOLVED' ? 'ok' : 'warn'}`}>{c.status}</span></td>
                <td>{c.resolutionNote || '-'}</td>
                <td className="row">
                  {c.status !== 'RESOLVED' && (
                    <button className="btn sm" onClick={() => updateComplaint(c.id, 'RESOLVED')}>Resoudre</button>
                  )}
                </td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>
    </div>
  )
}

export default function App() {
  const [user, setUser] = useState(getSavedUser())
  const [authMsg, setAuthMsg] = useState(null)

  useEffect(() => {
    handleKeycloakCallback()
      .then((u) => {
        if (u) {
          setUser(u)
          setAuthMsg(`Connecté via Keycloak OIDC (PKCE) : ${u.username} (${u.roles.join(', ')})`)
        }
      })
      .catch((e) => setAuthMsg('Erreur callback Keycloak : ' + e.message))
  }, [])

  const isClient = hasRole(user, ['CLIENT', 'ADMIN'])
  const isArtisan = hasRole(user, ['ARTISAN', 'ADMIN'])
  const isAdmin = hasRole(user, ['ADMIN'])

  return (
    <>
      <nav className="navbar">
        <div className="brand"><span className="brand-dot" />Fixi<span>Go</span></div>
        <div className="nav-links">
          <NavLink to="/" end>Catalogue</NavLink>
          {(!user || isClient) && <NavLink to="/client">Espace Client</NavLink>}
          {(!user || isArtisan) && <NavLink to="/artisan">Espace Artisan</NavLink>}
          {(!user || isAdmin) && <NavLink to="/admin">Administration</NavLink>}
          <a href={`${GATEWAY_URL}/swagger-ui/index.html`} target="_blank" rel="noreferrer">Swagger</a>
        </div>
        <AuthBar user={user} onAuth={(u) => { if (!u) logoutLocal(); setUser(u) }} />
      </nav>
      <div className="container">
        {authMsg && <div className="alert">{authMsg}</div>}
        <Routes>
          <Route path="/" element={<ClientHome user={user} />} />
          <Route path="/client" element={<RequireRole user={user} roles={['CLIENT', 'ADMIN']}><ClientSpace user={user} /></RequireRole>} />
          <Route path="/artisan" element={<RequireRole user={user} roles={['ARTISAN', 'ADMIN']}><ArtisanSpace user={user} /></RequireRole>} />
          <Route path="/admin" element={<RequireRole user={user} roles={['ADMIN']}><AdminSpace user={user} /></RequireRole>} />
        </Routes>
      </div>
    </>
  )
}
