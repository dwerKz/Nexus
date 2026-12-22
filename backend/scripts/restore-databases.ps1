$ErrorActionPreference = 'Stop'
Set-Location (Join-Path $PSScriptRoot '..')

$stack = if ($env:STACK_NAME) { $env:STACK_NAME } else { 'nexus' }
$user = if ($env:DB_USER) { $env:DB_USER } else { 'postgres' }
$dumpDir = if ($args.Count -gt 0) { $args[0] } else { '../database-dumps' }

function Restore($service, $database) {
    $file = Join-Path $dumpDir "$database.sql"
    if (-not (Test-Path $file)) { throw "Missing dump $file" }
    $container = docker ps -q --filter "label=com.docker.swarm.service.name=${stack}_${service}" | Select-Object -First 1
    if (-not $container) { throw "No running container for ${stack}_${service}" }
    docker exec $container psql -U $user -d postgres -v ON_ERROR_STOP=1 -c "DROP DATABASE IF EXISTS $database WITH (FORCE)" -c "CREATE DATABASE $database"
    if ($LASTEXITCODE -ne 0) { throw "Could not recreate $database" }
    Get-Content -Raw $file | docker exec -i $container psql -U $user -d $database -v ON_ERROR_STOP=1
    if ($LASTEXITCODE -ne 0) { throw "Restore of $database failed" }
    Write-Host "Restored $database"
}

Restore 'user-db' 'userdb'
Restore 'credential-db' 'credentialdb'
Restore 'monitoring-db' 'monitoringdb'
Restore 'support-db' 'supportdb'
