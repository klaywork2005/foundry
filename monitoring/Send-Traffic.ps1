#Requires -Version 7.3
$ErrorActionPreference = 'Stop'
$PSNativeCommandUseErrorActionPreference = $true
. "$PSScriptRoot/../helm/Use-Lab.ps1"

# Let kubectl allocate a free local port for the shop Service. Do not reuse a browser session.
$info = [Diagnostics.ProcessStartInfo]::new((Get-Command kubectl.exe).Source)
$info.UseShellExecute = $false
$info.CreateNoWindow = $true
$info.RedirectStandardOutput = $true
foreach ($argument in ($shop + @('port-forward','--address','127.0.0.1','service/shop-web',':80'))) {
    $info.ArgumentList.Add($argument)
}
$forward = [Diagnostics.Process]::Start($info)
try {
    $ready = $forward.StandardOutput.ReadLineAsync()
    if (!$ready.Wait(15000) -or $ready.Result -notmatch '^Forwarding from 127\.0\.0\.1:(\d+) ->') {
        throw 'Could not forward the shop web Service. Check the Chapter 14 release.'
    }
    $base = "http://127.0.0.1:$($Matches[1])"
    $null = $forward.StandardOutput.ReadToEndAsync()
    $options = @{ NoProxy = $true; MaximumRedirection = 0; TimeoutSec = 10 }
    $path = "$base/api/dashboard/summary"
    $null = Invoke-RestMethod "$base/api/auth/csrf" -SessionVariable session @options
    $token = $session.Cookies.GetCookies([uri]$base)['XSRF-TOKEN'].Value
    $headers = @{'X-XSRF-TOKEN' = $token}
    $line = Get-Content "$PSScriptRoot/../helm/.env" | Where-Object { $_ -match '^ADMIN_PASSWORD=' }
    if (!$line -or $forward.HasExited) { throw 'Verify the shop credentials and port forward.' }
    $login = @{username='admin'; password=($line -split '=',2)[1]} | ConvertTo-Json -Compress
    $null = Invoke-RestMethod "$base/api/auth/login" -Method Post -ContentType application/json -Body $login -Headers $headers -WebSession $session @options
    try {
        # Establish both counter series, then allow a full scrape interval before the measured burst.
        for ($i = 0; $i -le 30; $i++) {
            $response = Invoke-WebRequest $path -WebSession $session @options
            if ($response.StatusCode -ne 200 -or $response.Headers['Content-Type'] -notmatch 'application/json') {
                throw 'Expected the signed-in dashboard to return JSON with status 200.'
            }
            if ($i % 5 -eq 0) {
                $anon = Invoke-WebRequest $path -SkipHttpErrorCheck @options
                if ($anon.StatusCode -ne 401) { throw "Expected anonymous HTTP 401. Got $($anon.StatusCode)." }
                Write-Host "Signed in $($i + 1) x 200. Anonymous $(1 + $i / 5) x 401."
            }
            if ($i -eq 0) { Start-Sleep -Seconds 6 }
            else { Start-Sleep -Milliseconds 650 }
        }
    } finally {
        if (!$forward.HasExited) {
            $null = Invoke-RestMethod "$base/api/auth/logout" -Method Post -Headers $headers -WebSession $session @options
        }
    }
    Write-Host 'Check FoundryLabUnauthorized in Prometheus. It should clear after the one-minute window passes.'
} finally {
    if (!$forward.HasExited) { $forward.Kill() }
    $forward.Dispose()
}
