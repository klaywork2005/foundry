# Foundry

Foundry is an inventory, production, catalog, order, and profit management application for a 3D printing business.

## Technology stack

| Area | Tools |
| --- | --- |
| Backend | JDK 27, Spring Boot 4.2.1, Spring Web MVC, Spring Data JPA, Spring Security 7, Flyway, Actuator |
| Database | MariaDB 12 |
| Frontend | Angular 22, TypeScript 6, RxJS, SCSS, Open Props design tokens, Vitest |
| CI | GitHub Actions (`.github/workflows/ci.yml`) |

## Repository structure

| Path | Contents |
| --- | --- |
| `backend/` | Spring Boot API, calculators, JPA entities, Flyway migrations (`V1__initial_schema.sql`), security config, and tests |
| `frontend/` | Angular 22 SPA with dev proxy (`proxy.conf.json`), auth guard, login, dashboard, products, orders, and light/dark rainbow theme |
| `.github/workflows/ci.yml` | Automated backend (with MariaDB 12 container) and frontend CI checks |

## Pricing model

Every product design supports **5 sizes × 5 finishes (25 variants)**:
- Sizes: `6"` ($30), `8"` ($40), `10"` ($50), `12"` ($70), `13"` ($100)
- Unpainted finishes (+$0): `White`, `Beige`, `Marble`
- Handpainted finishes (+$10): `Handpainted Bronze`, `Handpainted Graphite`

## Environment variables

Secrets are never committed to Git. Set these locally (PowerShell example):

```powershell
$env:FOUNDRY_DB_USERNAME = "foundry_app"
$env:FOUNDRY_DB_PASSWORD = "<your-local-db-password>"
$env:FOUNDRY_ADMIN_USERNAME = "admin"       # optional, defaults to admin
$env:FOUNDRY_ADMIN_PASSWORD = "<your-local-admin-password>"
```

Optional overrides:
- `FOUNDRY_DB_URL` (default: `jdbc:mariadb://localhost:3306/foundry`)
- `FOUNDRY_TEST_DB_URL` (default: `jdbc:mariadb://localhost:3306/foundry_test`)
- `SPRING_PROFILES_ACTIVE=prod` (enables `application-prod.properties`: disables SQL logging, enforces `Secure` + `SameSite=Strict` cookies, hides health details)

## Running locally

### 1. Backend (`:8080`)

```powershell
Set-Location backend
.\mvnw.cmd spring-boot:run
```

Flyway runs `V1__initial_schema.sql` automatically on startup. Check health at `http://localhost:8080/actuator/health`.

### 2. Frontend (`:4200`)

```powershell
Set-Location frontend
npm ci
npm start
```

Open `http://localhost:4200`. Angular proxies `/api/*` to `http://localhost:8080` using `proxy.conf.json`.

## Running tests & builds

Backend (requires `foundry_test` DB + env vars for `@SpringBootTest` integration tests):
```powershell
Set-Location backend
.\mvnw.cmd test
.\mvnw.cmd clean package
```

Frontend:
```powershell
Set-Location frontend
npx ng test --watch=false
npm run build
```

## Key API endpoints

- **Auth:** `GET /api/auth/csrf`, `POST /api/auth/login`, `POST /api/auth/logout`, `GET /api/auth/me`
- **Catalog:** `GET /api/designs`, `POST /api/designs`, `GET /api/designs/{id}/variants`
- **Inventory & Costing:** `GET /api/items`, `POST /api/items`, `PATCH /api/items/{id}/status`, `POST /api/items/{id}/cost`
- **Orders:** `GET /api/orders`, `GET /api/orders/{id}`, `POST /api/orders`, `PATCH /api/orders/{id}/status`
- **Dashboard:** `GET /api/dashboard/summary`
- **Monitoring:** `GET /actuator/health` (public minimal status; details only when authorized)
