# Chapter 11 · Docker and the case of the missing database

A teammate says, “Maven passed. We packaged that exact JAR. Why does the API exit before I can log in?” By the end of this lab you should be able to explain how both statements can be true and decide which log to open first.

## 1. Follow the files

```text
Maven clean verify → executable JAR → docker build → image
                                                       │
                          docker run + runtime settings │
                                                       ▼
PowerShell → 127.0.0.1:18080 → API container on 8080 → mariadb:3306
```

A **virtual machine** boots a guest operating system with its own kernel. A **container** runs isolated processes using the container host's kernel. For Linux containers on Windows, Docker Desktop supplies a Linux environment. Foundry still needs a Java runtime, so we include one in the image.

An **image** is a read-only package with filesystem layers and launch settings. A **container** is one instance of it with its own state. Start the image twice on different host ports and you can run two copies with different database settings. Removing either container leaves the image available.

## 2. Try this now with Java 27

Use PowerShell from the repository root. If you already have a JAR from a successful [Maven verification](09-maven.md), skip the first block.

```powershell
Push-Location .\backend
try {
    .\mvnw.cmd clean verify
    if ($LASTEXITCODE -ne 0) { throw 'Fix the build before continuing' }
} finally { Pop-Location }
```

Inspect the package without Docker or a running database.

```powershell
$jar = (Get-Item .\backend\target\backend-*.jar).FullName
java -Djarmode=tools -jar $jar list-layers
```

Spring Boot reports four groups. To see how much code lives in each, run the same extraction as the Dockerfile in a fresh temporary directory.

```powershell
$lab = Join-Path ([IO.Path]::GetTempPath()) ("foundry-" + [guid]::NewGuid())
java -Djarmode=tools -jar $jar extract --layers --destination $lab
if ($LASTEXITCODE -ne 0) { throw 'Layer extraction failed' }
Get-ChildItem -Directory $lab | ForEach-Object {
    $files = @(Get-ChildItem -File -Recurse $_.FullName)
    [pscustomobject]@{
        Layer = $_.Name
        Files = $files.Count
        Bytes = [long](($files | Measure-Object Length -Sum).Sum)
    }
}
```

| Layer | Files in the lesson build | Bytes |
|---|---:|---:|
| dependencies | 86 | 59,670,020 |
| spring-boot-loader | 0 | 0 |
| snapshot-dependencies | 0 | 0 |
| application | 1 | 86,330 |

The empty groups are normal for this build. The application JAR in the extracted layout references the libraries in the adjacent `lib/` folder. Keep them together. If you change one pricing calculation, the small application layer should change. Docker can reuse the large dependency layer if its contents and earlier layers are unchanged. The extraction step still runs when the input JAR changes.

## 3. Read the [Dockerfile](../backend/Dockerfile)

| Instruction | What happens |
|---|---|
| First `FROM` and `WORKDIR` | Start an extraction stage with the Java 27 runtime in `/build`. |
| `COPY` and `RUN` | Bring in the verified JAR and extract its groups during the build. The [ignore file](../backend/.dockerignore) restricts the build context to the packaged backend JAR. |
| Second `FROM` and four `COPY --from` lines | Install curl for health checks and assemble the runtime under `/app`, copying the least frequently changed files first. The full original JAR stays in the extraction stage. |
| `USER 10001:10001` | Start the application with a non-root user and group. |
| `EXPOSE 8080` | Document the port Spring listens on. Publishing a host port is a separate runtime choice. |
| `ENTRYPOINT` | Run `java -jar foundry.jar` when the container starts. This is when Spring reads the database settings and Flyway applies migrations. |

