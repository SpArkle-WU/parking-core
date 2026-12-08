param(
    [ValidateSet('backend', 'agent', 'mcp', 'frontend')]
    [string]$Service = 'backend',
    [int]$Port = 0
)
$ErrorActionPreference = 'Stop'
. (Join-Path $PSScriptRoot 'Initialize-WindowsEnvironment.ps1')
$projectRoot = Split-Path $PSScriptRoot -Parent
Push-Location $projectRoot
try {
    if ($Service -eq 'backend') {
        if ($Port -eq 0) { $Port = 8080 }
        $jar = 'parking-core/parking-admin/target/parking-admin.jar'
        if (-not (Test-Path -LiteralPath $jar)) { throw 'Build the backend with scripts/build-core.ps1 first.' }
        # Load the current configuration even when the JAR predates a connection change.
        # Database upgrades must be explicit; starting the application must not create workflow tables.
        & java '-Dfile.encoding=UTF-8' -jar $jar `
            '--spring.config.additional-location=file:parking-core/parking-admin/src/main/resources/' `
            '--spring.activiti.database-schema-update=false' "--server.port=$Port"
    } elseif ($Service -eq 'agent') {
        if ($Port -eq 0) { $Port = 8090 }
        $jar = 'packing-agent/target/packing-agent-0.1.0-SNAPSHOT.jar'
        if (-not (Test-Path -LiteralPath $jar)) { throw 'Build the Agent service with scripts/build-agent.ps1 first.' }
        & java '-Dfile.encoding=UTF-8' -jar $jar "--server.port=$Port"
    } elseif ($Service -eq 'mcp') {
        if ($Port -eq 0) { $Port = 8091 }
        $jar = 'parking-mcp-server/target/parking-mcp-server-0.1.0-SNAPSHOT.jar'
        if (-not (Test-Path -LiteralPath $jar)) { throw 'Build the MCP Server first.' }
        & java '-Dfile.encoding=UTF-8' -jar $jar "--server.port=$Port"
    } else {
        if ($Port -eq 0) { $Port = 5173 }
        Set-Location parking-web
        if (-not (Test-Path 'node_modules/@vue/cli-service/bin/vue-cli-service.js')) { throw 'Run npm ci in parking-web first.' }
        if ($env:NODE_OPTIONS -notmatch '(^|\s)--openssl-legacy-provider(\s|$)') {
            $env:NODE_OPTIONS = ($env:NODE_OPTIONS + ' --openssl-legacy-provider').Trim()
        }
        $env:BROWSER = 'none'
        & node 'node_modules/@vue/cli-service/bin/vue-cli-service.js' serve --host 127.0.0.1 --port $Port
    }
    $serviceExitCode = $LASTEXITCODE
} finally { Pop-Location }
exit $serviceExitCode
