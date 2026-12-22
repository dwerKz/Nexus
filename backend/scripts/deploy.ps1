$ErrorActionPreference = 'Stop'
Set-Location (Join-Path $PSScriptRoot '..')

if (-not (Test-Path .env)) { Copy-Item .env.example .env }
Get-Content .env | ForEach-Object {
    if ($_ -match '^\s*([A-Za-z_][A-Za-z0-9_]*)\s*=(.*)$') {
        [Environment]::SetEnvironmentVariable($Matches[1], $Matches[2].Trim(), 'Process')
    }
}

$requiredVars = @('USER_DB_PASSWORD', 'CREDENTIAL_DB_PASSWORD', 'MONITORING_DB_PASSWORD', 'SUPPORT_DB_PASSWORD', 'JWT_SECRET', 'INTERNAL_API_KEY', 'ADMIN_PASSWORD', 'SYNC_BROKER_PASSWORD', 'DATA_BROKER_PASSWORD', 'WS_ALLOWED_ORIGINS')
foreach ($name in $requiredVars) {
    $value = [Environment]::GetEnvironmentVariable($name, 'Process')
    if ([string]::IsNullOrWhiteSpace($value) -or $value.Contains('CHANGE_ME')) {
        Write-Error "$name is empty or still contains CHANGE_ME. Configure backend/.env before deployment."
        exit 1
    }
}
if ($env:JWT_SECRET.Length -lt 32) {
    Write-Error 'JWT_SECRET must contain at least 32 characters.'
    exit 1
}
if ($env:WS_ALLOWED_ORIGINS.Contains('*')) {
    Write-Error 'WS_ALLOWED_ORIGINS must contain explicit trusted origins; wildcard is not allowed.'
    exit 1
}

$stack = if ($env:STACK_NAME) { $env:STACK_NAME } else { 'nexus' }

if ((docker info --format '{{.Swarm.LocalNodeState}}') -ne 'active') {
    if ($env:SWARM_ADVERTISE_ADDR) { docker swarm init --advertise-addr $env:SWARM_ADVERTISE_ADDR } else { docker swarm init }
    if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }
}

. (Join-Path $PSScriptRoot 'secrets.ps1')
Initialize-Secrets

if (-not $env:IMAGE_TAG) {
    $sha = git rev-parse --short HEAD 2>$null
    $env:IMAGE_TAG = if ($LASTEXITCODE -eq 0 -and $sha) { $sha } else { '1.0.0' }
}
$builtServices = @('authorization-service', 'user-service', 'load-balancer', 'monitoring-service', 'websocket-service', 'support-service', 'frontend')

docker compose -f stack.yaml build
if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }

$stackFiles = @('-c', 'stack.yaml')
if ($env:NEXUS_TLS -eq 'true') { $stackFiles += @('-c', 'stack.tls.yaml') }

$deployArgs = @('--resolve-image', 'never')
if ($env:IMAGE_PREFIX) {
    docker compose -f stack.yaml push @builtServices
    if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }
    $deployArgs = @('--with-registry-auth')
}

docker stack deploy @deployArgs @stackFiles $stack
if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }

docker stack services $stack
