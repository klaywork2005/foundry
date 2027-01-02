# Chapter 9 · Build and verify Foundry

An order can have the correct quantity and the wrong price. A build can produce a valid JAR and still fail for exactly that reason. In this chapter, follow a single price from a Flyway migration to a build result.

## 1. Start in the module that owns the build

Open PowerShell at the Foundry repository root. The root contains two projects. The Spring Boot backend uses Maven. The Angular frontend uses npm.

```powershell
Set-Location .\backend
.\mvnw.cmd --version
.\mvnw.cmd clean verify
```

If your prompt already ends in `backend`, skip the first line. If you see an error that `mvn` is unrecognized, use `.\mvnw.cmd`. The leading `.\` tells PowerShell to run the wrapper in the current folder. The [wrapper configuration](../backend/.mvn/wrapper/maven-wrapper.properties) selects Maven 3.10.2. Check that the version output reports Java 27. On Linux, including the CI runner, use `./mvnw` from the same folder.

## 2. Read the POM before the logs

[backend/pom.xml](../backend/pom.xml) describes the artifact `com.foundry:backend:0.0.1-SNAPSHOT`. The group identifies the project namespace, the artifact identifies the module and the version identifies a development build. Several commits can produce the same snapshot filename. Use the commit ID and CI run to identify the source of a build.

The Spring Boot 4.2.1 parent supplies versions for managed dependencies and plugins. Maven resolves dependencies for compilation, testing and runtime. Plugins perform work, such as compiling code, executing tests and repackaging the JAR.

Generate the dependency tree after verification. The `clean` phase deletes the previous `target` folder, including reports.

```powershell
.\mvnw.cmd dependency:tree "-DoutputFile=target/dependency-tree.txt"
Get-Content .\target\dependency-tree.txt -TotalCount 12
Select-String -Path .\target\dependency-tree.txt -Pattern 'hibernate-core|mariadb-java-client|junit-jupiter:jar|h2:jar'
```

| What to find | What it means in Foundry |
|---|---|
| `spring-boot-starter-data-jpa` | The backend declares this dependency directly. Follow its indented entries to find Hibernate, a transitive dependency. |
| `mariadb-java-client` | The runtime driver lets the application talk to MariaDB. |
| `junit-jupiter` | The test starter brings in JUnit to run tests. |
| `h2` | A test-only dependency lets the local suite exercise a fresh schema without application credentials. |

## 3. Follow the phases in order

In the table, each command assumes you are still inside `backend`. Pick the last phase you need. The full build runs the earlier phases automatically.

| PowerShell command | What it proves |
|---|---|
| `.\mvnw.cmd compile` | Java sources compile. |
| `.\mvnw.cmd test` | Surefire runs calculator, service, entity and Spring MVC slice tests. |
| `.\mvnw.cmd package` | Spring Boot repackages the compiled code and runtime dependencies into an executable JAR. |
| `.\mvnw.cmd clean verify` | A fresh build also runs Failsafe integration tests and checks their results. |

An MVC slice exercises a controller with selected Spring components and mocked collaborators. A full application test starts the Spring context and uses a database. Names matter here. [SecurityIntegrationTest](../backend/src/test/java/com/foundry/backend/controller/SecurityIntegrationTest.java) uses `@WebMvcTest` and runs with Surefire. Classes ending in `IT` run with Failsafe.

Try a focused test while working on one issue.

```powershell
.\mvnw.cmd "-Dtest=WasteAdjustedMaterialCostCalculatorTest" test
```

The [calculator test](../backend/src/test/java/com/foundry/backend/calculator/WasteAdjustedMaterialCostCalculatorTest.java) checks 250 grams at $24 per kilogram. That is $6.00 of material and $6.60 with a 10 percent waste allowance. It needs no database.

## 4. Investigate a failed verification

The [initial migration](../backend/src/main/resources/db/migration/V1__initial_schema.sql) seeds the 13-inch size at $100.00. [FoundryPersistenceIT](../backend/src/test/java/com/foundry/backend/repository/FoundryPersistenceIT.java) looks up the record through Spring Data JPA and checks its price.

In a disposable copy, changing this price to $101.00 let the earlier tests pass and produced a JAR. Verification still failed. The failed assertion was `shouldLoadSeededSizesAndPrices`. Start there when investigating the failure. Check the source of the price and the requirement before changing the test. Preserve applied Flyway migrations and use a new versioned migration for intended database changes.

```powershell
Get-ChildItem .\target\*.jar
Get-Content .\target\failsafe-reports\com.foundry.backend.repository.FoundryPersistenceIT.txt
Get-Content .\target\failsafe-reports\com.foundry.backend.BackendApplicationIT.txt
```

The [HTTP checks](../backend/src/test/java/com/foundry/backend/BackendApplicationIT.java) start a server on a temporary local port. Health must return HTTP 200 with the top-level status `UP`. The dashboard must return HTTP 401 to a client without a session. The expected status depends on who is asking for which resource.

Local integration tests use H2 in MariaDB compatibility mode. The [GitHub Actions workflow](../.github/workflows/ci.yml) supplies `FOUNDRY_TEST_DB_URL` and credentials for an isolated MariaDB 12 service. A successful H2 run is useful feedback. MariaDB CI checks the actual engine's SQL behavior.

## 5. Inspect the package and decide whether to release

```powershell
jar tf .\target\backend-0.0.1-SNAPSHOT.jar |
    Select-String 'BackendApplication.class|V1__initial_schema|mariadb-java-client|h2-|junit-jupiter'
```

Look for application classes and the migration under `BOOT-INF/classes/` and the MariaDB driver under `BOOT-INF/lib/`. H2 and JUnit should be absent. The file ending in `.jar.original` is the archive from before Spring Boot repackaged it.

To run the packaged API, first set up [MariaDB and the environment variables](../README.md#run-the-application-locally). Starting the application applies pending migrations. Use a development database. Run this from `backend/`.

```powershell
java -jar .\target\backend-0.0.1-SNAPSHOT.jar
```

In a second terminal, run `curl.exe -i http://localhost:8080/actuator/health`. Stop the server with Ctrl+C. The frontend remains a separate Angular build.

**Decision.** A JAR from a failed verification stays out of the release. Maven's `install` puts an artifact in the local Maven repository. `deploy` publishes to a configured artifact repository. Starting an application is a separate operation. Foundry currently runs checks in GitHub Actions. Its workflow has no publishing or deployment step.

**Next lesson.** Trace a pull request through the backend and frontend jobs. Compare those steps with how a Jenkins agent would run the Maven Wrapper and collect the same XML reports.

Read more in the [Maven lifecycle guide](https://maven.apache.org/guides/introduction/introduction-to-the-lifecycle.html), the [Failsafe guide](https://maven.apache.org/surefire/maven-failsafe-plugin/) and [Spring Boot's packaging guide](https://docs.spring.io/spring-boot/maven-plugin/packaging.html).
