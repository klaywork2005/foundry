#Requires -Version 7.3
# Local Windows lab only. Never select or modify the user's default kubectl context.
param([switch]$Rebuild)

$ErrorActionPreference = 'Stop'
$PSNativeCommandUseErrorActionPreference = $true
$lab = Join-Path $env:LOCALAPPDATA 'FoundryLab'
$kind = Join-Path $lab 'kind-0.33.0.exe'
$config = Join-Path $lab 'foundry.kubeconfig'
$k = @('--kubeconfig', $config, '--context', 'kind-foundry', '-n', 'foundry')

Push-Location (Split-Path $PSScriptRoot -Parent)
try {
    if ($env:DOCKER_HOST -or (docker context show) -ne 'desktop-linux') {
        throw 'Use the local Docker Desktop Linux engine for this lab.'
    }
    if ($env:KIND_EXPERIMENTAL_PROVIDER -and $env:KIND_EXPERIMENTAL_PROVIDER -ne 'docker') {
        throw 'This lab requires the Docker provider.'
    }
    kubectl version --client
    if (!(Test-Path -LiteralPath $lab)) { New-Item -ItemType Directory -Path $lab | Out-Null }
    $expected = '4b22adaa135368c5a465d56bbd8e520cbea87272a06ca00b6078e7b81515c9fc'
    if (!(Test-Path -LiteralPath $kind)) {
        Invoke-WebRequest 'https://github.com/kubernetes-sigs/kind/releases/download/v0.33.0/kind-windows-amd64' -OutFile $kind
    }
    if ((Get-FileHash -LiteralPath $kind -Algorithm SHA256).Hash -ne $expected) {
        throw 'Unexpected kind checksum. Check the official v0.33.0 release.'
    }

    $exists = @(& $kind get clusters) -contains 'foundry'
    if ($exists -and !(Test-Path -LiteralPath $config)) {
        throw 'A different kind cluster named foundry already exists. Leave it unchanged.'
    }
    if ($exists -and !(Test-Path -LiteralPath 'k8s/.env')) {
        throw 'Restore k8s/.env for the existing lab. Generating new passwords would break the database connection.'
    }
    if (!(Test-Path -LiteralPath 'k8s/.env')) {
        git check-ignore -q k8s/.env
        $lines = foreach ($key in 'DB_ROOT_PASSWORD','DB_PASSWORD','ADMIN_PASSWORD') {
            "$key=" + [Convert]::ToHexString([Security.Cryptography.RandomNumberGenerator]::GetBytes(18))
        }
        New-Item -Path 'k8s/.env' -ItemType File -Value ($lines -join [Environment]::NewLine) | Out-Null
    }

    # Reuse the Chapter 11 JAR and Chapter 12 web build. No image registry push.
    if ($Rebuild -or !(docker image ls -q foundry-api:ch13)) {
        if (!(Test-Path 'backend/target/backend-*.jar')) { throw 'Run Maven clean verify in backend first.' }
        docker build -t foundry-api:ch13 ./backend
    }
    if ($Rebuild -or !(docker image ls -q foundry-web:ch13)) {
        docker build -t foundry-web:ch13 ./frontend
    }

    if (!$exists) {
        & $kind create cluster --name foundry --config k8s/kind.yaml --kubeconfig $config --wait 150s
    } elseif ((docker inspect foundry-control-plane --format '{{.State.Running}}') -eq 'false') {
        docker start foundry-control-plane
        # Docker may assign a new loopback API port when starting a stopped node.
        & $kind export kubeconfig --name foundry --kubeconfig $config
    }
    $ready = $false
    for ($attempt = 0; $attempt -lt 45; $attempt++) {
        try {
            $ready = (kubectl @k get --raw=/readyz --request-timeout=3s 2>$null) -eq 'ok'
            if ($ready) { break }
        } catch { }
        Start-Sleep -Seconds 2
    }
    if (!$ready) { throw 'The local Kubernetes API is not ready. Check Docker Desktop and the foundry-control-plane container.' }

    & $kind load docker-image --name foundry foundry-api:ch13 foundry-web:ch13
    kubectl @k apply --server-side -k k8s
    if ($Rebuild -and $exists) {
        # Local tags are fixed, so a rebuild needs fresh Pods.
        kubectl @k rollout restart deployment/api deployment/web
    }
    foreach ($resource in 'statefulset/db','deployment/api','deployment/web') {
        kubectl @k rollout status $resource --timeout=180s
    }
    # A restarted node can report the previous rollout before DNS and routing recover.
    $base = 'http://localhost:14300'
    $available = $false
    for ($i = 0; $i -lt 60; $i++) {
        try {
            $ui = Invoke-WebRequest "$base/login" -NoProxy -TimeoutSec 3
            $anon = Invoke-WebRequest "$base/api/dashboard/summary" -NoProxy -TimeoutSec 3 -SkipHttpErrorCheck
            if ($ui.Content -match '<app-root' -and $anon.StatusCode -eq 401) {
                $available = $true
                break
            }
        } catch { }
        Start-Sleep -Seconds 2
    }
    if (!$available) { throw 'The login page or API is unavailable. Inspect the foundry Pods and events.' }
    kubectl @k wait --for=condition=Ready pod -l 'app in (web,api,db)' --timeout=120s
    kubectl @k get pods,services,pvc
    Write-Host 'Foundry is ready at http://localhost:14300/login'
} finally {
    Pop-Location
}
