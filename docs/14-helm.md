# Chapter 14 · Helm releases in Foundry

**The ticket** — Give the web tier three replicas for a traffic rehearsal. Use the current application images, preserve the database, then restore the original replica count. Someone looking at Kubernetes afterward sees only one Deployment revision. Can you prove the rehearsal happened?

## 1. Inspect the live release

Use PowerShell 7.3 or newer at the Foundry repository root. The lab uses the [Chapter 13 kind cluster](13-kubernetes.md) and its local images. The namespace `foundry-helm` keeps the new resources separate from `foundry`. The database, volume and credentials are independent. If you are on a fresh checkout or have paused the cluster, see section 6 first.

```powershell
. .\helm\Use-Lab.ps1
& $helm history shop @h
kubectl @shop get deployment,statefulset,pvc
kubectl @shop rollout history deployment/shop-web
```

The first line starts with **a dot and a space**. It loads [Use-Lab.ps1](../helm/Use-Lab.ps1) into your current shell. `& $helm` runs the local Helm executable. `@h` and `@shop` supply the cluster, context and namespace flags for Helm and kubectl respectively. The tools spell those flags differently. The script leaves your default context alone.

Here is the result of the first exercise on this PC.

| Helm revision | Action | Ready web replicas | Image | Smoke test |
|---|---|---:|---|---|
| 1 | Install | 1 | `foundry-web:ch13` | Passed |
| 2 | Upgrade with rehearsal values | 3 | `foundry-web:ch13` | Passed |
| 3 | Roll back to revision 1 | 1 | `foundry-web:ch13` | Passed |

The web Deployment had **one Kubernetes revision** throughout. Changing the replica count scaled the existing ReplicaSet. A change to the Pod template, such as selecting a new image, would trigger a rollout. Helm recorded each release operation, so its history shows three revisions. The API and database kept their Pod UIDs, and the original migration timestamp, five product sizes and five finishes all survived.

## 2. Read a chart from input to output

A **chart** is a directory or packaged archive of templates, default settings and metadata. A **release** is a named installation of a chart in a Kubernetes namespace. A **revision** records one version of that release. Helm renders the templates and asks the Kubernetes API to apply the resulting objects. Kubernetes controllers continue managing the Pods.

| File | Read it to answer |
|---|---|
| [Chart.yaml](../helm/foundry/Chart.yaml) | Which chart version and app version does this package describe? |
| [values.yaml](../helm/foundry/values.yaml) | Which images and replica count are the defaults? |
| [values-rehearsal.yaml](../helm/values-rehearsal.yaml) | What is different for the rehearsal? |
| [values.schema.json](../helm/foundry/values.schema.json) | What catches a misspelled key or zero replicas before a change? |
| [web.yaml](../helm/foundry/templates/web.yaml) | How do those inputs become a Service and Deployment? |
| [proxy.yaml](../helm/foundry/templates/proxy.yaml) | How does Nginx know which API Service to contact? |
| [api.yaml](../helm/foundry/templates/api.yaml) and [db.yaml](../helm/foundry/templates/db.yaml) | How do the probes, DNS names and database credentials fit together? |

The following small excerpt shows two template expressions.

```yaml
metadata:
  name: {{ .Release.Name }}-web
spec:
  replicas: {{ .Values.web.replicas }}
```

For release `shop`, the name becomes `shop-web`. Helm reads one replica from the defaults. The rehearsal file overrides only that count. All other values, including the application images, retain their defaults.

A chart version, an application version and a revision serve different purposes. The original rehearsal used chart `0.1.0`, informational `appVersion` `0.0.1-SNAPSHOT` and image tag `ch13`. Chapter 15 introduces chart `0.2.0` with optional monitoring. Editing `appVersion` alone would leave the image unchanged because these templates read the image from values.

## 3. Preview changes without deploying

Run these commands after section 1. `helm lint` checks the chart. `helm template` prints the resulting YAML locally. Look at the name, replica count and image.

```powershell
& $helm lint $chart --strict -f .\helm\values-rehearsal.yaml
& $helm template shop $chart --show-only templates/web.yaml |
    Select-String 'name: shop-web|replicas:|image:'
& $helm template shop $chart -f .\helm\values-rehearsal.yaml --show-only templates/web.yaml |
    Select-String 'name: shop-web|replicas:|image:'
```

Now predict the output before running the next command.

```powershell
& $helm template demo $chart -f .\helm\values-rehearsal.yaml --set web.replicas=2 --show-only templates/web.yaml |
    Select-String 'name: demo-web|replicas:|image:'
```

