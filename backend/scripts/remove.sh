#!/usr/bin/env bash
set -euo pipefail
docker stack rm "${STACK_NAME:-ems}"
