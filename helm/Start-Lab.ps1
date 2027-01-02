#Requires -Version 7.3
param([switch]$Open)

$ErrorActionPreference = 'Stop'
$PSNativeCommandUseErrorActionPreference = $true
. "$PSScriptRoot/Use-Lab.ps1"

if (!(Test-Path -LiteralPath $helm)) {
    $archive = Join-Path $lab 'helm-v4.3.3-windows-amd64.zip'
    $sha = 'ba71dfd72058f833fdbda342c8679afe934e5685b453c8adb5eea32ed56b8d18'
    if (!(Test-Path -LiteralPath $archive)) {
        Invoke-WebRequest 'https://get.helm.sh/helm-v4.3.3-windows-amd64.zip' -OutFile $archive
    }
    if ((Get-FileHash -Algorithm SHA256 -LiteralPath $archive).Hash -ne $sha) {
        throw 'Helm archive checksum mismatch. Check the v4.3.3 release at github.com/helm/helm.'
    }
    $zip = [IO.Compression.ZipFile]::OpenRead($archive)
    try {
        [IO.Compression.ZipFileExtensions]::ExtractToFile($zip.GetEntry('windows-amd64/helm.exe'), $helm)
    } finally {
        $zip.Dispose()
    }
}
if ((Get-FileHash -LiteralPath $helm -Algorithm SHA256).Hash -ne '940579CEB8363BCD3BAAC5514F30A708EE3ABE3FB0D3D7CE66894D50DAC58043') {
    throw 'The local Helm CLI does not match the verified v4.3.3 Windows binary.'
}

& $helm lint $chart --strict
if (!(kubectl @shop get namespace foundry-helm --ignore-not-found -o name)) {
    kubectl @shop create namespace foundry-helm
}

# Keep credentials outside the chart and release history. Reuse them across upgrades.
$envFile = Join-Path $PSScriptRoot '.env'
$secret = kubectl @shop get secret shop-credentials --ignore-not-found -o name
if (!(Test-Path -LiteralPath $envFile)) {
    if ($secret -or (kubectl @shop get pvc data-shop-db-0 --ignore-not-found -o name)) {
        throw 'Restore helm/.env to match the existing lab credentials.'
    }
    git -C $PSScriptRoot check-ignore -q .env
    $lines = foreach ($key in 'DB_ROOT_PASSWORD','DB_PASSWORD','ADMIN_PASSWORD') {
        "$key=" + [Convert]::ToHexString([Security.Cryptography.RandomNumberGenerator]::GetBytes(18))
    }
    New-Item -ItemType File -Path $envFile -Value ($lines -join [Environment]::NewLine) | Out-Null
}
if (!$secret) {
    kubectl @shop create secret generic shop-credentials "--from-env-file=$envFile"
}

# Inspect an existing release without adding a revision or changing its values.
if (!(& $helm list @h --short --filter '^shop$')) {
    & $helm install shop $chart @h --wait --timeout 3m --rollback-on-failure
}
kubectl @shop wait --for=condition=Ready pod -l 'app.kubernetes.io/instance=shop,app' --timeout=180s
& $helm test shop @h --logs --timeout 90s
& $helm history shop @h
if ($Open) {
    Write-Host 'Open http://127.0.0.1:14400/login once forwarding starts. Press Ctrl+C to stop forwarding.'
    kubectl @shop port-forward --address 127.0.0.1 service/shop-web 14400:80
}
