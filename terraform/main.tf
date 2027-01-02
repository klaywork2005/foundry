terraform {
  required_version = "~> 1.17.3"

  required_providers {
    kubernetes = {
      source  = "hashicorp/kubernetes"
      version = "= 3.6.0"
    }
  }
}

variable "kubeconfig_path" {
  description = "Path to the private kubeconfig for the local Foundry kind cluster."
  type        = string
}

provider "kubernetes" {
  config_path    = var.kubeconfig_path
  config_context = "kind-foundry"
}

variable "cpu_millicores" {
  description = "Combined CPU request budget for all Pods in the preview namespace."
  type        = number
  default     = 750

  validation {
    condition     = var.cpu_millicores >= 100 && var.cpu_millicores <= 2000 && floor(var.cpu_millicores) == var.cpu_millicores
    error_message = "Use a whole number from 100 to 2000 millicores in this lab."
  }
}

resource "kubernetes_namespace_v1" "preview" {
  metadata {
    name = "foundry-preview"
    labels = {
      "app.kubernetes.io/managed-by" = "terraform"
      "app.kubernetes.io/part-of"    = "foundry-lab"
    }
  }

  lifecycle {
    prevent_destroy = true
  }
}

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

output "preview_namespace" {
  value = kubernetes_namespace_v1.preview.metadata[0].name
}

output "cpu_budget" {
  value = kubernetes_resource_quota_v1.budget.spec[0].hard["requests.cpu"]
}
