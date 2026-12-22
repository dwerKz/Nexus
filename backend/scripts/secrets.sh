#!/usr/bin/env bash

secret_names=(USER_DB_PASSWORD CREDENTIAL_DB_PASSWORD MONITORING_DB_PASSWORD SUPPORT_DB_PASSWORD SYNC_BROKER_PASSWORD DATA_BROKER_PASSWORD JWT_SECRET INTERNAL_API_KEY ADMIN_PASSWORD)

prepare_secrets() {
  mkdir -p .secrets
  chmod 700 .secrets
  local name digest
  for name in "${secret_names[@]}"; do
    if [[ -z "${!name:-}" ]]; then
      echo "ERROR: $name is empty. Configure backend/.env before deployment." >&2
      return 1
    fi
    printf '%s' "${!name}" > ".secrets/$name"
    chmod 600 ".secrets/$name"
  done
  if command -v sha256sum >/dev/null 2>&1; then
    digest="$(for name in "${secret_names[@]}"; do printf '%s' "${!name}"; done | sha256sum)"
  else
    digest="$(for name in "${secret_names[@]}"; do printf '%s' "${!name}"; done | shasum -a 256)"
  fi
  export SECRETS_TAG="${digest:0:12}"
}
