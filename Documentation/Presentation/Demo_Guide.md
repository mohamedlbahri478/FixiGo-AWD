# Guide de Soutenance & Démonstration — FixiGo (AWD)

**Étudiant** : Bahri Mohamed — **Classe** : 4SSA14 — **École** : ESPRIT  
**Repository GitHub** : https://github.com/mohamedlbahri478/FixiGo-AWD

---

## 1. Démarrage complet en une commande (Docker Compose — 12 services)

```bash
docker compose up -d --build
docker compose ps
```

| Service | Container | Port hôte | Rôle |
|---|---|---|---|
| MySQL 8 | `fixigo-compose-mysql` | `3308` | Base `payment_db` (MS4) |
| MongoDB 7 | `fixigo-compose-mongo` | `27018` | Base `fixigo_availability` (MS5) |
| RabbitMQ 3 | `fixigo-compose-rabbitmq` | `5673` / `15673` | Messaging asynchrone (`fixigo.events`) |
| Keycloak 26 | `fixigo-compose-keycloak` | `8181` | IAM / OIDC PKCE (Realm `FixiGo`) |
| Eureka Server | `fixigo-compose-eureka` | `8762` | Service Discovery |
| Catalogue (MS1) | `fixigo-compose-catalogue` | `8186` | Offres, catégories, artisans (H2) |
| Booking (MS2) | `fixigo-compose-booking` | `8187` | Réservations & historique (H2) |
| Review (MS3) | `fixigo-compose-review` | `8188` | Avis & réclamations (H2) |
| Availability (MS5) | `fixigo-compose-availability` | `8189` | Créneaux & notifications (MongoDB) |
| Payment (MS4) | `fixigo-compose-payment` | `8194` | Paiements, factures PDF, remboursements (MySQL) |
| API Gateway | `fixigo-compose-gateway` | `9090` | Routage `lb://`, JWT RBAC, Swagger unifié |
| Frontend React | `fixigo-compose-frontend` | `5174` | Interface Client / Artisan / Admin |

---

## 2. Comptes de démonstration Keycloak (Realm `FixiGo`)

| Rôle | Utilisateur | Mot de passe | Accès |
|---|---|---|---|
| **CLIENT** | `client1` | `client123` | Catalogue, Espace Client (réserver, payer, facture PDF, avis, réclamation) |
| **ARTISAN** | `artisan1` | `artisan123` | Catalogue, Espace Artisan (offres, créneaux, accepter/terminer, notifications, revenus) |
| **ADMIN** | `admin1` | `admin123` | Tous les espaces + Administration (stats financières, approbation artisans, remboursements, réclamations) |

---

## 3. Scénario de démonstration live (5 minutes)

1. **Eureka & Santé** : ouvrir `http://localhost:8762` -> montrer les 6 services Spring `UP`.
2. **Swagger unifié** : ouvrir `http://localhost:9090/swagger-ui/index.html` -> basculer entre les 5 microservices.
3. **Authentification OIDC PKCE (Client)** : ouvrir `http://localhost:5174` -> cliquer **Connexion Keycloak** -> se connecter avec `client1` -> montrer le menu adapté au rôle CLIENT -> tester `/admin` -> **403 Accès refusé**.
4. **Parcours métier complet** :
   - **Client** : réserver une prestation depuis le Catalogue.
   - **Artisan** (`artisan1`) : accepter puis terminer l'intervention, montrer les créneaux MongoDB et les notifications RabbitMQ (`http://localhost:15673`).
   - **Client** (`client1`) : payer l'intervention terminée (vérification OpenFeign vers Booking), télécharger la **Facture PDF**, publier un **Avis 5★**.
   - **Admin** (`admin1`) : consulter les statistiques financières, approuver un artisan `PENDING`, résoudre une réclamation, effectuer un remboursement.
