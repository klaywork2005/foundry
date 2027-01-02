# Chapter 12 · Run Foundry with Docker Compose

**The ticket** — A new developer wants to run Foundry. Their laptop already has a database listening on port 3306. Can you give them an isolated copy of the app without changing their existing database?

Start with the [Compose file](../compose.yaml). It describes three **services**. A service defines how to run one part of an application. A container is an instance of that service. Compose groups these services, their network and their storage into a **project** called `foundry-lab`.

## 1. Follow one request

```text
Windows browser
   │  http://127.0.0.1:14200
   ▼
web   Nginx on 8080 ── files and Angular routes → index.html, JavaScript, CSS
   │  /api/dashboard/summary
   ▼
api   Spring Boot on 8080
   │  jdbc:mariadb://db:3306/foundry
   ▼
db    MariaDB on 3306 ── /var/lib/mysql → db-data volume
```

The browser downloads Angular from Nginx. Angular runs **in the browser**. When Angular requests `/api/dashboard/summary`, the browser sends the request to the same web address. The [Nginx configuration](../frontend/nginx.conf) forwards the path and session cookie to `api:8080`. This is a **reverse proxy**. Spring checks the session and uses the database to calculate the response.

Compose creates a network and provides DNS for its service names. Only containers on that network need to resolve `api` and `db`. Nginx refreshes its lookup when Docker replaces the API. Each container has its own network namespace, so both web and API can listen on 8080.

Only `web` publishes a port. In `127.0.0.1:14200:8080`, the three pieces are the host address, the host port and the container port. Your existing Windows MariaDB can keep port 3306 because this database has no host port mapping.

## 2. Inspect a running lab

Run these blocks in PowerShell at the repository root, next to `compose.yaml`. For a new checkout, follow section 5 first.

```powershell
docker compose config --quiet
docker compose ps
docker compose logs --tail 15 api
```

The first command validates the configuration and stays quiet on success. Plain `docker compose config` can print resolved passwords. The second command shows each container's state and port mappings. In the third, look for Flyway's migration check and Spring's startup message.

Open [the local login page](http://127.0.0.1:14200/login). Use `admin` and the value of `LAB_ADMIN_PASSWORD` from the local `.env` file. Keep that file private. It is ignored by Git. The two database passwords serve different accounts and cannot sign you in to the website.

Now compare these requests.

```powershell
docker compose exec -T api curl -fsS http://127.0.0.1:8080/actuator/health
curl.exe -i http://127.0.0.1:14200/api/dashboard/summary
```

The first command runs **inside the API container**. Expect `"status":"UP"`. The second starts on Windows and goes through Nginx. Expect **401 Unauthorized** because curl has no browser session. A 401 here is useful evidence that the request reached the protected endpoint. Sign in through the browser to see the authenticated result.

## 3. Why startup order matters

A running database process may still be initializing its tables. If Spring starts too early, Flyway can exit before the login page is usable. Read the dependency in `compose.yaml` from the point of view of the service that needs something.

```yaml
api:
  depends_on:
    db:
      condition: service_healthy
```

| Service | What the health check asks |
|---|---|
| `db` | Can MariaDB accept a connection, and has InnoDB initialized? |
| `api` | Does Spring's Actuator health endpoint answer successfully? |
| `web` | Can Nginx serve the Angular entry page? |

The API waits for the DB, then web waits for the API. `--wait` makes Compose wait for the three checks. These checks describe startup and current health. They do not guarantee that a future login will work or automatically repair a stopped dependency.

## 4. A five-minute incident drill

Do this only on your own lab when nobody else is using it. Predict what will happen if the API goes offline while Nginx stays up.

```powershell
docker compose stop api
try {
    docker compose ps -a
    curl.exe -s -o NUL -w "%{http_code}\n" http://127.0.0.1:14200/login
    curl.exe -s -o NUL -w "%{http_code}\n" http://127.0.0.1:14200/api/dashboard/summary
    docker compose logs --tail 8 web
} finally {
    docker compose up -d --wait
}
```

In the lab run, the login page returned **200** while the API request gave **502 Bad Gateway**. Nginx logged `Host is unreachable` while connecting to the upstream API. Read the Nginx error and check the API state before changing database credentials. After recovery, repeat the dashboard request. Give Docker DNS a few seconds to refresh if necessary. A **401** means the protected endpoint is answering again.

## 5. Set up a fresh checkout

Use Docker Desktop in Linux container mode, PowerShell 7.2+ and JDK 27. The [backend image](../backend/Dockerfile) consumes the JAR produced by [Maven](09-maven.md). The [web image](../frontend/Dockerfile) builds Angular with Node 26 in one stage and copies the compiled browser files into an unprivileged Nginx runtime.

Create the local passwords **once**, only if this checkout has no `.env`. If one already exists, preserve its values and add missing keys from [the template](../.env.example). Keep the file with your local lab. It holds plaintext local credentials and is unsuitable for production.

```powershell
if (Test-Path -LiteralPath .env) { throw 'Keep the existing .env file' }
git check-ignore -q .env
if ($LASTEXITCODE -ne 0) { throw 'Check .gitignore before creating .env' }
$settings = foreach ($line in Get-Content .env.example) {
    if ($line -match '_PASSWORD=$') {
        $line + [Convert]::ToHexString([Security.Cryptography.RandomNumberGenerator]::GetBytes(18))
    } else { $line }
}
New-Item -Path .env -ItemType File -Value ($settings -join [Environment]::NewLine) -ErrorAction Stop | Out-Null
```

Build and start the project.

```powershell
Push-Location .\backend
try {
    .\mvnw.cmd clean verify
    if ($LASTEXITCODE -ne 0) { throw 'Fix backend verification before building the image' }
} finally { Pop-Location }
docker compose up -d --build --wait
```

After a Java change, repeat both steps. For Angular-only changes, the Compose build alone is sufficient. If you only stopped the application, run `docker compose up -d --wait`. Set `LAB_WEB_PORT` in `.env` if 14200 is taken, and use the new port in browser and curl requests.

## 6. Keep the data when containers change

The named volume `db-data` holds MariaDB's files outside the database container. In the lesson run, replacing all three containers preserved the original Flyway migration timestamp and all five seeded sizes and finishes. Flyway reported that the schema was already current.

| Command | What happens |
|---|---|
| `docker compose stop` | Stops the containers. Keeps them and their data. |
| `docker compose up -d --wait` | Starts the services in the background and waits for readiness. |
| `docker compose down` | Removes the containers and project network. Keeps the named volume. |
| `docker compose down -v` | Also deletes the project volume and its database. Avoid this during troubleshooting. |

A volume is persistent storage. Keep separate backups for any data you care about. MariaDB uses its initialization variables when the data directory is empty. Changing `LAB_DB_PASSWORD` in `.env` alone cannot rotate the password stored in an existing database.

**Checkpoint** — The login page opens, but a login attempt gets 502. Which two services would you inspect first, and what command would show you their logs together?

**[Next chapter](13-kubernetes.md)** — Map these services and health checks to Kubernetes Pods, Deployments, Services and probes.

Read more in Docker's [Compose networking guide](https://docs.docker.com/compose/how-tos/networking/), [startup order guide](https://docs.docker.com/compose/how-tos/startup-order/) and [down reference](https://docs.docker.com/reference/cli/docker/compose/down/), plus the [Nginx proxy documentation](https://nginx.org/en/docs/http/ngx_http_proxy_module.html).
