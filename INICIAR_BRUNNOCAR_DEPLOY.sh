#!/usr/bin/env bash
# Linux/EC2: config local com senhas excluida do git.
set -euo pipefail
ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
ENV_FILE="${ENV_FILE:-$ROOT/deploy/.env.local}"
JAR_FILE="${JAR_FILE:-$ROOT/target/deploy-brunno-car/BrunnoCar-backend.jar}"
if [[ ! -f "$ENV_FILE" ]]; then echo "Arquivo de ambiente ausente: $ENV_FILE" >&2; exit 1; fi
if [[ ! -f "$JAR_FILE" ]]; then echo "JAR ausente: $JAR_FILE" >&2; exit 1; fi
set -a
# shellcheck source=/dev/null
source "$ENV_FILE"
set +a
: "${DB_USER:?Defina DB_USER}"
: "${DB_PASSWORD:?Defina DB_PASSWORD}"
: "${JWT_SECRET_BASE64:?Defina JWT_SECRET_BASE64}"
if [[ "${RABBITMQ_ENABLED:-false}" == "true" ]]; then
  : "${RABBITMQ_USER:?Defina RABBITMQ_USER}"
  : "${RABBITMQ_PASSWORD:?Defina RABBITMQ_PASSWORD}"
fi
umask 077
cd "$ROOT"
exec java -jar "$JAR_FILE" --spring.profiles.active=deploy
