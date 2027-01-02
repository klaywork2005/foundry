# Chapter 15 · Monitoring and observability in Foundry

**The ticket** — All five Pods are ready. The sign-in alert fired. The test client says it made seven anonymous requests, but the server counted nine. Should you roll back the release?

A readiness probe tests a narrow path. In Foundry it checks that Spring can accept traffic and reach MariaDB. It never signs in or times a dashboard query. To investigate the ticket, follow a real request and compare two independent sources of evidence.

## 1. Watch the alert happen

The local `shop` release already has monitoring on this PC. Use PowerShell 7.3+ from the repository root. If the cluster is stopped or this is a new checkout, see section 7.

**Terminal one** opens two loopback connections. Leave it running. Skip this command if these ports are already forwarded by the lab.

```powershell
.\monitoring\Open-Lab.ps1
```

Open [Grafana’s Foundry dashboard](http://127.0.0.1:14500/d/foundry-api) and [Prometheus alerts](http://127.0.0.1:14501/alerts). Grafana uses `admin` and the value of `GRAFANA_PASSWORD` in your private `monitoring/.env`. Prometheus requires no login in this local lab. Keep both ports on loopback. Select the last 15 minutes in Grafana.

**Terminal two** creates a fresh Foundry session through Nginx. It reads the dashboard 31 times while signed in and seven times without a session, then signs out. It leaves orders and inventory untouched.

```powershell
.\monitoring\Send-Traffic.ps1
```

1. Watch **Scrape health**. A value of 1 means the last metrics collection succeeded.
2. Look for successful reads, a separate line for 401 responses and a flat 5xx line. Initially the latency panels may say “No data”. A rate needs samples, and latency needs requests.
3. Watch `FoundryLabUnauthorized` move from inactive to pending to firing. After the requests age out of the one-minute window, it clears. Check **Alert history** if you missed it.
4. Press Ctrl+C in terminal one when done. This closes the connections and leaves the release running.

[Open-Lab.ps1](../monitoring/Open-Lab.ps1) also accepts `-Minutes 15` for a timed session. [Send-Traffic.ps1](../monitoring/Send-Traffic.ps1) opens a separate temporary port to the web Service, so the Chapter 14 browser session is optional.

## 2. Where the numbers come from

```text
Client ──► shop-web (Nginx) ──► shop-api (Spring Boot) ──► MariaDB
                 │                     │
            access log            Micrometer records request timings
                                       │
                           Actuator /actuator/prometheus
                                       ▲
                      Prometheus requests metrics every 5s
                                       ▲
                           Grafana queries Prometheus
```

Spring Boot instruments HTTP requests through [Micrometer](https://docs.spring.io/spring-boot/reference/actuator/metrics.html). The [monitoring profile](../backend/src/main/resources/application-monitoring.properties) adds a Prometheus endpoint and timing buckets. A [dedicated security filter](../backend/src/main/java/com/foundry/backend/config/MetricsSecurityConfig.java) authenticates the scraper separately. The [integration tests](../backend/src/test/java/com/foundry/backend/MetricsIT.java) verify both directions of that separation. The web proxy exposes only application paths to the browser.

Prometheus stores timestamped samples grouped by labels. Grafana runs queries against those samples. The [Helm configuration](../helm/foundry/templates/monitoring-config.yaml) provisions the data source, [dashboard](../helm/foundry/monitoring/dashboard.json) and rules so a new installation can recreate them. See [Grafana provisioning](https://grafana.com/docs/grafana/latest/administration/provisioning/).

| Signal | Question | Foundry example |
|---|---|---|
| Metric | How often, how slow, how much? | Number of 401 responses over time |
| Log | What happened on one request? | Nginx records the route, status and client type |
| Trace | Which step consumed the time? | A trace could separate time in Spring from a slow SQL call |

This lab collects metrics and uses existing container logs. Distributed tracing would require additional instrumentation and a trace backend. See [OpenTelemetry signals](https://opentelemetry.io/docs/concepts/signals/).

## 3. Solve the nine-versus-seven puzzle

In the [Prometheus query page](http://127.0.0.1:14501/query), switch to table view and execute this PromQL expression.

```promql
sum by (uri, status) (
  http_server_requests_seconds_count{job="foundry",status="401"}
)
```

On our first run it returned **9** with `uri="UNKNOWN"`. Spring Security rejected the calls before the dashboard handler was selected. Filtering on the dashboard route would have hidden these requests. This counter covers the API process lifetime and resets on restart. Replaying the lab changes it.

Now group the Nginx access log by client and status. Use the same time range as your experiment.

```powershell
. .\helm\Use-Lab.ps1
kubectl @shop logs deployment/shop-web -c nginx --since=10m |
    Select-String 'GET /api/dashboard/summary' |
    ForEach-Object {
        if ($_.Line -match 'HTTP/[0-9.]+" (\d{3}) ') {
            $client = if ($_.Line -like '*curl/*') { 'curl' }
                      elseif ($_.Line -like '*PowerShell*') { 'PowerShell' }
                      else { 'other' }
            "$client $($Matches[1])"
        }
    } | Group-Object | Format-Table Name,Count
```

| Client | Status | Count in the original run | Explanation |
|---|---:|---:|---|
| PowerShell | 200 | 31 | Authenticated dashboard reads |
| PowerShell | 401 | 7 | Deliberate anonymous reads |
| curl | 401 | 2 | Helm [smoke checks](../helm/foundry/templates/tests/smoke.yaml) on revisions 4 and 5 |

**Decision** — Keep the release. All 31 authenticated reads succeeded. Both Helm tests required 401 to prove that the dashboard was protected. Correlating the client, time, test output and access log accounted for all nine. In a real incident, check whether valid sessions are failing before dismissing a spike. A 401 spike immediately after a deployment could reveal lost sessions, a cookie change or a login problem.

## 4. Read the dashboard like an engineer

A **counter** accumulates events. A **gauge** is a current value, such as JVM heap bytes. A **histogram** counts observations in cumulative buckets. A response taking 8 ms increments the 10 ms bucket and every larger bucket. Never add those buckets together to count requests.

| Look at | How to interpret it |
|---|---|
| Traffic | Requests per second. Separate business requests from probes and scrapes. |
| Errors | Check absolute failures and their share of total traffic. Distinguish 401, 403 and 5xx. Spring cannot count a 502 generated by Nginx before a request reaches Spring. |
| Latency | Compare the mean with p95. A small number of slow requests can disappear into the average. Server time excludes browser rendering and much of the network. |
| Resource pressure | Compare process CPU and used JVM heap with a baseline. For suspected saturation, check CPU limits, garbage collection, and connection pool queues. Heap is only part of container memory. |

Try the dashboard throughput query. `[2m]` selects the last two minutes, `rate` estimates the per-second increase while accounting for resets, and `sum` combines the matching series. Apply `rate` to each counter before summing. See [Prometheus query functions](https://prometheus.io/docs/prometheus/latest/querying/functions/).

```promql
sum(rate(http_server_requests_seconds_count{
  job="foundry",uri="/api/dashboard/summary",status="200"
}[2m]))
```

For the estimated 95th percentile, preserve `le`, the label holding each bucket's upper bound in seconds.

```promql
histogram_quantile(0.95,
  sum by (le) (rate(http_server_requests_seconds_bucket{
    job="foundry",uri="/api/dashboard/summary",status="200"
  }[2m]))
)
```

Our raw counters showed 27 of 31 requests within 10 ms, 30 within 25 ms and all 31 within 100 ms. Shortly after the run, the two-minute mean was about **8.7 ms** and p95 was about **22 ms**. Prometheus interpolates within a bucket. That estimate is sensitive to bucket widths, scrape timing and low volume. A direct count at a configured threshold is a better way to answer “how many finished within 250 ms?” See [histograms](https://prometheus.io/docs/practices/histograms/).

## 5. Turn a measurement into an objective

- **SLI**, service level indicator, is the measured fraction. Here we divide successful dashboard reads completed in 250 ms or less by all successful dashboard reads in the same window.
- **SLO**, service level objective, is the target. For practice we chose at least 95% within 250 ms over five minutes. A real team chooses the target and window based on user needs.
- **SLA**, service level agreement, defines commitments and consequences agreed with a customer. This lab has no SLA.

The latency SLI excludes failed requests. Track availability separately or a service returning mostly errors could appear fast. With 1,000 successful reads and this objective, up to 50 may take longer than 250 ms. That allowance is the latency error budget. With zero reads the ratio is undefined. Our short run met the threshold for all 31 observations and says little about peak traffic or an entire month. See [Google’s SRE chapter on service level objectives](https://sre.google/sre-book/service-level-objectives/).

## 6. Know when to act

Prometheus evaluates [three rules](../helm/foundry/monitoring/rules.yml) every five seconds. A true condition becomes pending. It must stay true for the rule’s `for` duration to fire. A lookback window determines what data to evaluate. The hold duration determines how long the condition must persist. The lab displays alerts locally and sends no notifications. See [alerting rules](https://prometheus.io/docs/prometheus/latest/configuration/alerting_rules/).

| Rule | Trigger | First check |
|---|---|---|
| `FoundryScrapeFailed` | `up == 0` for 30 seconds | Inspect [Targets](http://127.0.0.1:14501/targets) for the specific error. Check Service endpoints and scrape credentials. |
| `FoundryDashboardSlow` | Under 95% within 250 ms, at least 20 estimated successes over five minutes, sustained for one minute | Compare deployment time, throughput, CPU, logs and database timings. |
| `FoundryLabUnauthorized` | Estimated increase of at least three 401s in one minute, sustained for ten seconds | Identify the callers. This deliberately sensitive teaching rule would be noisy in production. |

The [rule tests](../monitoring/rules.test.yml) simulate scrape failure, slow responses, low volume and a burst of 401s. Repeat them without disrupting the API. The command requires the Prometheus image and mounts just two read-only files.

```powershell
$rules = (Resolve-Path ./helm/foundry/monitoring/rules.yml).Path
$tests = (Resolve-Path ./monitoring/rules.test.yml).Path
docker run --rm --network none --entrypoint /bin/promtool `
    --mount "type=bind,source=$rules,target=/test/rules.yml,readonly" `
    --mount "type=bind,source=$tests,target=/test/rules.test.yml,readonly" `
    prom/prometheus:v3.17.0 test rules /test/rules.test.yml
```

See [Prometheus rule unit testing](https://prometheus.io/docs/prometheus/latest/configuration/unit_testing_rules/).

## 7. Install, resume or update

For a new checkout, complete [Chapter 13 setup](13-kubernetes.md#6-start-or-resume-the-lab) and install [Chapter 14](14-helm.md#6-open-or-resume-the-lab) first. To resume a stopped node, run `.\k8s\Start-Lab.ps1` with Docker Desktop running. Check the release before upgrading.

```powershell
. .\helm\Use-Lab.ps1
& $helm history shop @h
kubectl @shop get pods
```

If you already have `shop-grafana` and `shop-prometheus` ready, return to section 1. Otherwise run the [monitoring installer](../monitoring/Start-Lab.ps1).

```powershell
.\monitoring\Start-Lab.ps1
```

Each installation adds a Helm revision. It loads the local API image, creates separate credentials outside the chart, applies [monitoring values](../helm/values-monitoring.yaml), validates Prometheus configuration and runs the smoke test. Use `-Rebuild` after changing Java. The installer runs Maven verification and builds the image when missing or explicitly rebuilt. Replacing the single API Pod clears its in-memory sessions.

The default chart leaves monitoring off. This setup targets one Spring process via its Service. Multiple replicas would require scraping each Pod separately for accurate counters. Prometheus retains up to 24 hours of data with a 256 MB retention setting. Both monitoring tools use temporary Pod storage, so replacing a Pod can clear its data. The MariaDB volume is separate. Keep both `.env` files private. The internal scrape uses HTTP Basic on the local cluster. Use your team’s approved transport and access controls for a shared environment.

**Checkpoint** — Readiness stays green, successful request latency is low, and real users report failed sign-ins. Which panel would you check next? Which log tells you whether the failures came from browsers or a smoke test? Why could the latency SLI still show 100%?

**[Next chapter](16-kafka.md)** — Kafka. Follow an order event from a producer through a topic to a consumer, then investigate consumer lag and retries.
