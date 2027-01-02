# Chapter 13 · What Kubernetes replaces when Foundry fails

**The ticket** — An engineer sees a web container exit. A minute later, two web Pods are ready. Did Kubernetes restart the container, replace the Pod, or roll out new code? Find evidence before answering.

## 1. Start with the running application

The [Compose lab](12-compose.md) still uses `http://127.0.0.1:14200`. The [Kubernetes lab](http://localhost:14300/login) uses port **14300**. Sign in as `admin` using `ADMIN_PASSWORD` from the private `k8s/.env` file. This lab has its own database and credentials. Use practice data only.

Run the following in **PowerShell at the Foundry repository root**. On a fresh checkout or after stopping the node, use section 6 first.

```powershell
$config = Join-Path $env:LOCALAPPDATA 'FoundryLab/foundry.kubeconfig'
$k = @('--kubeconfig', $config, '--context', 'kind-foundry', '-n', 'foundry')
kubectl @k get nodes
kubectl @k get deployments,replicasets,statefulsets,pods
kubectl @k get services,pvc
```

`kubectl` is the Kubernetes command-line client. PowerShell expands `@k` into the arguments defined in `$k`. They choose this lab's connection file, cluster context and namespace. A **namespace** groups related objects inside a cluster. Nodes belong to the whole cluster.

### Read the result

| What to find | What it tells you |
|---|---|
| `foundry-control-plane` with status `Ready` | The lab has one Linux node running in Docker Desktop. |
| `deployment/web` with `2/2` ready | Two web replicas are ready. Check the revision separately. |
| `deployment/api` with `1/1` ready | Spring Boot runs in one JVM because Foundry holds sessions in memory. |
| `statefulset/db` and `pod/db-0` | One MariaDB instance has a stable name and storage claim. |
| `data-db-0` with status `Bound` | A PersistentVolumeClaim (PVC) has obtained storage. This single-node lab keeps it inside the kind node. |

## 2. Trace one login request

```text
Browser on localhost:14300
  → Docker forwards to port 30420 on the kind node
  → web Service sends traffic to a ready Nginx Pod on 8080
  → Nginx forwards /api/ requests to the api Service on 8080
  → Spring Boot connects to db:3306
  → MariaDB stores its files on the volume claimed by data-db-0
```

A **Pod** is the unit Kubernetes schedules. Its containers share networking, so containers in the same Pod can reach each other on localhost. A **Service** gives callers a stable address while individual Pods change. Compare the selector and Pod labels in [web.yaml](../k8s/web.yaml). Both use `app: web`.

```powershell
kubectl @k get pods -l app=web -o wide
kubectl @k get endpointslices -l kubernetes.io/service-name=web
```

Match the IPs. An **EndpointSlice** records the backends and their readiness for a Service. Nginx uses the internal address `api:8080`. The [Kubernetes Nginx configuration](../k8s/nginx.conf) resolves the API Service through cluster DNS. The Compose image's built-in resolver, `127.0.0.11`, belongs to Docker's network.

[The database Service](../k8s/db.yaml) is headless. Its `CLUSTER-IP` reads `None` because DNS returns ready database Pod addresses directly. One StatefulSet replica is intentional. Creating extra MariaDB Pods alone would give you independent databases without replication.

## 3. Find the controller responsible

Read the [web Deployment](../k8s/web.yaml) from the top down.

```text
Deployment    desired version and replica count
  ReplicaSet  keeps the requested number of Pods
    Pod       one scheduled instance
      nginx   the process inside the container
```

The **control plane** stores the desired state and coordinates the cluster. A controller compares actual and desired state and acts on differences. This is called **reconciliation**. The scheduler assigns new Pods to nodes. On each node, the **kubelet** asks the container runtime to run the assigned containers and checks their health.

Here is what happened in this lab. The shortened Pod UIDs identify the instances. Your IDs will differ.

| Action | Pod UID | Container restart count | Explanation |
|---|---|---:|---|
| Baseline | `8326813e` | 0 | One of the two web Pods |
| Gracefully quit Nginx | `8326813e` | 1 | The kubelet restarted the container in place under the Pod's restart policy. |
| Remove that web Pod | `ad8f7adf` | 0 | The ReplicaSet created a replacement Pod with a different UID. |

To investigate a real report, inspect the Pod's UID, restart count and recent events. Use the previous logs while the restarted Pod still exists.

```powershell
kubectl @k get pods -l app=web -o 'custom-columns=NAME:.metadata.name,UID:.metadata.uid,RESTARTS:.status.containerStatuses[0].restartCount'
kubectl @k get events --sort-by=.metadata.creationTimestamp
kubectl @k logs deployment/api -c api --tail=15
```

`kubectl @k logs <pod-name> --previous` reads the previous container's logs within that Pod. Substitute a real name. Deleted Pods generally require a separate log collection system.

## 4. Scale safely

Run the block after defining `$k` in section 1. The `finally` block restores the lab's two replicas even if you interrupt the exercise.

```powershell
try {
    kubectl @k scale deployment/web --replicas=3
    kubectl @k rollout status deployment/web --timeout=60s
    kubectl @k get deployment web
    kubectl @k get endpointslices -l kubernetes.io/service-name=web
} finally {
    kubectl @k scale deployment/web --replicas=2
    kubectl @k rollout status deployment/web --timeout=60s
}
```

In the exercise, three web Pods became ready and the web Service listed three endpoints. The browser URL stayed the same. All three ran on one node, so a failure of that node would still take down the site.

We scaled the web tier because each Nginx replica serves the same files and forwards requests. Foundry saves HTTP sessions in the API process. With several API replicas a login could reach one JVM and a dashboard request another. Shared session storage is one way to address that before scaling.

## 5. Diagnose a failed release

Rolling updates replace Pods in stages. A new version can fail before any old replicas are retired. We exercised this by specifying a deliberately absent web image. The local manifests set `imagePullPolicy: Never` for images loaded directly into the kind node. That explains the observed `ErrImageNeverPull`.

| During the test | Observed |
|---|---|
| Original ReplicaSet | 2 desired, 2 ready |
| New ReplicaSet | 1 desired, 0 ready |
| Deployment | 2/2 ready, 1 updated, 2 available |
| Browser request to the login page | HTTP 200 from the working version |

**A healthy URL alone cannot tell you which revision is serving it.** Inspect the rollout and the ReplicaSets together.

```powershell
kubectl @k rollout status deployment/web --timeout=30s
kubectl @k rollout history deployment/web
kubectl @k get rs -l app=web
kubectl @k get deployment web -o 'custom-columns=IMAGE:.spec.template.spec.containers[0].image,READY:.status.readyReplicas'
```

We rolled back to the previous working Pod template with `kubectl @k rollout undo deployment/web`. The failed revision has already been handled. Running undo again now could select a different revision. A rollback changes the workload template. Database migrations and external configuration need their own recovery plan.

### The separate startup problem we found

After a node restart, the rollout status briefly indicated success while Nginx logged `host not found in upstream "api"`. DNS was still starting. The [web init container](../k8s/web.yaml) now waits for the Service name to resolve. The [launcher](../k8s/Start-Lab.ps1) also checks that the Angular page loads, the API answers an anonymous dashboard request with 401, and the Pods are ready.

The [API manifest](../k8s/api.yaml) uses an init container to wait for the database connection and three different probes.

| Probe | Question | After repeated failure |
|---|---|---|
| Startup | Has Spring finished enough initialization to answer its liveness endpoint? | The kubelet restarts the container. The lab allows roughly two minutes. |
| Readiness | Can this instance serve traffic, including a database call? | It stops receiving regular Service traffic while it is unready. |
| Liveness | Is the application itself still responsive? | The kubelet restarts the container. |

Database health belongs in this lab's readiness check. Restarting every API instance during a database outage would add load without fixing the database.

## 6. Start or resume the lab

Use Windows x64, PowerShell 7.3+, Git, JDK 27, Docker Desktop in Linux container mode and its bundled `kubectl`. The running checkout already has a verified JAR. In a new checkout or after editing Java, create it as described in [Chapter 9](09-maven.md).

```powershell
Push-Location .\backend
try {
    .\mvnw.cmd clean verify
    if ($LASTEXITCODE -ne 0) { throw 'Fix Maven verification before continuing' }
} finally { Pop-Location }
```

From the project root, start or resume with one command.

```powershell
.\k8s\Start-Lab.ps1
```

The launcher verifies the downloaded [kind v0.33.0 executable](https://github.com/kubernetes-sigs/kind/releases/tag/v0.33.0), creates a [single-node cluster](../k8s/kind.yaml) inside Docker Desktop and loads the local images. The cluster's connection file lives in `%LOCALAPPDATA%\FoundryLab`. Your ordinary kubectl context stays unchanged. Pass `-Rebuild` after updating the JAR or frontend sources so the images and Pods are refreshed.

[Kustomize](../k8s/kustomization.yaml) assembles the manifests, a ConfigMap for Nginx and a Secret from `k8s/.env`. The local file contains plaintext, is ignored by Git and must be kept private. Avoid sharing rendered manifests because they contain recoverable credentials. Keep the file when resuming the lab. Changing a password in a Secret alone does not change it in an initialized MariaDB instance.

To pause only this local cluster, first confirm you are using the `desktop-linux` Docker context. The command can take about a minute. Use the launcher above to resume.

```powershell
docker stop --timeout 60 foundry-control-plane
```

This preserves the node container and its local data. Removing the kind node or deleting this cluster can destroy its database. The Compose volume is independent.

**Checkpoint** — A release is stuck. The service responds with HTTP 200, the Deployment shows 2/2 ready, and a new ReplicaSet shows 0 ready. What is serving requests? Check the old ReplicaSet, the image on the failing Pod and its events before announcing a successful release.

**[Next chapter](14-helm.md)** — Use Helm to parameterize the image, replica count and environment-specific settings.

Further reading includes [Pod lifecycle](https://kubernetes.io/docs/concepts/workloads/pods/pod-lifecycle/), [Deployments](https://kubernetes.io/docs/concepts/workloads/controllers/deployment/), [Services](https://kubernetes.io/docs/concepts/services-networking/service/), [probes](https://kubernetes.io/docs/concepts/workloads/pods/probes/) and [kind port mappings](https://kind.sigs.k8s.io/docs/user/configuration/#extra-port-mappings).
