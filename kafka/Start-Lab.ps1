#Requires -Version 7.3
$ErrorActionPreference = 'Stop'
$PSNativeCommandUseErrorActionPreference = $true
. "$PSScriptRoot/../helm/Use-Lab.ps1"

$brokerChart = Join-Path $PSScriptRoot 'chart'
& $helm lint $brokerChart --strict
if (!(& $helm list @h --short --filter '^events$')) {
    & $helm install events $brokerChart @h --wait --timeout 4m --rollback-on-failure
}
kubectl @shop rollout status deployment/events-kafka --timeout=120s
$cli = @('exec', 'deployment/events-kafka', '--', '/opt/kafka/bin/kafka-topics.sh', '--bootstrap-server', '127.0.0.1:19092')
kubectl @shop @cli --create --if-not-exists --topic foundry.orders.v1 --partitions 3 --replication-factor 1
kubectl @shop @cli --describe --topic foundry.orders.v1
