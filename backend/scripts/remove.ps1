$stack = if ($env:STACK_NAME) { $env:STACK_NAME } else { 'ems' }
docker stack rm $stack
