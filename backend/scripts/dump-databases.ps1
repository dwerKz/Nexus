$ErrorActionPreference = 'Stop'
Set-Location (Join-Path $PSScriptRoot '..')

$stack = if ($env:STACK_NAME) { $env:STACK_NAME } else { 'ems' }
$user = if ($env:DB_USER) { $env:DB_USER } else { 'postgres' }
New-Item -ItemType Directory -Force -Path ../database-dumps | Out-Null

function Dump($service, $database) {
    $container = docker ps -q --filter "label=com.docker.swarm.service.name=${stack}_${service}" | Select-Object -First 1
    if (-not $container) { throw "No running container for ${stack}_${service}" }
    $file = Join-Path (Resolve-Path ../database-dumps) "$database.sql"
    docker exec $container pg_dump -U $user $database | Out-File -Encoding utf8 $file
}

Dump 'user-db' 'userdb'
Dump 'device-db' 'devicedb'
Dump 'credential-db' 'credentialdb'
Dump 'monitoring-db' 'monitoringdb'
Dump 'support-db' 'supportdb'
Write-Host 'Dumps written to ../database-dumps/'
