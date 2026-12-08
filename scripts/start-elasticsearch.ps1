param(
    [string]$ElasticsearchHome = 'D:\JavaProjects\parking-core\elasticsearch-8.18.8'
)

$ErrorActionPreference = 'Stop'
. (Join-Path $PSScriptRoot 'Initialize-WindowsEnvironment.ps1')
$esHome = (Resolve-Path -LiteralPath $ElasticsearchHome).Path
$launcher = Join-Path $esHome 'bin\elasticsearch.bat'
if (-not (Test-Path -LiteralPath $launcher)) {
    throw "Elasticsearch launcher not found: $launcher"
}

Write-Host "Starting ParkOps Elasticsearch from $esHome"
Write-Host 'Endpoint: http://127.0.0.1:9201'
Write-Host 'Stop with Ctrl+C. Data is stored under the Elasticsearch data directory.'
Push-Location $esHome
try {
    & $launcher
    $exitCode = $LASTEXITCODE
} finally {
    Pop-Location
}
exit $exitCode
