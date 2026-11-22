#!/usr/bin/env bash
#
# Остановка backend и PostgreSQL. Named volume с данными БД не удаляется.
#
set -euo pipefail

PROJECT_ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
COMPOSE_FILE="$PROJECT_ROOT/backend/docker-compose.yml"
ENV_FILE="$PROJECT_ROOT/.env"

cd "$PROJECT_ROOT"
docker compose --env-file .env -f "$COMPOSE_FILE" down --remove-orphans
echo "Stopped. Database volume is preserved."