Expect `demo-web`, **2** replicas and the same image. For this key, the chart default is 1, the file supplies 3 and the command line supplies 2. When several `-f` files set the same key, the last file wins. A checked-in override makes team settings easy to review. A one-off flag is useful for testing a hypothesis.

To see a validation failure, run `& $helm lint $chart --set web.replicas=0`. This chart's schema requires at least one web replica. The command should exit with an error and leave the cluster unchanged.

## 4. Compare desired settings with live state

```powershell
& $helm get values shop @h --all
kubectl @shop get deployment shop-web
kubectl @shop get endpointslices -l kubernetes.io/service-name=shop-web
& $helm test shop @h --logs
```

Helm shows the release's saved configuration. Kubernetes shows what is running. The [test Pod](../helm/foundry/templates/tests/smoke.yaml) makes requests through the web Service, checks that Angular serves its entry page, then expects HTTP 401 on an anonymous dashboard request. A response of 200 on the protected route fails this test. The hook runs when you invoke `helm test`. An upgrade with `--wait` checks readiness separately.

In the first lab run, we also forwarded the web port and verified an authenticated login, dashboard read, product catalog read and logout. These authenticated checks are separate from the hook.

## 5. Repeat the upgrade and rollback

The original rehearsal is complete. This optional exercise adds revisions to your local `shop` release. Start with the default one-replica configuration. Save the current revision so you can restore the right one, even after multiple rehearsals.

```powershell
$before = (& $helm status shop @h -o json | ConvertFrom-Json).version
& $helm upgrade shop $chart @h -f .\helm\values-rehearsal.yaml --reset-then-reuse-values --wait --timeout 2m --rollback-on-failure
kubectl @shop get deployment shop-web
& $helm test shop @h --logs
& $helm history shop @h
```

The `--reset-then-reuse-values` flag starts with the current chart defaults, reapplies the release’s saved settings (including Chapter 15 monitoring if enabled), then applies the rehearsal file. Look for `3/3` ready. If the upgrade fails, inspect history before taking further action. Helm 4's `--rollback-on-failure` applies to the upgrade itself. A later failed `helm test` requires a separate recovery decision.

After a successful upgrade, restore the saved revision in the same PowerShell window.

```powershell
& $helm rollback shop $before @h --wait --timeout 2m
& $helm test shop @h --logs
& $helm history shop @h
kubectl @shop get deployment shop-web
```

Check for a new revision and `1/1` ready. Rollback restores a release configuration. Database records, schema migrations and the independently managed credentials stay in place. Check migration compatibility before rolling an application back at work.

## 6. Open or resume the lab

For a new checkout, follow [Chapter 13 setup](13-kubernetes.md#6-start-or-resume-the-lab) first. If you stopped the kind node, run `.\k8s\Start-Lab.ps1` to resume it. Then use this command from the project root.

```powershell
.\helm\Start-Lab.ps1 -Open
```

The [launcher](../helm/Start-Lab.ps1) verifies Helm 4.3.3 for Windows x64 under `%LOCALAPPDATA%\FoundryLab`, prepares the namespace and credentials, and installs `shop` if missing. Running it again checks the existing release without changing the replica count or creating another revision. Omit `-Open` to run only the checks.

Once forwarding starts, open [the local Helm login page](http://127.0.0.1:14400/login). Use `admin` with `ADMIN_PASSWORD` in the Git-ignored `helm/.env`. Keep the terminal open. Ctrl+C ends forwarding while the release stays running. If the forwarded Pod disappears during a rollout, start forwarding again.

The launcher creates a Kubernetes Secret called `shop-credentials` from the local file. Helm records a reference to that Secret. The chart directory and its packaged archive contain no lab passwords. Protect the local file and the cluster. Changing the file alone does not update an existing Secret or database password.

**Checkpoint** — In the original rehearsal, Helm reports revision 3, Kubernetes reports one web Deployment revision and the chart still reads `0.1.0`. Why can all three be correct? Which command would show whether revision 2 used a different image?

**[Next chapter](15-monitoring.md)** — Monitor Foundry with Spring Boot Actuator, Prometheus and Grafana. Start with a question a green readiness check cannot answer. How long are users waiting for the dashboard?

See the official Helm guides to [charts](https://helm.sh/docs/topics/charts/), [values](https://helm.sh/docs/chart_template_guide/values_files/), [upgrades](https://helm.sh/docs/helm/helm_upgrade/), [chart tests](https://helm.sh/docs/topics/chart_tests/) and [rollbacks](https://helm.sh/docs/helm/helm_rollback/).
