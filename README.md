# FixiGo — Plateforme Microservices de Services à Domicile

**Étudiant :** Bahri Mohamed — **Classe :** 4SSA14 (ESPRIT)  
**Module :** Architecture Web Distribuée (Spring Boot 4.0.11 / Spring Cloud 2025.1.6)

---

## 1. Architecture Globale

```
                        ┌────────────────────────────────────┐
                        │   Frontend React + Vite (:5173)    │
                        │   (Bleu Nuit & Turquoise — RBAC)   │
                        └─────────────────┬──────────────────┘
                                          │ HTTP + Bearer JWT
                                          ▼
┌─────────────────────┐      ┌──────────────────────────┐      ┌───────────────────────┐
│  Keycloak (:8180)   │◄────►│   API Gateway (:9000)    │◄────►│ Eureka Server (:8761) │
│   Realm: FixiGo     │ JWKS │  lb:// + OAuth2 JWT +    │      │   Service Discovery   │
└─────────────────────┘      │   Swagger Unifié         │      └───────────────────────┘
                             └────────────┬─────────────┘
        ┌──────────────────┬──────────────┼──────────────┬──────────────────┐
        ▼                  ▼              ▼              ▼                  ▼
┌───────────────┐  ┌───────────────┐ ┌──────────┐ ┌──────────────┐ ┌───────────────────┐
│   Catalogue   │  │    Booking    │ │  Review  │ │   Payment    │ │   Availability    │
│    (:8086)    │◄─┤    (:8087)    │◄┤ (:8088)  │ │   (:8094)    │ │     (:8089)       │
│      H2       │  │      H2       │ │    H2    │ │ MySQL (3306) │ │  MongoDB (27017)  │
└───────────────┘  └───────┬───────┘ └────▲─────┘ └──────┬───────┘ └─────────▲─────────┘
                           │              │              │                   │
                           └──────────────┴──────────────┴───────────────────┘
                                  RabbitMQ (:5672 / :15672)
                                  Exchange: fixigo.events
```

---

## 2. Services & Ports

| Service | Base de données | Port Local | Port Docker Compose | URL Swagger / UI |
|---|---|---:|---:|---|
| **eureka-server** | — | `8761` | `8762` | http://localhost:8761 |
| **api-gateway** | — | `9000` | `9090` | http://localhost:9000/swagger-ui.html |
| **catalogue-service** | H2 (`catalogue_db`) | `8086` | `8186` | http://localhost:8086/swagger-ui.html |
| **booking-service** | H2 (`booking_db`) | `8087` | `8187` | http://localhost:8087/swagger-ui.html |
| **review-service** | H2 (`review_db`) | `8088` | `8188` | http://localhost:8088/swagger-ui.html |
| **availability-service** | MongoDB (`fixigo_availability`) | `8089` | `8189` | http://localhost:8089/swagger-ui.html |
| **payment-service** | MySQL (`payment_db`) | `8094` | `8194` | http://localhost:8094/swagger-ui.html |
| **Frontend (React/Vite)** | — | `5173` | `5174` | http://localhost:5173 |
| **Keycloak (Realm FixiGo)** | H2 (dev) | `8180` | `8181` | http://localhost:8180 |
| **RabbitMQ Management** | — | `5672` / `15672` | `5673` / `15673` | http://localhost:15672 |
| **MongoDB** | — | `27017` | `27018` | — |
| **MySQL** | XAMPP / Docker | `3306` | `3308` | — |

---

## 3. Communication Inter-Services

### OpenFeign (Synchrone via Eureka)
- `booking-service` → `catalogue-service` : `GET /api/offers/{id}` (vérifie l'offre, le prix et l'artisan)
- `booking-service` → `availability-service` : `POST /api/slots/{id}/block` et `/release` (bloque/libère le créneau, 409 si déjà réservé)
- `payment-service` (profil `real`) → `booking-service` : `GET /api/bookings/{id}` (vérifie que l'intervention est `COMPLETED` et le montant exact)
- `review-service` → `booking-service` : `GET /api/bookings/{id}` (autorise un avis uniquement si `COMPLETED`)

### RabbitMQ (Asynchrone — Exchange `fixigo.events`)
| Événement (Routing Key) | Producer | Consumer(s) |
|---|---|---|
| `booking.created` | `booking-service` | `availability-service` (crée une Notification MongoDB) |
| `booking.accepted` | `booking-service` | `availability-service` (Notification MongoDB) |
| `booking.completed` | `booking-service` | `review-service` + `availability-service` |
| `payment.completed` | `payment-service` | `booking-service` (passe `paid=true`) + `availability-service` |
| `payment.refunded` | `payment-service` | `availability-service` (Notification MongoDB) |

---

## 4. Sécurité Keycloak (Realm `FixiGo`, Client `fixigo-frontend`)

| Utilisateur (démo) | Mot de passe (démo) | Rôle | Accès principaux |
|---|---|---|---|
| `client1` | `client123` | `CLIENT` | Catalogue, réserver, payer, factures PDF, avis, réclamations |
| `artisan1` | `artisan123` | `ARTISAN` | Gérer offres, agenda créneaux, accepter/terminer interventions |
| `admin1` | `admin123` | `ADMIN` | Stats revenus (`/api/payments/stats`), remboursements, approbation artisans, résolution réclamations |

- Sans token sur `/api/payments` → **401 Unauthorized**
- Token `CLIENT` sur `/api/payments` → **200 OK**
- Token `CLIENT` sur `/api/payments/stats` → **403 Forbidden**
- Token `ADMIN` sur `/api/payments/stats` → **200 OK**

---

## 5. Lancement du Projet

### Mode Développement Local
1. Démarrer MySQL (`payment_db`), MongoDB (`27017`), RabbitMQ (`5672/15672`), Keycloak (`8180`).
2. Compiler et lancer dans l'ordre : `eureka-server` → `catalogue-service`, `booking-service`, `review-service`, `availability-service`, `payment-service --spring.profiles.active=real` → `api-gateway`.
3. Lancer le Frontend :
   ```bash
   cd Frontend
   npm install
   npm run dev
   ```

### Mode Docker Compose (12 conteneurs)
```bash
docker compose config
docker compose up -d --build
```

---

## 6. Tests & Collection Postman

Importer **`FixiGo_Complete.postman_collection.json`** à la racine du projet :
1. Exécuter **Keycloak → Login (client1 / artisan1 / admin1)** (enregistre automatiquement `{{token}}`).
2. Tester tous les microservices via l'API Gateway (`http://localhost:9000`).
