#Requires -Version 7.3
param([ValidateRange(0, 1440)][int]$Minutes = 0)
# Run in its own terminal. Ctrl+C closes both loopback listeners.
$ErrorActionPreference = 'Stop'
$PSNativeCommandUseErrorActionPreference = $true
. "$PSScriptRoot/../helm/Use-Lab.ps1"

$forwards = @()
try {
    foreach ($target in @('shop-grafana 14500:3000','shop-prometheus 14501:9090')) {
        $service, $ports = $target.Split(' ')
        $argsForKubectl = @('--kubeconfig', ('"' + $config + '"'), '--context', 'kind-foundry',
            '-n', 'foundry-helm', 'port-forward', '--address', '127.0.0.1', "service/$service", $ports)
        $process = Start-Process -FilePath (Get-Command kubectl.exe).Source -ArgumentList $argsForKubectl -WindowStyle Hidden -PassThru
        $forwards += $process
        $port = [int]$ports.Split(':')[0]
        $deadline = [datetime]::UtcNow.AddSeconds(15)
        do {
            Start-Sleep -Milliseconds 300
            if ($process.HasExited -or [datetime]::UtcNow -gt $deadline) {
                throw "Could not forward $service. Check that the Pod is ready and port $port is free."
            }
            $listener = Get-NetTCPConnection -State Listen -LocalAddress 127.0.0.1 -LocalPort $port -ErrorAction SilentlyContinue
        } until ($listener.OwningProcess -eq $process.Id)
    }
    Write-Host 'Grafana     http://127.0.0.1:14500/d/foundry-api'
    Write-Host 'Prometheus  http://127.0.0.1:14501/alerts'
    Write-Host 'Sign in to Grafana as admin with GRAFANA_PASSWORD in monitoring/.env. Press Ctrl+C to stop forwarding.'
    $until = [datetime]::UtcNow.AddMinutes($Minutes)
    while (!$Minutes -or [datetime]::UtcNow -lt $until) {
        Start-Sleep -Seconds 1
        if ($forwards.HasExited -contains $true) { throw 'A port forward ended. Check the Pods, then run Open-Lab.ps1 again.' }
    }
} finally {
    foreach ($process in $forwards) {
        if (!$process.HasExited) { $process.Kill() }
        $process.Dispose()
    }
}
