# Forma — Thoughtful things for everyday living

A considered home-and-lifestyle storefront built with **Angular** and **Spring Boot**. Forma pairs a calm, editorial shopping experience with a typed API, persistent product catalogue, and testable checkout integrations.

> **Design direction:** warm neutrals, deep botanical green, generous whitespace, refined serif headlines, restrained navigation, and large lifestyle imagery. The supplied reference image communicates the visual direction for the storefront; it is a design reference, not a claim that the screenshot was captured from the running application.

## Storefront concept

Forma is presented as a more considered way to shop for everyday home objects. The visual language is intentionally quiet and product-led:

- Editorial landing-page composition with a prominent lifestyle hero.
- Clear navigation for **Shop**, **Our approach**, and **Journal**.
- Search and shopping-bag affordances kept in the header.
- Warm off-white surfaces, forest-green accents, and subtle earth tones.
- Strong typography hierarchy and spacious layouts that let product imagery lead.

## Engineering highlights

- **Angular storefront** with a standalone-component architecture, typed API contracts, dependency injection, and reactive state.
- **Spring Boot REST API** for catalogue and order workflows.
- **PostgreSQL** persistence with versioned **Flyway** migrations and seeded sample products.
- **Stripe Checkout** integration in test mode.
- Optional **MetaMask + Ganache** local-chain payment flow, with backend transaction verification.
- Server-side pricing and order creation; reserved stock is released when unpaid orders expire.
- **Docker Compose** development environment and **GitHub Actions** checks for backend tests, frontend tests, and builds.

## Technology stack

| Area | Technologies |
|---|---|
| Frontend | Angular, TypeScript, HTML, CSS |
| Backend | Java 21, Spring Boot, Maven |
| Data | PostgreSQL, Flyway |
| Payments | Stripe test mode, MetaMask, Ganache |
| Development | Docker Compose, GitHub Actions |

## Run locally

### Requirements

- Docker Desktop
- Node.js 24
- Java 21 (only required to run the backend outside Docker)

### Start the application

```powershell
if (-not (Test-Path .env)) { Copy-Item .env.example .env }
docker compose up --build -d
```

Open the storefront at <http://localhost:4201>. The API is available at <http://localhost:8081/api/products>.

Docker Compose starts PostgreSQL, Ganache, the API, and the Angular development server. Flyway applies the schema migrations and seeds 16 sample products automatically.

Useful commands:

```powershell
docker compose logs -f backend
docker compose down
```

Compose uses project-specific ports to avoid common local conflicts:

| Service | Port |
|---|---:|
| PostgreSQL | 5433 |
| Ganache | 8546 |
| Spring Boot API | 8081 |
| Angular storefront | 4201 |

`docker compose down` preserves the PostgreSQL volume. Avoid `docker compose down -v` unless you intend to delete the local database.

## Payment testing

### Stripe Checkout

Set `STRIPE_SECRET_KEY` in `.env` to a Stripe **test-mode** secret (`sk_test_...`). Use Stripe's standard test card `4242 4242 4242 4242`, any future expiry date, and any CVC. Never use a live secret for local testing.

After checkout, the storefront confirms payment with the API and displays a printable receipt. Unpaid orders expire after 35 minutes and release their reserved stock.

### MetaMask and Ganache

The optional local test chain uses chain ID `1337` and RPC URL `http://127.0.0.1:8546`. Add this network to MetaMask and import a funded test account from Ganache's local startup output.

The application requests the quoted ETH amount and the backend verifies the transaction on Ganache before marking the order as paid. **Use only local test accounts and test funds.** Never connect a real wallet or real funds to this local chain.

## Validation

```powershell
Set-Location backend
.\\mvnw.cmd test

Set-Location ..\\frontend
npm ci
npm test -- --watch=false
npm run build
```

GitHub Actions runs backend tests against PostgreSQL and frontend tests/build on pushes and pull requests.

## Deployment notes

`render.yaml` defines a **staging** setup using a free Render web service and free PostgreSQL database. Free Render databases expire after 30 days and are deleted after the 14-day recovery window; free web services may sleep after inactivity. This configuration is not intended for production or important customer data.

`frontend/vercel.json` builds the Angular application and proxies `/api/*` to the Render API. Deploy the Render blueprint first, then deploy Vercel with `frontend` as its root directory and configure `STOREFRONT_URL` on the API service.

Ganache is for local testing only and should not be exposed in a public deployment.

---

*Forma is a portfolio project exploring the intersection of thoughtful storefront design and full-stack commerce engineering.*