The Java runtime comes from [Eclipse Temurin](https://hub.docker.com/_/eclipse-temurin). A **registry** stores and distributes images. A **tag** such as `27-jre` can move as updates arrive. A **digest** identifies exact image content. A release pipeline can record the digest it tested and promote that same image across environments.

## 4. Run the container lab when Docker is available

Use a local Linux container engine, such as [Docker Desktop on Windows](https://docs.docker.com/desktop/setup/install/windows-install/). Use one PowerShell window at the repository root. Run each block separately and stop on errors. The first command should report both a client and a server.

```powershell
docker version
docker build -t foundry-backend:lab .\backend
docker image history foundry-backend:lab
```

Here `-t` assigns a local tag. The last argument is the **build context**, the directory Docker uses for the Dockerfile and its local inputs. Rebuild the JAR after editing Java code. Otherwise Docker may package yesterday's code.

Create a temporary network and an empty MariaDB instance. The credentials are disposable and visible to anyone with Docker access. Leave your existing database and real credentials out of this lab.

```powershell
$net = "foundry-lab-" + [guid]::NewGuid()
docker network create $net
if ($LASTEXITCODE -ne 0) { throw 'Network creation failed' }
$pass = [guid]::NewGuid().ToString('N')
$db = docker run -d --rm --network $net --network-alias mariadb `
    -e MARIADB_RANDOM_ROOT_PASSWORD=1 -e MARIADB_DATABASE=foundry_test `
    -e MARIADB_USER=foundry_app -e "MARIADB_PASSWORD=$pass" mariadb:12
if ($LASTEXITCODE -ne 0) { throw 'Database launch failed' }
```

Wait for the database. Repeat this short block until it prints `True`. A process can be running while its database is still initializing.

```powershell
docker exec $db healthcheck.sh --connect --innodb_initialized
$LASTEXITCODE -eq 0
```

Start the API. The `-e` flags supply environment variables for this instance. See [Foundry's runtime configuration](../backend/src/main/resources/application.properties) for the corresponding Spring settings.

```powershell
$api = docker run -d --network $net -p 127.0.0.1:18080:8080 `
    -e FOUNDRY_DB_URL=jdbc:mariadb://mariadb:3306/foundry_test `
    -e FOUNDRY_DB_USERNAME=foundry_app -e "FOUNDRY_DB_PASSWORD=$pass" `
    -e "FOUNDRY_ADMIN_PASSWORD=$([guid]::NewGuid())" foundry-backend:lab
if ($LASTEXITCODE -ne 0) { throw 'API launch failed' }
docker ps -a --filter "id=$api"
docker logs --tail 30 $api
```

Wait for `Started BackendApplication` in the API logs. Use the host port to send two requests.

```powershell
curl.exe -i http://127.0.0.1:18080/actuator/health
curl.exe -i http://127.0.0.1:18080/api/dashboard/summary
```

Look for **200** with `"status":"UP"` on health and **401** on the dashboard. A visitor with no session should be denied. This quick check is a **smoke test**. It leaves pricing, order management and authenticated sessions to more extensive tests. Angular's development proxy still targets port 8080 on the host. This lab uses 18080 so you can test the API independently.

Clean up the two lab containers and their network. The API is kept after a crash so you can read its logs. The database uses `--rm`, so stopping it also discards its anonymous storage. A **named volume** lets a database keep data across container replacements. We'll use one in Chapter 12.

```powershell
docker stop $api
docker rm $api
docker stop $db
docker network rm $net
```

## 5. Solve the ticket

The [GitHub Actions backend job](../.github/workflows/ci.yml) gives the same MariaDB service two addresses. Decide where the client runs before choosing the address.

| Client | Address | Why it works |
|---|---|---|
| Maven tests on the runner | `127.0.0.1:3306` | The service publishes its database port to the runner. Tests read `FOUNDRY_TEST_DB_URL`. |
| Spring inside the API container | `mariadb:3306` | The API joins the service network. Docker resolves the alias. The packaged app reads `FOUNDRY_DB_URL`. |
| curl on the runner | `127.0.0.1:18080` | The port mapping forwards host port 18080 to API port 8080. |

If you omit `FOUNDRY_DB_URL`, Foundry defaults to `localhost:3306/foundry`. Inside the API container, **localhost means the API container itself**. No database is listening there. Changing the browser port cannot repair that connection.

| Evidence | First check |
|---|---|
| Docker cannot find `target/backend-*.jar` | Did Maven finish successfully? Did the build use `backend/` as its context? |
| `UnknownHostException: mariadb` | Check the network and DB alias. |
| `Connection refused` during Flyway startup | Check the destination, port and database readiness. |
| `Access denied for user` | Check the injected credentials and MariaDB grants for that user and source host. Keep passwords out of logs. |
| API runs but curl cannot connect | Confirm the published port using `docker port $api`, then inspect startup logs. |

The GitHub job tags the image with the revision, checks the endpoints and removes the test container. It never pushes an image or deploys the app. The [Jenkins example](../Jenkinsfile) archives the build artifacts and has no Docker requirement.

**Checkpoint** — Change the mapping to `127.0.0.1:19090:8080`. Which address changes? Only the URL used by curl on the host. The API still listens on 8080 and reaches MariaDB on 3306.

**[Next chapter](12-compose.md)** — Use Docker Compose to describe the network, health checks and storage in a file, then connect Angular to the API.

## References

- [Spring Boot layered Dockerfiles](https://docs.spring.io/spring-boot/reference/packaging/container-images/dockerfiles.html) and the [Dockerfile reference](https://docs.docker.com/reference/dockerfile/)
- [Docker bridge networking](https://docs.docker.com/engine/network/drivers/bridge/), [port publishing](https://docs.docker.com/engine/network/port-publishing/) and [volumes](https://docs.docker.com/engine/storage/volumes/)
- [MariaDB image settings](https://mariadb.com/docs/server/server-management/automated-mariadb-deployment-and-administration/docker-and-mariadb/mariadb-server-docker-official-image-environment-variables) and [health checks](https://mariadb.com/docs/server/server-management/automated-mariadb-deployment-and-administration/docker-and-mariadb/using-healthcheck-sh)
- [GitHub Actions service containers](https://docs.github.com/en/actions/tutorials/use-containerized-services/use-docker-service-containers) and [job network context](https://docs.github.com/en/actions/reference/workflows-and-actions/contexts#job-context)
