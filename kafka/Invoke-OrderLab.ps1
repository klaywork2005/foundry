#Requires -Version 7.3
param([ValidateRange(0, 120)][int]$PauseSeconds = 0)
$ErrorActionPreference = 'Stop'
$PSNativeCommandUseErrorActionPreference = $true
. "$PSScriptRoot/../helm/Use-Lab.ps1"

# The broker advertises this loopback address. Never connect to an unrelated listener.
if (Get-NetTCPConnection -State Listen -LocalPort 19092 -ErrorAction SilentlyContinue) {
    throw 'Port 19092 is in use. Finish the other run or check the port owner before retrying.'
}
$arguments = @('--kubeconfig', ('"' + $config + '"'), '--context', 'kind-foundry', '-n', 'foundry-helm',
    'port-forward', '--address', '127.0.0.1', 'deployment/events-kafka', '19092:19092')
$forward = Start-Process -FilePath (Get-Command kubectl.exe).Source -ArgumentList $arguments -WindowStyle Hidden -PassThru
try {
    $deadline = [datetime]::UtcNow.AddSeconds(20)
    do {
        Start-Sleep -Milliseconds 300
        if ($forward.HasExited -or [datetime]::UtcNow -gt $deadline) {
            throw 'Kafka is unavailable. Run .\kafka\Start-Lab.ps1 first.'
        }
        $listener = Get-NetTCPConnection -State Listen -LocalAddress 127.0.0.1 -LocalPort 19092 -ErrorAction SilentlyContinue
    } until ($listener.OwningProcess -eq $forward.Id)

    Push-Location "$PSScriptRoot/../backend"
    try {
        .\mvnw.cmd --batch-mode --no-transfer-progress test "-Dtest=OrderKafkaLab" "-Dlab.pauseSeconds=$PauseSeconds" 2>&1 |
            ForEach-Object {
                $line = $_.ToString()
                if ($line -match '^\[LAB\]|^\[ERROR\]|Tests run:|BUILD (SUCCESS|FAILURE)') { $line }
                if ($line -match '^\[LAB\] Groups (shipping-[a-f0-9]+) and (audit-[a-f0-9]+)$') {
                    $shipping = $Matches[1]
                    $audit = $Matches[2]
                }
                if ($line -like '*Shipping stopped for*' -and $shipping -and $audit) {
                    # Keep the broker's key columns readable on a narrow terminal.
                    $report = kubectl @shop exec deployment/events-kafka -- /opt/kafka/bin/kafka-consumer-groups.sh `
                        --bootstrap-server 127.0.0.1:19092 --describe --group $shipping --group $audit
                    $report | ForEach-Object {
                        if ($_ -match '^(shipping-|audit-)') {
                            $fields = $_ -split '\s+'
                            [pscustomobject]@{
                                Group = $fields[0]
                                Partition = $fields[2]
                                Committed = $fields[3]
                                End = $fields[4]
                                Lag = $fields[5]
                            }
                        }
                    } | Format-Table -AutoSize | Out-String
                }
            }
        if ($LASTEXITCODE -ne 0) { throw 'Check backend/target/surefire-reports for the test failure.' }
    } finally { Pop-Location }
} finally {
    if (!$forward.HasExited) { $forward.Kill() }
    $forward.Dispose()
}
