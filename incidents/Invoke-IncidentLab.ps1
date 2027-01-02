#Requires -Version 7.3
param([switch]$Interactive)
$ErrorActionPreference = 'Stop'
$PSNativeCommandUseErrorActionPreference = $true
. "$PSScriptRoot/../helm/Use-Lab.ps1"

$run = [guid]::NewGuid().ToString('N')
$ns = "foundry-drill-$($run.Substring(0, 10))"
$cluster = @('--kubeconfig', $config, '--context', 'kind-foundry')
$drill = $cluster + @('-n', $ns)
$start = [Diagnostics.Stopwatch]::StartNew()

function Write-DrillEvent([string]$Message) {
    Write-Host ("[+{0,5:N1}s] {1}" -f $start.Elapsed.TotalSeconds, $Message)
}

function Wait-ForEvidence([string]$Description, [scriptblock]$Check) {
    $until = [datetime]::UtcNow.AddSeconds(60)
    do {
        if (& $Check) { return }
        Start-Sleep -Seconds 1
    } until ([datetime]::UtcNow -gt $until)
    throw "Timed out waiting for $Description."
}

function Get-HttpStatus([string]$Url) {
    # Discard cookies and bodies. Probe from the known-good API Pod over the real Service network.
    $PSNativeCommandUseErrorActionPreference = $false
    $status = kubectl @drill exec "pod/$apiPod" -c api -- curl -sS --max-time 5 -o /dev/null -w '%{http_code}' $Url
    if ($LASTEXITCODE -ne 0) { return 'unreachable' }
    return $status
}

function Get-ReadyTargets {
    $slices = kubectl @drill get endpointslices -l kubernetes.io/service-name=drill-api -o json | ConvertFrom-Json
    $slices.items.endpoints | Where-Object { $_.conditions.ready -eq $true } |
        ForEach-Object { $_.targetRef.name }
}

function Test-HealthyRoutes {
    Wait-ForEvidence 'login 200, CSRF 200 and anonymous dashboard 401' {
        (Get-HttpStatus 'http://drill-web/login') -eq 200 -and
        (Get-HttpStatus 'http://drill-web/api/auth/csrf') -eq 200 -and
        (Get-HttpStatus 'http://drill-web/api/dashboard/summary') -eq 401
    }
    Write-DrillEvent 'Nginx login 200 | CSRF 200 | anonymous dashboard 401 (expected)'
    $probe = (Get-Content -LiteralPath "$PSScriptRoot/check-session.sh" -Raw).Replace([string][char]13, '')
    kubectl @drill exec "pod/$apiPod" -c api -- bash -ec $probe
    Write-DrillEvent 'Signed in 200 | authenticated dashboard 200 | signed out 204'
}

function Read-DrillPause([string]$Question) {
    if (!$Interactive) { return }
    Write-Host $Question
    Write-Host 'To investigate in a second PowerShell terminal at the repo root, run these lines.'
    Write-Host '. .\helm\Use-Lab.ps1'
    Write-Host ("`$drill = @('--kubeconfig', `$config, '--context', 'kind-foundry', '-n', '$ns')")
    Write-Host 'kubectl @drill get pods,rs,svc'
    $null = Read-Host 'Press Enter to reveal the evidence and recover'
}

function New-DrillStack {
    # Render the existing Helm chart as plain Kubernetes resources. Never operate on a Helm release.
    $items = & $helm template drill $chart --no-hooks |
        kubectl @drill create --dry-run=client -f - -o 'jsonpath={@}{"\n"}' |
        ForEach-Object { $_ | ConvertFrom-Json -Depth 80 }
    foreach ($item in $items) {
        if ($item.kind -notin 'Service','Deployment','ConfigMap','StatefulSet' -or
            $item.metadata.name -notlike 'drill-*' -or $item.metadata.namespace -ne $ns) {
            throw 'Unexpected resource in the rendered chart.'
        }
    }
    $db = $items | Where-Object { $_.kind -eq 'StatefulSet' -and $_.metadata.name -eq 'drill-db' }
    $db.spec.PSObject.Properties.Remove('volumeClaimTemplates')
    $db.spec.template.spec | Add-Member -NotePropertyName volumes -NotePropertyValue @(@{ name='data'; emptyDir=@{} })

    $values = @{}
    foreach ($key in 'DB_PASSWORD','DB_ROOT_PASSWORD','ADMIN_PASSWORD') {
        $values[$key] = [Convert]::ToHexString([Security.Cryptography.RandomNumberGenerator]::GetBytes(18))
    }
    @{ apiVersion='v1'; kind='Secret'; metadata=@{name='drill-credentials'}; stringData=$values } |
        ConvertTo-Json -Depth 5 | kubectl @drill create -f - | Out-Null
    @{ apiVersion='v1'; kind='List'; items=$items } |
        ConvertTo-Json -Depth 90 | kubectl @drill create -f - | Out-Null
    foreach ($resource in 'statefulset/drill-db','deployment/drill-api','deployment/drill-web') {
        kubectl @drill rollout status $resource --timeout=180s | Out-Null
    }
}

# Create instead of apply so a name collision can never adopt another namespace.
$namespace = @{ apiVersion='v1'; kind='Namespace'; metadata=@{ name=$ns; labels=@{'foundry-drill'=$run} } } |
    ConvertTo-Json -Depth 5 | kubectl @drill create -f - -o json | ConvertFrom-Json
