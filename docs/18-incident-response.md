# Chapter 18 · Production troubleshooting and incident response

**Two tickets arrive.** On the first, a deployment stalls while users can still sign in. On the second, every Pod reports ready but the browser cannot start a session. Which incident has confirmed user impact? Which change would you reverse?

Union Pacific's [Associate Project Engineer posting in Omaha](https://up.jobs/job/Omaha-Associate-Project-Engineer-NE-68000/1455223300/) mentions support tickets, troubleshooting, Kubernetes and Helm. This drill practices those skills in Foundry. At work, follow your team's incident procedures and access rules.

## 1. Run the drill

Use PowerShell 7.3+ from the Foundry root with Docker Desktop and the [Chapter 13 cluster](13-kubernetes.md#6-start-or-resume-the-lab) running. The script uses the [Chapter 14 Helm installation](14-helm.md#6-open-or-resume-the-lab) and the local `ch13` images.

```powershell
.\incidents\Invoke-IncidentLab.ps1 -Interactive
```

The [launcher](../incidents/Invoke-IncidentLab.ps1) pauses twice. At the first pause, open another PowerShell terminal in the repository root and copy the three setup lines the script prints. They select your specific temporary namespace. Keep that second terminal for both investigations. Press Enter in the first terminal when you have a diagnosis. Omit `-Interactive` for an automatic demonstration.

The launcher renders the existing Helm chart into plain Kubernetes objects in a new `foundry-drill-…` namespace. It uses fresh credentials, a temporary MariaDB volume and internal Services. The normal `shop` and `events` releases remain independent. The usual browser URL and Chapter 15 dashboard point at `shop`, so use the drill's own HTTP checks, events and logs for evidence.

The launcher verifies the namespace UID and run label before removing it in a cleanup block. A forced process termination can interrupt cleanup. If that happens, inspect `kubectl @shop get namespaces -l foundry-drill` after loading `. .\helm\Use-Lab.ps1`. Confirm ownership before taking any cleanup action.

## 2. Establish impact first

Start by reproducing one specific user action. Write down the environment, time, request path and result. Ask when it last worked and what changed. Compare a working path against a failing one. This gives you a way to test each explanation and a baseline for recovery.

```text
Browser ──► web Service ──► Nginx ──► API Service ──► Spring Boot ──► MariaDB
                               │
                               └──► Angular files for /login
```

| Baseline check | Expected result | Evidence |
|---|---:|---|
| GET `/login` | 200 | Nginx can return the page |
| GET `/api/auth/csrf` | 200 | The proxy reaches the endpoint that supplies the browser's anti-forgery token |
| Anonymous GET `/api/dashboard/summary` | 401 | The protected route rejects an anonymous request |
| Sign in, read dashboard, sign out | 200, 200, 204 | A fresh session can complete the tested workflow |

The [session probe](../incidents/check-session.sh) executes that workflow through Nginx from inside the lab. It discards the session cookie after the check. It does not execute Angular in a browser. An incident involving a rendering error would still need browser inspection.

## 3. First pause · Deployment stalled

**Symptom** — One new API Pod shows `0/1 Running`. A new sign-in succeeds. Before proceeding, predict which Pod served that request.

Run these read-only commands in the second terminal after copying the setup lines.

```powershell
kubectl @drill get rs -l app=drill-api
kubectl @drill get pods -l app=drill-api -o 'custom-columns=NAME:.metadata.name,READY:.status.containerStatuses[0].ready,PROBE:.spec.containers[0].readinessProbe.httpGet.path'
kubectl @drill get events --field-selector reason=Unhealthy --sort-by=.lastTimestamp
kubectl @drill get endpointslices -l kubernetes.io/service-name=drill-api -o 'custom-columns=POD:.endpoints[*].targetRef.name,READY:.endpoints[*].conditions.ready'
kubectl @drill rollout history deployment/drill-api
```

A **ReplicaSet** keeps a particular Pod template running. An **EndpointSlice** lists the network destinations behind a Service and their readiness conditions. Match the Pod names in those two views. A Pod can be present in the slice with `ready=false`.

| Evidence from this PC | Old API revision | New API revision |
|---|---|---|
| Process | Running | Running |
| Ready | 1/1 | 0/1 |
| Readiness path | `/actuator/health/readiness` | `/api/dashboard/summary` |
| Receives ordinary Service traffic | Yes | No |

The warning that mattered was `Readiness probe failed: HTTP probe failed with statuscode: 401`. Early startup events also mentioned transient connection failures. Check the Pod identity, failed probe type, timestamp and current condition before treating an old warning as the cause.

**Diagnosis** — The [bad readiness change](../incidents/bad-readiness.yaml) directs an anonymous Kubernetes probe to a protected API route. Spring correctly rejects it. The process is running, but Kubernetes keeps the new Pod out of ordinary traffic. The old Pod still handles requests. A failed readiness probe alone does not restart the container. See [Kubernetes probe behavior](https://kubernetes.io/docs/concepts/configuration/liveness-readiness-startup-probes/).

**Recovery** — Press Enter in terminal one. The drill rolls the API Deployment back to the revision it recorded before the change. It checks the restored path, the rollout and the application workflow. Keep the dashboard protected. Changing authentication to make a probe pass would weaken the application.

For an actual Helm-managed release, coordinate with the owner and use its release workflow. The drill uses a Kubernetes [Deployment rollback](https://kubernetes.io/docs/concepts/workloads/controllers/deployment/#rolling-back-a-deployment) because its manifests were only rendered by Helm. A Deployment rollback restores the Pod template. Database migrations, Service changes and unrelated configuration have separate lifecycles.

## 4. Second pause · Login opens but the API fails

**Symptom** — All three Pods report `1/1`. The login page returns 200. Fetching the CSRF token through Nginx returns 502. A user can see the form while the sign-in flow is broken.

Run these commands at the second pause. The last block deliberately allows a connection failure so that it can still check the remaining path.

```powershell
kubectl @drill get pods
kubectl @drill get service drill-api -o 'custom-columns=PORT:.spec.ports[0].port,TARGET:.spec.ports[0].targetPort'
kubectl @drill get endpointslices -l kubernetes.io/service-name=drill-api
kubectl @drill logs deployment/drill-web -c nginx --tail=500 |
    Select-String 'connect\(\) failed| 502 ' | Select-Object -Last 3
& {
    $PSNativeCommandUseErrorActionPreference = $false
    foreach ($base in 'http://drill-web','http://drill-api:8080','http://127.0.0.1:8080') {
        $code = kubectl @drill exec deployment/drill-api -c api -- curl -s --max-time 5 -o /dev/null -w '%{http_code}' "$base/api/auth/csrf"
        "$base -> HTTP $code (exit $LASTEXITCODE)"
    }
}
```

The curl command runs **inside the API Pod**. Its `127.0.0.1` refers to that Pod. Compare the same endpoint over three routes.

| Route | Observed | What it tells you |
|---|---|---|
| Through `drill-web` | HTTP 502 | Nginx received the request and failed to reach its upstream |
| Through `drill-api:8080` | curl exit 7, displayed as 000 | Connection failed before any HTTP response. 000 is a curl placeholder. |
| Directly to `127.0.0.1:8080` | HTTP 200 | The API handler works on the listening port |

Nginx logged `connect() failed (111: Connection refused) while connecting to upstream`. The Service accepted requests on port 8080, but its [changed targetPort](../incidents/bad-route.yaml) aimed at port **18080** on the Pod. The EndpointSlice confirmed that destination. The actual application listened on **8080**. Both readiness probes still checked their own containers successfully.

**Recovery** — Press Enter. The script corrects the Service target port using the value captured before the fault. The API Pod stays in place. Rolling the Deployment back would leave the bad route intact. See [Kubernetes Service debugging](https://kubernetes.io/docs/tasks/debug/debug-application/debug-service/).

**Monitoring connection** — During this failure, the API could report zero 5xx responses because Nginx generated the 502 before Spring saw the request. Pair backend metrics with proxy error rates or a synthetic check that exercises the complete user route.

## 5. Make and communicate a decision

| Situation | First decision |
|---|---|
| A recent Pod template change blocks the candidate while the old version serves | Halt further rollout. Compare revisions and consider a compatible rollback. |
| Service routing is wrong and the API answers directly | Correct the verified route, then repeat the failing request. |
| Several services fail at once | Check shared dependencies and scope before changing individual workloads. |
| Evidence is incomplete, customer impact is growing or the change exceeds your authority | Escalate early with the time, scope, observations and current hypothesis. |

A useful status update separates confirmed evidence from the proposed action. Here is what you could send to the incident lead in the second case.

> Sign-in requests in the drill environment are failing at the token step. The page loads, but Nginx returns 502. The API responds directly on 8080. The Service forwards to 18080. I recommend restoring the previous target port and checking a fresh session. I’ll update you after verification.

A recovery update should say what you tested.

> The Service target is back on 8080. A fresh sign-in and dashboard read both returned 200, and logout returned 204. Anonymous dashboard requests still return 401. The original API Pod stayed available.

At work, record actions and timestamps in a shared timeline, agree who is coordinating changes and report the next update time. Follow the team's escalation process. An intern can gather evidence and propose a fix while the incident lead coordinates production changes. See [Google SRE on managing incidents](https://sre.google/sre-book/managing-incidents/).

## 6. Prevent recurrence

A short [blameless incident review](https://sre.google/sre-book/postmortem-culture/) explains how the change passed existing checks and assigns follow-up work.

| Gap | Proposed follow-up | How to prove it works |
|---|---|---|
| Healthy old Pods masked a failed candidate | Require both rollout completion and a request through the Service | The bad readiness patch must fail the release check even when the old Pod responds |
| Static page checks missed the proxy outage | Add a proxy-to-API smoke check and monitor gateway failures | A wrong target port must cause the release check to fail |
| Manual diagnosis relied on knowing the ports | Compare the rendered Service target with the named container port in a chart test | A mismatched port fails before deployment |

These are proposed production improvements. The drill uses its own checks and leaves the existing release pipeline unchanged.

**Checkpoint** — The next deployment shows every Pod ready, the login page returns 200, the API has no recorded 5xx responses, and users see 502. Which logs should you inspect first? What two requests would distinguish a broken Service from a broken API? What evidence would justify declaring recovery?

**Capstone preview** — Take a small Foundry change from a ticket through a test, a pull request review, a deployment rehearsal and a recovery decision.
