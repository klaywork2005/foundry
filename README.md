# Foundry

Foundry is an inventory, production, catalog, order, and profit management application for a 3D printing business.

## Using the installed Windows lab

Run `.\Start-Foundry.ps1` from PowerShell 7.3 or later in this directory to resume the installed lab. It reuses local images and existing releases. Run it again after a rollout to reconnect the local ports.

Open [Foundry](http://127.0.0.1:14400/login) and sign in as `admin` using `ADMIN_PASSWORD` from `helm/.env`. The [Grafana dashboard](http://127.0.0.1:14500/d/foundry-api) uses `admin` and `GRAFANA_PASSWORD` from `monitoring/.env`. Check [Prometheus alerts](http://127.0.0.1:14501/alerts) for monitoring issues.

The Compose copy on port 14200 and Kubernetes exercise on port 14300 each have separate data. Use port 14400 consistently when working on an order.

1. Create a design and choose a variant. Add physical items with unique codes and record their costs.
2. Advance each item through its production stages until available.
3. Create an order from available items. Cancelling releases reserved stock and retains the order history.
4. Record the print plan and inspection, prepare the packing slip, then save shipping details and mark the order shipped. Review revenue and costs in Sales and Stats.

Connections accepts one JSON order at a time, for example `{"orderNumber":"A-101","channel":"Direct","itemCodes":["ITEM-1"]}`. Use an existing available item code. Review the order before saving. Payment and shipping records are manual. Printer plans do not operate hardware. Kafka is a separate exercise.

## Technology stack

| Area | Tools |
| --- | --- |
| Backend | JDK 27, Spring Boot 4.2.1, Spring Web MVC, Spring Data JPA, Spring Security 7, Flyway, Actuator |
| Database | MariaDB (12 in CI), H2 in MariaDB mode for local tests |
| Frontend | Angular 22, TypeScript 6, RxJS, SCSS, Open Props design tokens, Vitest |
| Kubernetes | [Local kind cluster](k8s/kind.yaml), Deployments, Services, StatefulSet and Kustomize |
| Container | [Backend Dockerfile](backend/Dockerfile), Eclipse Temurin 27 JRE, Linux |
| Packaging | [Helm 4 chart](helm/foundry/Chart.yaml), local release and smoke test |
| Monitoring | [Optional lab](docs/15-monitoring.md) with Micrometer, Prometheus and Grafana |
| Event streaming | [Isolated Kafka lab](docs/16-kafka.md) with a Helm broker and test-only Java client |
| Infrastructure as code | [Terraform lab](docs/17-terraform.md) managing an isolated preview namespace and CPU quota |
| CI | GitHub Actions (`.github/workflows/ci.yml`) |

## Repository structure

| Path | Contents |
| --- | --- |
| `backend/` | Spring Boot API, calculators, JPA entities, Flyway migrations (initial schema and order fulfillment), security config, and tests |
| `frontend/` | Angular 22 SPA with dev proxy (`proxy.conf.json`), auth guard, login, dashboard, products, orders, and light/dark rainbow theme |
| [CI workflow](.github/workflows/ci.yml) | Automated backend (with MariaDB 12 container) and frontend checks |
| [Chapter 9 · Maven in Foundry](docs/09-maven.md) | Follow a real build, trace dependencies and diagnose a failed integration test |
| [Chapter 10 · Jenkins and GitHub Actions](docs/10-jenkins.md) | Trace a pull request, inspect test reports and compare the workflow with the [Jenkinsfile](Jenkinsfile) |
| [Chapter 11 · Docker and containers](docs/11-docker.md) | Inspect JAR layers without Docker, build the API image and diagnose a failed database connection |
| [Chapter 12 · Docker Compose](docs/12-compose.md) | Run Angular, Spring Boot and MariaDB together and investigate a 502 response |
| [Chapter 13 · Kubernetes](docs/13-kubernetes.md) | Trace traffic, compare container restarts with Pod replacement, scale web replicas and diagnose a blocked rollout |
| [Chapter 14 · Helm](docs/14-helm.md) | Compare release revisions with Deployment revisions, test a three-replica upgrade and roll it back |
| [Chapter 15 · Monitoring and observability](docs/15-monitoring.md) | Trace nine 401s to two clients, estimate dashboard latency and watch an alert fire and clear |
| [Chapter 16 · Kafka](docs/16-kafka.md) | Follow an order through two consumer groups, measure lag and safely replay a duplicate event |
| [Chapter 17 · Terraform](docs/17-terraform.md) | Diagnose a rejected Pod, review plans, repair quota drift and preview a replacement |
| [Chapter 18 · Production troubleshooting](docs/18-incident-response.md) | [Run an isolated drill](incidents/Invoke-IncidentLab.ps1), diagnose a stalled rollout and a 502, then verify a fresh user session |

## Run the full local stack

The [Compose lab](compose.yaml) serves Angular through Nginx at [127.0.0.1:14200](http://127.0.0.1:14200/login). Only the web port is published. The database has its own named volume. The browser sends API requests through Nginx.

For a fresh checkout, [create the local .env and verify the backend JAR](docs/12-compose.md#5-set-up-a-fresh-checkout). With those in place and Docker Desktop running, use PowerShell in the repository root.

```powershell
docker compose up -d --build --wait
docker compose ps
```

Sign in as `admin` with `LAB_ADMIN_PASSWORD` from your untracked `.env`. Run `docker compose stop` to pause the lab. The standalone development servers below are optional when running the stack.

## Kubernetes lab

The [Chapter 13 lab](docs/13-kubernetes.md) runs a separate instance at [localhost:14300](http://localhost:14300/login) using one local kind node. Docker Compose can keep running alongside it. With a verified Maven JAR, run `.\k8s\Start-Lab.ps1` from PowerShell in this folder. Sign in as `admin` using `ADMIN_PASSWORD` from the untracked `k8s/.env`. See [setup and shutdown](docs/13-kubernetes.md#6-start-or-resume-the-lab) for details.

## Helm lab

The [Chapter 14 release](docs/14-helm.md) runs in namespace `foundry-helm` on the Chapter 13 cluster. From PowerShell at the project root, run `.\helm\Start-Lab.ps1 -Open` with that cluster running. The launcher installs the release if needed, tests it and forwards [127.0.0.1:14400](http://127.0.0.1:14400/login) until Ctrl+C. Sign in as `admin` with `ADMIN_PASSWORD` from the private `helm/.env`. The command leaves any existing release revision unchanged.

## Pricing model

The initial migration seeds five sizes and five finishes. Foundry combines them into 25 variants per design. A variant's price is the size's base price plus the finish surcharge.

## Verify a checkout

Use JDK 27 and Node.js 26 to match CI. Start PowerShell at the repository root. The backend includes the Maven Wrapper, so a global `mvn` command is optional. The first build downloads dependencies.

```powershell
Set-Location .\backend
.\mvnw.cmd --version
.\mvnw.cmd clean verify
.\mvnw.cmd dependency:tree "-DoutputFile=target/dependency-tree.txt"
```

`test` runs the unit and MVC slice tests. `verify` also packages the Spring Boot JAR and runs the full application, HTTP and persistence tests. Generate the dependency tree **after** `clean` because Maven removes `target/` during cleanup.

Local tests use an in-memory database by default and run the Flyway migration. CI supplies `FOUNDRY_TEST_DB_URL`, `FOUNDRY_DB_USERNAME` and `FOUNDRY_DB_PASSWORD` to use a dedicated MariaDB database. Only point the test URL at a disposable test database.

After Maven succeeds, the GitHub Actions backend job builds the API image and checks it against the same MariaDB service. It does not publish the image. To build locally with a Linux Docker engine, run `docker build -t foundry-backend:lab .` from `backend/` after `clean verify`. See [the Docker lab](docs/11-docker.md) for the runtime settings.

In another PowerShell window at the repository root, verify the Angular app.

```powershell
Set-Location .\frontend
npm ci
npm test -- --watch=false
npm run build
```

## Run the application locally

The running backend requires a MariaDB database and a user with permission to apply migrations. Create the database first, then set these variables in the same PowerShell session you use to start the backend. Keep real passwords out of Git.

```powershell
$env:FOUNDRY_DB_USERNAME = "foundry_app"
$env:FOUNDRY_DB_PASSWORD = Read-Host 'Local MariaDB password' -MaskInput
$env:FOUNDRY_ADMIN_USERNAME = "admin"       # optional, defaults to admin
$env:FOUNDRY_ADMIN_PASSWORD = Read-Host 'Foundry admin password' -MaskInput
```

The prompts use PowerShell 7.1 or newer. `FOUNDRY_DB_URL` defaults to `jdbc:mariadb://localhost:3306/foundry`. The production profile (`SPRING_PROFILES_ACTIVE=prod`) disables SQL logging, enables secure cookies with strict SameSite settings and hides health details.

### 1. Backend on port 8080

From `backend/`, run the following command.

```powershell
.\mvnw.cmd spring-boot:run
```

Flyway applies pending migrations from `backend/src/main/resources/db/migration` on startup. Check health at `http://localhost:8080/actuator/health`.

### 2. Frontend on port 4200

From `frontend/` after installing dependencies, start the development server.

```powershell
npm start
```

Open `http://localhost:4200`. Angular proxies requests under `/api` to `http://localhost:8080` using `proxy.conf.json`.

## Key API endpoints

- **Auth:** `GET /api/auth/csrf`, `POST /api/auth/login`, `POST /api/auth/logout`, `GET /api/auth/me`
- **Catalog:** `GET /api/designs`, `POST /api/designs`, `GET /api/designs/{id}/variants`
- **Inventory & Costing:** `GET /api/items`, `POST /api/items`, `PATCH /api/items/{id}/status`, `POST /api/items/{id}/cost`
- **Orders:** `GET /api/orders`, `GET /api/orders/{id}`, `POST /api/orders`, `PATCH /api/orders/{id}/status`, `PATCH /api/orders/{id}/details` (optional `?nextStatus=SHIPPED` to save and ship in one transaction)
- **Dashboard:** `GET /api/dashboard/summary`
- **Monitoring:** `GET /actuator/health` (public minimal status; details only when authorized)
