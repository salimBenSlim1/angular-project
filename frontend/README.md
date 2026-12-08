# Forma storefront

The Angular storefront runs at `http://localhost:4200` and proxies `/api` requests to the Spring Boot backend at `http://localhost:8080`.

## Run locally

Start the backend from `backend`:

```powershell
.\mvnw.cmd spring-boot:run
```

Install the frontend dependencies once, then start the Angular dev server from `frontend`:

```powershell
npm install
npm start
```

The catalog is currently sample data served by `GET /api/products`. PostgreSQL has not been configured or synchronized. Review `../backend/database/postgresql-schema-review.sql`; it is a draft and must not be applied until approved.

## Verify

```powershell
npm run build
npm test -- --watch=false
```
