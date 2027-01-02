#Requires -Version 7.3
# Resume an installed Foundry workspace without rebuilding or upgrading the releases.
$ErrorActionPreference = 'Stop'
$PSNativeCommandUseErrorActionPreference = $true
Push-Location $PSScriptRoot
try {
    docker desktop start --timeout 120
    if ($env:DOCKER_HOST -or (docker context show) -ne 'desktop-linux') {
        throw 'Select Docker Desktop Linux containers first.'
    }
    docker compose up -d --no-build --wait --wait-timeout 120
    .\k8s\Start-Lab.ps1
    .\helm\Start-Lab.ps1
    .\kafka\Start-Lab.ps1
    . .\helm\Use-Lab.ps1
    $kubectl = (Get-Command kubectl.exe).Source
    $ports = @{'shop-web'='14400:80';'shop-grafana'='14500:3000';'shop-prometheus'='14501:9090'}
    foreach ($name in $ports.Keys) {
        $port = [int]$ports[$name].Split(':')[0]
        $listener = Get-NetTCPConnection -State Listen -LocalPort $port -LocalAddress 127.0.0.1 -ErrorAction SilentlyContinue
        if ($listener) {
            $owner = Get-CimInstance Win32_Process -Filter "ProcessId=$($listener.OwningProcess) AND Name='kubectl.exe'"
            if ($owner -and $owner.CommandLine.Contains($config) -and $owner.CommandLine.EndsWith("service/$name $($ports[$name])")) {
                # A forward to a replaced pod may exit only after its next request.
                try {
                    $null = Invoke-WebRequest "http://127.0.0.1:$port/" -NoProxy -TimeoutSec 5 -SkipHttpErrorCheck
                    Write-Host "$name already listening on $port"
                    continue
                } catch {
                    Start-Sleep -Seconds 1
                    if (Get-Process -Id $listener.OwningProcess -ErrorAction SilentlyContinue) { throw }
                }
            } else {
                throw "Port $port is already in use by another process."
            }
        }
        $parameters = @('--kubeconfig', ('"' + $config + '"'), '--context', 'kind-foundry', '-n', 'foundry-helm', 'port-forward', '--address', '127.0.0.1', "service/$name", $ports[$name])
        $child = Start-Process -FilePath $kubectl -ArgumentList $parameters -WindowStyle Hidden -PassThru
        $deadline = [datetime]::UtcNow.AddSeconds(12)
        do {
            Start-Sleep -Milliseconds 300
            if ($child.HasExited -or [datetime]::UtcNow -gt $deadline) {throw "Could not forward $name"}
            $listener = Get-NetTCPConnection -State Listen -LocalAddress 127.0.0.1 -LocalPort $port -ErrorAction SilentlyContinue
        } until ($listener.OwningProcess -eq $child.Id)
        "$name listening on 127.0.0.1:$port (PID $($child.Id))"
    }
    Write-Host 'Foundry http://127.0.0.1:14400/login'
    Write-Host 'Grafana http://127.0.0.1:14500/d/foundry-api'
    Write-Host 'Prometheus http://127.0.0.1:14501/alerts'
} finally { Pop-Location }
