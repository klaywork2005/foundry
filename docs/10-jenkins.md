# Chapter 10 · How Foundry checks a pull request

**The ticket** — A packing slip should show the customer on the selected order. You fixed the Angular template and want to merge it. Maven is green. Is the change ready?

## 1. Identify the revision and the trigger

Start with [Foundry CI](../.github/workflows/ci.yml). Under `on`, the workflow listens for pull requests targeting `main` and pushes to `main`. Pushing to a feature branch with no open pull request does not trigger this workflow. Opening a pull request against `main` does. A later merge normally causes a second run for the push to `main`.

A run checks a particular revision. GitHub Actions normally tests the proposed merge for a mergeable pull request. Locally, `git status -sb` shows pending changes and `git log -1 --oneline` identifies your current commit. Check the revision on the run before relying on a green result. A local edit is invisible to remote CI until you commit and push it.

## 2. Follow the two jobs

```text
Pull request targeting main
  ├─ Backend  → JDK 27 + MariaDB 12 → Maven clean verify → Docker image and smoke test
  └─ Frontend → Node 26 → npm ci → Angular tests → production bundle
```

Neither job depends on the other. Separate runners can work in parallel. Inside each job, steps run in order. The `working-directory` for shell commands is `backend` or `frontend`, which explains why the workflow can call `./mvnw` without first changing directories.

The backend job starts a temporary MariaDB service and waits for its health check. The test URL directs Spring to that service. The database and credentials in this workflow belong to the disposable CI environment. The frontend job uses `npm ci` to install the versions recorded in the lockfile. Dependency caches save time on subsequent runs. A cache hit says nothing about whether this revision passed its tests.

[Chapter 11](11-docker.md) adds the image build and smoke test to GitHub Actions. The Jenkins example below still ends with archived build outputs.

## 3. Translate the workflow into Jenkins

Open the [Jenkinsfile](../Jenkinsfile) alongside the workflow. Foundry uses GitHub Actions today. This file is a second implementation for a Jenkins Pipeline from SCM or a Multibranch Pipeline job.

| GitHub Actions | Jenkins | Meaning in Foundry |
|---|---|---|
| Workflow run | Build | One attempt to check a revision |
| Runner | Agent | The machine that launches Maven and npm |
| Independent jobs | Branches inside `parallel` | Backend and frontend can run together |
| `working-directory` | `dir('backend')` or `dir('frontend')` | Where the command looks for files |
| `run` | `sh` | Run a command and check its exit code |
| Service container | Test environment supplied by the agent | GitHub Actions provides MariaDB. This Jenkins example defaults to H2. |

The **controller** schedules work and records the build. The **agent** provides a workspace, a directory holding the checkout. This example uses one clean Linux workspace with separate subdirectories for the two branches. Jenkins checks out the source automatically when using the Declarative Pipeline from SCM.

A Jenkins administrator would configure a Git-backed job using the root `Jenkinsfile`, a clean agent labeled `linux` with JDK 27 and Node 26, and the Pipeline, Git and JUnit plugins. Jenkins itself can run on a separate supported JVM. GitHub webhook or branch indexing settings determine when that job starts. The `on` block in the GitHub workflow has no effect on Jenkins.

Use an isolated test database for a Jenkins MariaDB run. Supply `FOUNDRY_TEST_DB_URL` and scope the database credentials to the trusted backend job. Keep production credentials out of pull request builds. Without an override Jenkins uses the test-only H2 database. The GitHub MariaDB job remains the check for engine-specific behavior.

## 4. Read a failure like an engineer

In a disposable copy, replacing the customer binding on [the packing slip](../frontend/src/app/features/orders/packing-slip/packing-slip.html) with a fixed name produced this sequence.

```text
npm ci                   passed
npm run test:ci          37 passed, 1 failed, exit 1
npm run build            skipped
Archive verified build   skipped
```

The test result and exit code came from an actual local test run. The skipped steps are what the Jenkinsfile prescribes. The failing test was [the route-change test in app.spec.ts](../frontend/src/app/app.spec.ts). It expected the customer selected by the URL. A functioning pricing API cannot prove that the printed slip has the right name.

The important distinction is between **evidence** and **deliverables**. The `post { always { ... } }` blocks ask Jenkins to collect JUnit XML even when a test fails. An early installation error may produce no report, so look in the console first. The archive stage is reserved for successful checks. The JAR and browser assets are build outputs. Neither pipeline deploys them or approves a release.

## 5. Inspect the evidence yourself

From PowerShell in the repository root, in a checkout with frontend dependencies installed, run the backend and frontend blocks separately. For a new checkout, run `npm.cmd ci` inside `frontend` first. It replaces the installed packages in that directory.

```powershell
Push-Location .\backend
try {
    .\mvnw.cmd --batch-mode --no-transfer-progress clean verify
    if ($LASTEXITCODE -ne 0) { throw "Backend verification failed" }
} finally { Pop-Location }
```

```powershell
Push-Location .\frontend
try {
    npm.cmd run test:ci
    if ($LASTEXITCODE -ne 0) { throw "Frontend tests failed" }
    npm.cmd run build
    if ($LASTEXITCODE -ne 0) { throw "Frontend build failed" }
} finally { Pop-Location }
```

The normal Angular test command remains available for interactive development. The CI variant also writes a JUnit-format XML file, which Jenkins can read even though the tests are TypeScript. Inspect the reports from the latest run.

```powershell
Get-ChildItem .\backend\target\surefire-reports\TEST-*.xml,
              .\backend\target\failsafe-reports\TEST-*.xml |
    ForEach-Object {
        $suite = ([xml](Get-Content -LiteralPath $_.FullName -Raw)).testsuite
        $suite | Select-Object name, tests, failures, errors
    }

$web = [xml](Get-Content .\frontend\test-results\junit.xml -Raw)
$web.testsuites | Select-Object tests, failures, errors
$web.SelectNodes('//testcase[failure or error]') | Select-Object classname, name
```

The final command is silent when no frontend tests failed. A successful build should also produce a Spring Boot JAR in `backend/target` and `frontend/dist/frontend/browser/index.html`. Check timestamps and the current run's exit codes before trusting files left by an earlier build.

## Checkpoint

**The backend passed, the frontend failed, and a JAR exists. What can you conclude?** You have evidence about the backend. The revision failed the combined checks. Open the frontend log, identify the first failed step and inspect its report before deciding what to change. Require both checks in repository rules if you want GitHub to enforce that merge policy.

Next, [package the verified Spring Boot application in a Docker image](11-docker.md). Compare the [Jenkins pipeline syntax](https://www.jenkins.io/doc/book/pipeline/syntax/), [JUnit reporting step](https://www.jenkins.io/doc/pipeline/steps/junit/) and [GitHub workflow syntax](https://docs.github.com/en/actions/reference/workflows-and-actions/workflow-syntax) as you read the two files.
