#Requires -Version 7.3
# Dot-source from the project root. Keep the ordinary kubectl context and PATH unchanged.
. "$PSScriptRoot/../helm/Use-Lab.ps1"
if ($env:KUBE_HOST -or $env:KUBE_CONFIG_PATH -or $env:KUBE_CONFIG_PATHS -or $env:KUBE_CTX -or
    $env:TF_WORKSPACE -or $env:TF_DATA_DIR -or (Get-ChildItem Env:TF_CLI_ARGS* -ErrorAction SilentlyContinue)) {
    throw 'Use a shell without Kubernetes provider or Terraform CLI overrides for this local lab.'
}

$tf = Join-Path $lab 'terraform-1.17.3.exe'
$archive = Join-Path $lab 'terraform_1.17.3_windows_amd64.zip'
if (!(Test-Path -LiteralPath $archive)) {
    Invoke-WebRequest 'https://releases.hashicorp.com/terraform/1.17.3/terraform_1.17.3_windows_amd64.zip' -OutFile $archive
}
if ((Get-FileHash -LiteralPath $archive -Algorithm SHA256).Hash -ne '21755094fca331f6e29c07f8cb43fbf2827416ed35798eea32fcf6dade10b1b9') {
    throw 'Terraform ZIP checksum mismatch. Check HashiCorp release checksums.'
}
if (!(Test-Path -LiteralPath $tf)) {
    $zip = [IO.Compression.ZipFile]::OpenRead($archive)
    try {
        [IO.Compression.ZipFileExtensions]::ExtractToFile($zip.GetEntry('terraform.exe'), $tf)
    } finally { $zip.Dispose() }
}
if ((Get-FileHash -Algorithm SHA256 -LiteralPath $tf).Hash -ne '5b4ea21cc8a98d83adfd9be7780cac58cbe51f7f3b0b07c5d1667b2eb6014f0c') {
    throw 'The Terraform executable differs from the verified 1.17.3 Windows x64 binary.'
}

$tfDir = "-chdir=$PSScriptRoot"
$tfConfig = "-var=kubeconfig_path=$($config.Replace('\','/'))"
$preview = @('--kubeconfig', $config, '--context', 'kind-foundry', '-n', 'foundry-preview')
