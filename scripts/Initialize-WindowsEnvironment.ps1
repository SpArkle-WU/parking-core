$windowsRoot = [Environment]::GetEnvironmentVariable('SystemRoot', 'Machine')
if (-not $windowsRoot -or -not (Test-Path -LiteralPath (Join-Path $windowsRoot 'System32'))) {
    $windowsRoot = 'C:\Windows'
}

$systemDirectory = Join-Path $windowsRoot 'System32'
$env:SystemRoot = $windowsRoot
$env:windir = $windowsRoot
$env:ComSpec = Join-Path $systemDirectory 'cmd.exe'

$requiredPaths = @(
    $systemDirectory,
    $windowsRoot,
    (Join-Path $systemDirectory 'Wbem')
)
$pathEntries = @($env:PATH -split ';' | Where-Object { $_ })
foreach ($requiredPath in $requiredPaths) {
    if ($pathEntries -notcontains $requiredPath) {
        $pathEntries = @($requiredPath) + $pathEntries
    }
}
$env:PATH = $pathEntries -join ';'
