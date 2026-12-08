param(
    [string]$MavenHome = 'C:\dev\.m2\apache-maven-3.9.16',
    [string]$Repository = 'C:\dev\.m2\repository',
    [string]$Settings = 'C:\dev\.m2\settings.xml',
    [string]$BuildTempDirectory,
    [switch]$Offline
)
$ErrorActionPreference = 'Stop'
. (Join-Path $PSScriptRoot 'Initialize-WindowsEnvironment.ps1')
$projectRoot = Split-Path $PSScriptRoot -Parent
$agentRoot = Join-Path $projectRoot 'packing-agent'
$resolvedMavenHome = (Resolve-Path -LiteralPath $MavenHome).Path
$launcher = @(Get-ChildItem -LiteralPath (Join-Path $resolvedMavenHome 'boot') -Filter 'plexus-classworlds-*.jar')
if ($launcher.Count -ne 1) { throw 'Expected one Maven classworlds launcher in MavenHome/boot.' }
$mavenArgs = @('-B', '-ntp')
if ($Settings) { $mavenArgs += @('-s', (Resolve-Path -LiteralPath $Settings).Path) }
if ($Repository) { $mavenArgs += "-Dmaven.repo.local=$Repository" }
$mavenArgs += $(if ($Offline) { '-o' } else { '-U' })
$mavenArgs += @('clean', 'verify')
$javaArgs = @('-Dfile.encoding=UTF-8')
if ($BuildTempDirectory) {
    $tempPath = [IO.Path]::GetFullPath($BuildTempDirectory)
    [IO.Directory]::CreateDirectory($tempPath) | Out-Null
    $javaArgs += "-Djava.io.tmpdir=$tempPath"
    $javaArgs += "-Djansi.tmpdir=$tempPath"
}
Push-Location $agentRoot
try {
    & java @javaArgs "-Dmaven.home=$resolvedMavenHome" `
        "-Dclassworlds.conf=$resolvedMavenHome/bin/m2.conf" `
        "-Dmaven.multiModuleProjectDirectory=$agentRoot" `
        -cp $launcher[0].FullName org.codehaus.plexus.classworlds.launcher.Launcher @mavenArgs
    $buildExitCode = $LASTEXITCODE
} finally { Pop-Location }
exit $buildExitCode
