# Forma storefront

Forma is an Angular storefront backed by a Spring Boot API, PostgreSQL, Stripe Checkout test mode, and an optional MetaMask flow on a local Ganache chain.

## Run locally

Requirements: Docker Desktop, Node.js 24, and Java 21 (only needed to run the backend outside Docker).

```powershell
if (-not (Test-Path .env)) { Copy-Item .env.example .env }
docker compose up --build -d
```

Open the Compose storefront at <http://localhost:4201>. The API is available at <http://localhost:8081/api/products>. Docker Compose starts PostgreSQL, Ganache, the API, and the Angular development server; Flyway applies schema migrations automatically and seeds 16 sample products. Use `docker compose logs -f backend` to inspect API startup. If you run Angular on the host with `npm start`, its proxy also points to the Compose API on port 8081 at <http://localhost:4200>.

Compose uses project-specific ports (PostgreSQL 5433, Ganache 8546, API 8081, storefront 4201) to avoid colliding with common local services. `docker compose down` stops the services but preserves the PostgreSQL volume. Do not use `docker compose down -v` unless you intend to delete the project database.

Docker Compose is the run/orchestration tool for this Java and Angular application; CMake is intended for native C/C++ build systems and is not needed here.

## Payments

### Ganache and MetaMask

Ganache is a local-only test chain (chain ID `1337`). The local receiver address in `.env.example` is one of Ganache's deterministic test accounts. Start Compose, then add a MetaMask network with RPC URL `http://127.0.0.1:8546`, chain ID `1337`, and currency `ETH`. Import a funded test account from Ganache's local startup output into MetaMask; never use a real wallet or real funds with this chain. The app creates an order using server-side prices, requests the exact quoted ETH amount, and the backend verifies the transaction on Ganache before marking the order paid.

Set `GANACHE_RECEIVER_ADDRESS` in `.env` if you want to use another receiver address. Keep this local test-chain receiver setting empty in hosted deployments unless you intentionally expose a reachable test RPC.

### Stripe test mode

Set `STRIPE_SECRET_KEY` in `.env` to a Stripe **test-mode** secret key (`sk_test_...`). The app redirects to Stripe's hosted Checkout page. For a test payment, use Stripe's standard test card `4242 4242 4242 4242`, any future expiry date, and any CVC. Never use a live secret key for local testing.

After payment, the storefront confirms the payment with the API and shows a printable receipt. Orders whose payment is not completed expire after 35 minutes and release reserved stock.

## Validation

```powershell
Set-Location backend
.\mvnw.cmd test

Set-Location ..\frontend
npm ci
npm test -- --watch=false
npm run build
```

GitHub Actions runs backend tests against PostgreSQL and frontend tests/build on each push and pull request.

## Deployment

`render.yaml` defines a free Render web service and free PostgreSQL database for staging. Free Render Postgres expires after 30 days and is deleted after its 14-day recovery window; free web services sleep after 15 minutes idle. Do not use this configuration for production or important customer data. On first startup, Spring runs the versioned Flyway migrations, creating the schema and seeding the catalog (including the extra products in V3); Flyway records applied versions, so later deployments do not duplicate products. `frontend/vercel.json` builds the Angular app and proxies `/api/*` to `https://forma-commerce-api.onrender.com`. Deploy the Render blueprint first, then deploy Vercel with the frontend folder as its root directory and set `STOREFRONT_URL` on the Render API to the Vercel origin. Configure a Stripe test secret in Render's environment settings if you want test checkout there. Do not configure Ganache for a public deployment; it is intended only for local testing.

The Vercel rewrite expects the Render API service name `forma-commerce-api`. If you change that name, update the API destination in `frontend/vercel.json` to match.
