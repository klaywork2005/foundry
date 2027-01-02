# Chapter 17 · Terraform and infrastructure as code

**The ticket** — A preview Pod for Foundry requests `600m` of CPU. Kubernetes refuses to create it. The application team asks whether rebuilding the image will fix it. Identify the cause, review a change, and prove the effect without starting a Pod.

## 1. Reproduce it

From the Foundry root in PowerShell 7.3 or newer, run the exercise below. Docker Desktop and the [Chapter 13 kind cluster](13-kubernetes.md#6-start-or-resume-the-lab) must be running. Use the Chapter 14 setup if this is a new checkout.

```powershell
.\terraform\Invoke-QuotaLab.ps1
```

The [launcher](../terraform/Invoke-QuotaLab.ps1) creates or reuses an empty namespace named `foundry-preview` and a ResourceQuota named `preview-budget`. It automatically applies a limited set of changes to these two local resources. It refuses a plan containing a deletion, replacement or unrelated resource. It also stops if the namespace already contains Pods.

**Predict before running** — If 0 CPU is currently requested and the quota is `500m`, will the `600m` Pod reach a node? What if the quota becomes `750m`?

| First run on this PC | Terraform result | Kubernetes result |
|---|---|---|
| Start with a temporary `500m` input | 2 added | Pod rejected |
| Use the default `750m` | 1 changed in place | Same Pod admitted in a server dry run |
| Manually patch the quota to `400m` | Next plan detects a difference | Live quota is lower than the recorded output |
| Reapply the default | 1 changed in place | Quota returns to `750m` |
| Preview a forced quota replacement | 1 to add, 1 to destroy | Preview only. The original UID survives. |
| Run the ordinary plan | No changes | 0 Pods, quota `750m` and 4 Pods maximum |

Subsequent runs first update the existing quota to `500m`. No fresh namespace is needed. The launcher checks that the same quota UID survives the exercise. The [probe manifest](../terraform/preview-pod.yaml) references Foundry's API image and requests CPU and memory. The server evaluates admission without persisting the Pod. This tests the quota rule only. It cannot prove scheduling, image availability or application startup.

## 2. Read the rejection before changing anything

Kubernetes reported the request, current usage and limit together.

```text
exceeded quota: preview-budget
requested: requests.cpu=600m, used: requests.cpu=0, limited: requests.cpu=500m
```

`1000m` represents one CPU. A request of `600m` is 0.6 CPU. A namespace's `requests.cpu` quota caps the combined requests of its relevant Pods. It does not measure current CPU consumption. The `Used` column below is the sum charged to the quota.

| Check | At 500m | At 750m |
|---|---:|---:|
| Existing requests + proposed request | 0 + 600m | 0 + 600m |
| Within the budget? | No, 100m over | Yes, 150m would remain |

**Diagnosis** — The API server rejected the request before a Pod existed. Check the quota and the requested resources before looking for container logs. Rebuilding the image would leave this arithmetic unchanged. At work, establish the workload's needs and who owns the quota before raising it. Read the Kubernetes guides to [resource quotas](https://kubernetes.io/docs/concepts/policy/resource-quotas/) and [CPU units](https://kubernetes.io/docs/concepts/configuration/manage-resources-containers/).

## 3. Read the Terraform code

**Infrastructure as code** means recording the infrastructure you intend to have in files that can be reviewed and versioned. Terraform reads those files, consults the provider and state, proposes operations, then applies them when requested. The configuration language is called HCL.

Open [main.tf](../terraform/main.tf). Start at the quota.

```hcl
resource "kubernetes_resource_quota_v1" "budget" {
  metadata {
    name      = "preview-budget"
    namespace = kubernetes_namespace_v1.preview.metadata[0].name
  }

  spec {
    hard = {
      "requests.cpu" = "${var.cpu_millicores}m"
      pods           = "4"
    }
  }
}
```

| Component | Meaning in this project |
|---|---|
| Provider | The HashiCorp Kubernetes plugin communicates with the API server using the dedicated kind kubeconfig. |
| Resource address | `kubernetes_resource_quota_v1.budget` identifies the quota in Terraform. Its name in Kubernetes is `preview-budget`. |
| Variable | `cpu_millicores` defaults to 750. The first step overrides it with 500. Validation rejects fractional and out-of-range inputs. |
| Reference | Reading the namespace resource's name creates a dependency. Terraform knows the namespace must exist before it creates the quota. |
| Output | `cpu_budget` and `preview_namespace` expose useful values from the latest recorded state. |

The [local setup script](../terraform/Use-Lab.ps1) verifies Terraform 1.17.3 for Windows x64 under `%LOCALAPPDATA%\FoundryLab`. It leaves the global PATH and default kubectl context unchanged. The [dependency lock file](../terraform/.terraform.lock.hcl) selects Kubernetes provider 3.6.0 and records its checksums.

## 4. Read a plan like a reviewer

```text
init  →  fmt -check  →  validate  →  plan  →  review  →  apply  →  plan again
```

- `init` prepares the working directory and installs the providers.
- `fmt -check` checks formatting. `validate` checks configuration consistency. Neither verifies live application behavior.
- `plan` normally refreshes what Terraform knows about managed resources and calculates proposed changes.
- `apply` executes a plan. The lab saves each allowed plan, checks its JSON and applies that exact file, then removes the temporary file.
- A second ordinary plan should report no changes if the system matches the configuration.

| Symbol | Read it as | Review question |
|---|---|---|
| `+` | Create | Is this the right environment and name? |
| `~` | Update in place | Who depends on the old value? |
| `-` | Destroy | What data or dependent resources might disappear? |
| `-/+` | Destroy, then create a replacement | What happens during the gap? |
| `+/-` | Create the replacement first | Can both resources coexist? |

The replacement preview deliberately requests `-replace`. Editing this CPU quota normally produces an in-place update. The summary “1 to add, 1 to destroy” can describe a single logical object. Read the address and the action order. The namespace has `prevent_destroy = true`, which rejects a planned replacement while that lifecycle rule remains in the configuration. It cannot protect against direct deletion in Kubernetes.

See HashiCorp’s [plan](https://developer.hashicorp.com/terraform/cli/commands/plan), [apply](https://developer.hashicorp.com/terraform/cli/commands/apply) and [lifecycle](https://developer.hashicorp.com/terraform/language/meta-arguments/lifecycle) references.

## 5. Compare configuration, state and reality

These PowerShell commands are read-only after setup. Run them in the same window. The first line starts with a dot and a space. `$tf` points to Terraform, `$tfDir` selects the project directory, and `$tfConfig` supplies the local kubeconfig path.

```powershell
. .\terraform\Use-Lab.ps1
& $tf $tfDir state list
& $tf $tfDir output
kubectl @preview describe resourcequota preview-budget
& $tf $tfDir plan -no-color -input=false $tfConfig
```

**Configuration** says the desired budget is `750m`. **State** maps the Terraform addresses to real objects and records attributes. **Live infrastructure** is what the Kubernetes API reports right now.

A manual change can make those values disagree. This is **drift**. In the exercise, `terraform output` still reported `750m` after a direct edit changed the live quota to `400m`. The next normal plan read the live value and proposed `400m → 750m`. Terraform only corrected it when the launcher applied that plan.

If a teammate made an intentional emergency change, first establish which value the team wants. Incorporate an approved change into the configuration or apply a plan that restores the previous intent.

Try two previews. Neither command applies anything.

```powershell
& $tf $tfDir plan -no-color -input=false $tfConfig '-var=cpu_millicores=900'
& $tf $tfDir plan -no-color -input=false $tfConfig '-replace=kubernetes_resource_quota_v1.budget'
```

Expect one update in the first plan and one replacement in the second. In an automated check, `plan -detailed-exitcode` returns 0 for no differences, 1 for an error, and 2 for a proposed change. A pipeline should distinguish those outcomes.

## 6. What belongs in Git?

Keep the `.tf` files, scripts, test manifest and `.terraform.lock.hcl` in version control. The [local exclusions](../terraform/.gitignore) cover state, backups, downloaded plugins, saved lab plans and local variable files. Treat saved plans and state as sensitive. Losing state can leave live resources outside the checkout’s management.

This is a single-user exercise with local state. A team normally uses an access-controlled remote backend with locking support and reviews a saved plan before applying it. The dependency lock file pins providers. State locking coordinates concurrent writers. Those are separate jobs. See [Terraform state](https://developer.hashicorp.com/terraform/language/state), [provider locking](https://developer.hashicorp.com/terraform/language/files/dependency-lock) and [sensitive data](https://developer.hashicorp.com/terraform/language/manage-sensitive-data).

## 7. How it fits Foundry

In this lab Terraform owns the preview namespace and its quota. Helm continues to own `shop` and `events` in `foundry-helm`. Kubernetes enforces the quota and runs workloads. Avoid giving two tools responsibility for the same object.

Union Pacific’s [Omaha Associate Project Engineer posting](https://up.jobs/job/Omaha-Associate-Project-Engineer-NE-68000/1455223300/) mentions Kubernetes and Helm. Terraform is our way to practice reviewing infrastructure changes. Your team's tools and workflow may differ.

**Checkpoint** — The budget is `750m`. One Pod already requests `250m`. A second requests `600m`. Would Kubernetes admit it? Which command shows the charged amount? Why would a low CPU graph in Grafana fail to settle the question?

**[Next chapter](18-incident-response.md)** — Production troubleshooting. Follow a failed rollout from its first symptom to the relevant Kubernetes event, decide whether to fix forward or roll back, and verify recovery.
