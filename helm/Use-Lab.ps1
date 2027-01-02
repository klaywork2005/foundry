#Requires -Version 7.3
# Dot-source this file for the interactive Chapter 14 commands.
$lab = Join-Path $env:LOCALAPPDATA 'FoundryLab'
$config = Join-Path $lab 'foundry.kubeconfig'
$helm = Join-Path $lab 'helm-4.3.3.exe'
$chart = Join-Path $PSScriptRoot 'foundry'
$h = @('--kubeconfig', $config, '--kube-context', 'kind-foundry', '-n', 'foundry-helm')
$shop = @('--kubeconfig', $config, '--context', 'kind-foundry', '-n', 'foundry-helm')
if (!(Test-Path -LiteralPath $config) -or $env:DOCKER_HOST -or (docker context show) -ne 'desktop-linux') {
    throw 'Start the Chapter 13 cluster with Docker Desktop first.'
}
$server = kubectl @shop config view --minify -o 'jsonpath={.clusters[0].cluster.server}'
$localPort = docker port foundry-control-plane 6443/tcp
if ($localPort -notmatch '^127\.0\.0\.1:\d+$' -or $server -ne "https://$localPort") {
    throw 'The local kind control plane is unavailable or has changed. Run .\k8s\Start-Lab.ps1 first.'
}
