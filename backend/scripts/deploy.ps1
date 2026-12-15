$ErrorActionPreference = 'Stop'
Set-Location (Join-Path $PSScriptRoot '..')

if (-not (Test-Path .env)) { Copy-Item .env.example .env }
Get-Content .env | ForEach-Object {
    if ($_ -match '^\s*([A-Za-z_][A-Za-z0-9_]*)\s*=(.*)$') {
        [Environment]::SetEnvironmentVariable($Matches[1], $Matches[2].Trim(), 'Process')
    }
}

$stack = if ($env:STACK_NAME) { $env:STACK_NAME } else { 'ems' }

if ((docker info --format '{{.Swarm.LocalNodeState}}') -ne 'active') {
    if ($env:SWARM_ADVERTISE_ADDR) { docker swarm init --advertise-addr $env:SWARM_ADVERTISE_ADDR } else { docker swarm init }
    if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }
}

docker compose -f stack.yaml build
if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }

docker stack deploy --resolve-image never -c stack.yaml $stack
if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }

docker stack services $stack
