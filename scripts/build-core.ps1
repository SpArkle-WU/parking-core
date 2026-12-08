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
$coreRoot = Join-Path $projectRoot 'parking-core'
$resolvedMavenHome = (Resolve-Path -LiteralPath $MavenHome).Path
$launcher = @(Get-ChildItem -LiteralPath (Join-Path $resolvedMavenHome 'boot') -Filter 'plexus-classworlds-*.jar')
if ($launcher.Count -ne 1) {
    throw 'Expected one Maven classworlds launcher in MavenHome/boot.'
}

$mavenArgs = @('-B', '-ntp')
if ($Settings) { $mavenArgs += @('-s', (Resolve-Path -LiteralPath $Settings).Path) }
if ($Repository) { $mavenArgs += "-Dmaven.repo.local=$Repository" }
if ($Offline) { $mavenArgs += '-o' }
else { $mavenArgs += '-U' }
# Clean removes old compiled entry points and retired module references.
$mavenArgs += @('clean', 'verify')
$javaArgs = @('-Dfile.encoding=UTF-8')
if ($BuildTempDirectory) {
    $tempPath = [IO.Path]::GetFullPath($BuildTempDirectory)
    [IO.Directory]::CreateDirectory($tempPath) | Out-Null
    $javaArgs += "-Djava.io.tmpdir=$tempPath"
    $javaArgs += "-Djansi.tmpdir=$tempPath"
}

Push-Location $coreRoot
try {
    & java @javaArgs "-Dmaven.home=$resolvedMavenHome" `
        "-Dclassworlds.conf=$resolvedMavenHome/bin/m2.conf" `
        "-Dmaven.multiModuleProjectDirectory=$coreRoot" `
        -cp $launcher[0].FullName org.codehaus.plexus.classworlds.launcher.Launcher @mavenArgs
    $buildExitCode = $LASTEXITCODE
} finally {
    Pop-Location
}
exit $buildExitCode
