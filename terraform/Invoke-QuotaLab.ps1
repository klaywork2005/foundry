#Requires -Version 7.3
$ErrorActionPreference = 'Stop'
$PSNativeCommandUseErrorActionPreference = $true
. "$PSScriptRoot/Use-Lab.ps1"

$namespace = 'kubernetes_namespace_v1.preview'
$budget = 'kubernetes_resource_quota_v1.budget'
$podFile = Join-Path $PSScriptRoot 'preview-pod.yaml'

function Set-PreviewBudget([string]$Expected, [string[]]$Overrides = @()) {
    # Inspect and apply the very same saved plan. Refuse deletes, replacements and other resources.
    $file = Join-Path $PSScriptRoot ".terraform/$([guid]::NewGuid()).tfplan"
    try {
        & $tf $tfDir plan -no-color -input=false $tfConfig @Overrides "-out=$file" |
            Select-String 'will be|requests.cpu|Plan:|No changes'
        $plan = & $tf $tfDir show -json $file | ConvertFrom-Json -Depth 100
        $resources = $plan.resource_changes
        $addresses = $resources | ForEach-Object { $_.address }
        if ($resources.Count -ne 2 -or $namespace -notin $addresses -or $budget -notin $addresses) {
            throw 'The plan must contain only the preview namespace and its quota.'
        }
        foreach ($change in $resources) {
            $action = $change.change.actions -join ','
            $after = $change.change.after
            if ($change.address -eq $namespace) {
                if ($action -notin 'create','no-op' -or $after.metadata[0].name -ne 'foundry-preview') {
                    throw 'Unexpected namespace change.'
                }
            } elseif ($action -notin 'create','update','no-op' -or
                $after.metadata[0].name -ne 'preview-budget' -or $after.metadata[0].namespace -ne 'foundry-preview' -or
                $after.spec[0].hard.'requests.cpu' -ne $Expected -or $after.spec[0].hard.pods -ne '4') {
                throw 'Unexpected quota change.'
            }
        }
        & $tf $tfDir apply -no-color -input=false $file | Select-String 'Apply complete|cpu_budget'
    } finally {
        if (Test-Path -LiteralPath $file) { Remove-Item -LiteralPath $file }
    }
    # Admission uses status.hard, updated asynchronously by the quota controller.
    $deadline = [datetime]::UtcNow.AddSeconds(30)
    do {
        $quota = kubectl @preview get resourcequota preview-budget -o json | ConvertFrom-Json
        if ($quota.status.hard.'requests.cpu' -eq $Expected) { return }
        Start-Sleep -Milliseconds 500
    } while ([datetime]::UtcNow -lt $deadline)
    throw "The quota controller has not acknowledged $Expected."
}

function Test-PreviewAdmission([bool]$ShouldPass) {
    $PSNativeCommandUseErrorActionPreference = $false
    $result = kubectl @preview create -f $podFile --dry-run=server 2>&1 | Out-String
    $code = $LASTEXITCODE
    if ($ShouldPass -and $code -eq 0) {
        Write-Host '[LAB] ADMITTED 600m. The dry run did not start a Pod.'
    } elseif (!$ShouldPass -and $code -ne 0 -and $result -match 'exceeded quota: preview-budget' -and
        $result -match 'requests.cpu=600m' -and $result -match 'requests.cpu=500m') {
        Write-Host "[LAB] REJECTED as expected. $($result.Trim())"
    } else {
        throw "Unexpected admission decision. $result"
    }
}

& $tf $tfDir fmt -check
& $tf $tfDir init -no-color -input=false -lockfile=readonly | Select-String 'successfully initialized'
& $tf $tfDir validate -no-color
if ((& $tf $tfDir workspace show) -ne 'default') { throw 'Use the default local lab workspace.' }
if (kubectl @preview get namespace foundry-preview --ignore-not-found -o name) {
    if ($namespace -notin (& $tf $tfDir state list)) { throw 'The existing namespace is outside this checkout state.' }
    if (kubectl @preview get pods -o name) { throw 'The preview namespace contains workloads. Leave its quota unchanged.' }
}

Write-Host '[LAB] 1. Start with a temporary 500m budget.'
Set-PreviewBudget '500m' @('-var=cpu_millicores=500')
Test-PreviewAdmission $false
$uid = kubectl @preview get resourcequota preview-budget -o 'jsonpath={.metadata.uid}'

Write-Host '[LAB] 2. Apply the checked-in 750m default and retry the same Pod.'
Set-PreviewBudget '750m'
Test-PreviewAdmission $true

Write-Host '[LAB] 3. Simulate an out-of-band edit in the empty preview namespace.'
kubectl @preview patch resourcequota preview-budget --type=merge -p '{"spec":{"hard":{"requests.cpu":"400m"}}}'
$live = kubectl @preview get resourcequota preview-budget -o json | ConvertFrom-Json
$recorded = & $tf $tfDir output -raw cpu_budget
Write-Host "[LAB] Live CPU = $($live.spec.hard.'requests.cpu'). Last Terraform output = $recorded."
if ($live.spec.hard.'requests.cpu' -ne '400m' -or $recorded -ne '750m') { throw 'Expected CPU drift was not observed.' }
Set-PreviewBudget '750m'

Write-Host '[LAB] 4. Preview replacing the quota. This plan is never saved or applied.'
& $tf $tfDir plan -no-color -input=false $tfConfig "-replace=$budget" |
    Select-String 'will be replaced|must be replaced|destroy and then create|Plan:'
$after = kubectl @preview get resourcequota preview-budget -o json | ConvertFrom-Json
if ($uid -ne $after.metadata.uid) { throw 'Quota identity changed unexpectedly.' }
if (kubectl @preview get pods -o name) { throw 'Expected an empty namespace after both server dry runs.' }
Write-Host '[LAB] 5. Confirm the original quota is intact and the ordinary plan has no changes.'
& $tf $tfDir plan -no-color -input=false -detailed-exitcode $tfConfig
if ($LASTEXITCODE -ne 0) { throw "Expected a clean plan. Received exit code $LASTEXITCODE." }
