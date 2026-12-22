$stack = if ($env:STACK_NAME) { $env:STACK_NAME } else { 'nexus' }
docker stack rm $stack
Start-Sleep -Seconds 15
$secrets = docker secret ls --filter 'name=nexus_' -q
if ($secrets) { docker secret rm $secrets }
