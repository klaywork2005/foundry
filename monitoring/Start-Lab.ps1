#Requires -Version 7.3
param([switch]$Rebuild)

$ErrorActionPreference = 'Stop'
$PSNativeCommandUseErrorActionPreference = $true
. "$PSScriptRoot/../helm/Use-Lab.ps1"

Push-Location (Split-Path $PSScriptRoot -Parent)
try {
    $previous = (& $helm status shop @h -o json | ConvertFrom-Json).version
    Write-Host "Starting from shop revision $previous. Use Open-Lab.ps1 alone to view an existing deployment."
    & $helm lint $chart -f ./helm/values-monitoring.yaml --strict

    $kind = Join-Path $lab 'kind-0.33.0.exe'
    $build = $Rebuild -or !(docker image ls -q foundry-api:ch15)
    if ($build) {
        Push-Location backend
        try {
            .\mvnw.cmd --batch-mode --no-transfer-progress clean verify
            .\mvnw.cmd --batch-mode --no-transfer-progress dependency:tree "-DoutputFile=target/dependency-tree.txt"
        } finally { Pop-Location }
        docker build -t foundry-api:ch15 ./backend
    }
    & $kind load docker-image --name foundry foundry-api:ch15

    # Never put passwords in the chart or Helm release history.
    $envFile = Join-Path $PSScriptRoot '.env'
    $secret = kubectl @shop get secret shop-monitoring-credentials --ignore-not-found -o name
    if (!(Test-Path -LiteralPath $envFile)) {
        if ($secret) { throw 'Restore monitoring/.env to match the existing lab credentials.' }
        git -C $PSScriptRoot check-ignore -q .env
        $lines = foreach ($key in 'METRICS_PASSWORD','GRAFANA_PASSWORD') {
            "$key=" + [Convert]::ToHexString([Security.Cryptography.RandomNumberGenerator]::GetBytes(18))
        }
        New-Item -ItemType File -Path $envFile -Value ($lines -join [Environment]::NewLine) | Out-Null
    }
    if (!$secret) {
        kubectl @shop create secret generic shop-monitoring-credentials "--from-env-file=$envFile"
    }

    $image = kubectl @shop get deployment shop-api -o 'jsonpath={.spec.template.spec.containers[0].image}'
    & $helm upgrade shop $chart @h -f ./helm/values-monitoring.yaml --reset-then-reuse-values --wait --timeout 5m --rollback-on-failure
    if ($build -and $image -eq 'foundry-api:ch15') {
        # The image tag stayed the same, so Kubernetes needs a fresh Pod.
        kubectl @shop rollout restart deployment/shop-api
        kubectl @shop rollout status deployment/shop-api --timeout=180s
    }
    kubectl @shop exec deployment/shop-prometheus -- promtool check config /etc/prometheus/prometheus.yml
    & $helm test shop @h --logs --timeout 90s
    & $helm history shop @h
} finally { Pop-Location }