try {
    Write-DrillEvent "Starting isolated Foundry copy in $ns."
    New-DrillStack
    Wait-ForEvidence 'one available API Pod' { @(Get-ReadyTargets).Count -eq 1 }
    $apiPod = Get-ReadyTargets
    if (@($apiPod).Count -ne 1) { throw 'Expected one ready API endpoint.' }
    Test-HealthyRoutes

    Write-DrillEvent 'A. A rollout stalls. Check whether requests still work.'
    $deploy = kubectl @drill get deployment drill-api -o json | ConvertFrom-Json
    $revision = $deploy.metadata.annotations.'deployment.kubernetes.io/revision'
    kubectl @drill patch deployment drill-api --type=strategic --patch-file "$PSScriptRoot/bad-readiness.yaml"
    Wait-ForEvidence 'a 401 readiness event for the new Pod' {
        $pods = kubectl @drill get pods -l app=drill-api -o json | ConvertFrom-Json
        $candidate = $pods.items | Where-Object { $_.metadata.name -ne $apiPod }
        if (!$candidate) { return $false }
        $events = kubectl @drill get events --field-selector "involvedObject.uid=$($candidate.metadata.uid)" -o json | ConvertFrom-Json
        $events.items | Where-Object { $_.reason -eq 'Unhealthy' -and $_.message -match 'Readiness probe failed.*401' }
    }
    kubectl @drill get pods -l app=drill-api
    Test-HealthyRoutes
    Read-DrillPause 'Which revision is answering? Would restarting the database help?'
    $pods = kubectl @drill get pods -l app=drill-api -o json | ConvertFrom-Json
    $candidate = $pods.items | Where-Object { $_.metadata.name -ne $apiPod }
    $events = kubectl @drill get events --field-selector "involvedObject.uid=$($candidate.metadata.uid)" -o json | ConvertFrom-Json
    $event = $events.items | Where-Object { $_.message -match 'Readiness probe failed.*401' } | Select-Object -Last 1
    $targets = @(Get-ReadyTargets)
    if ($targets.Count -ne 1 -or $targets[0] -ne $apiPod) { throw 'The old Pod was not the only ready target.' }
    Write-DrillEvent "Candidate $($candidate.metadata.name) | $($event.message)"
    Write-DrillEvent "Candidate readiness path $($candidate.spec.containers[0].readinessProbe.httpGet.path)"
    Write-DrillEvent "Only ready API endpoint $apiPod. Rolling back to saved revision $revision."
    kubectl @drill rollout undo deployment/drill-api "--to-revision=$revision"
    kubectl @drill rollout status deployment/drill-api --timeout=90s
    $restored = kubectl @drill get deployment drill-api -o json | ConvertFrom-Json
    if ($restored.spec.template.spec.containers[0].readinessProbe.httpGet.path -ne '/actuator/health/readiness') {
        throw 'The correct readiness path was not restored.'
    }
    Test-HealthyRoutes

    Write-DrillEvent 'B. A route breaks. Check whether the API itself is responding.'
    $service = kubectl @drill get service drill-api -o json | ConvertFrom-Json
    $originalPort = $service.spec.ports[0].targetPort
    if ($originalPort -ne 8080) { throw 'Unexpected API port in the original chart.' }
    kubectl @drill patch service drill-api --type=strategic --patch-file "$PSScriptRoot/bad-route.yaml"
    Wait-ForEvidence 'a 502 through Nginx' { (Get-HttpStatus 'http://drill-web/api/auth/csrf') -eq 502 }
    kubectl @drill get deployment,statefulset
    $login = Get-HttpStatus 'http://drill-web/login'
    $direct = Get-HttpStatus 'http://127.0.0.1:8080/api/auth/csrf'
    if ($login -ne 200 -or $direct -ne 200) { throw 'Expected the login page and direct API to stay available.' }
    Write-DrillEvent "Nginx login $login | proxied CSRF 502 | direct API CSRF $direct"
    # Capture the failure before a long learner pause can push it out of the log tail.
    $proxyLog = kubectl @drill logs deployment/drill-web -c nginx --tail=60 |
        Select-String 'connect\(\) failed.*upstream.*api/auth/csrf' | Select-Object -Last 1
    if (!$proxyLog) { throw 'Expected an Nginx upstream connection failure.' }
    Read-DrillPause 'Which hop failed? Would undoing the API Deployment fix it?'
    Write-DrillEvent $proxyLog.Line
    $slice = kubectl @drill get endpointslices -l kubernetes.io/service-name=drill-api -o json | ConvertFrom-Json
    $port = $slice.items[0].ports[0].port
    if ($port -ne 18080 -or $apiPod -notin @(Get-ReadyTargets)) { throw 'Unexpected API endpoint during route failure.' }
    Write-DrillEvent "EndpointSlice directs traffic to $port. The API answers on $originalPort. Repairing the Service."
    $fix = @{spec=@{ports=@(@{port=8080;targetPort=$originalPort})}} | ConvertTo-Json -Depth 6 -Compress
    kubectl @drill patch service drill-api --type=strategic -p $fix
    Test-HealthyRoutes
    kubectl @drill wait --for=condition=Ready pod -l 'app.kubernetes.io/instance=drill,app' --timeout=60s
    if ($apiPod -notin @(Get-ReadyTargets)) { throw 'The original API endpoint was replaced.' }
    Write-DrillEvent 'Both cases recovered. The original API Pod still serves requests.'
} finally {
    $current = kubectl @drill get namespace $ns --ignore-not-found -o json | ConvertFrom-Json
    if ($current -and $current.metadata.uid -eq $namespace.metadata.uid -and $current.metadata.labels.'foundry-drill' -eq $run) {
        kubectl @cluster delete namespace $ns --wait=true --timeout=120s
        Write-DrillEvent 'Removed only the temporary namespace for this run.'
    } elseif ($current) {
        throw 'The namespace identity changed. Cleanup skipped.'
    }
}
