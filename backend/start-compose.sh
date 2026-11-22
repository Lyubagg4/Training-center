#!/usr/bin/env bash
#
# Запуск PostgreSQL и Spring Boot backend через Docker Compose.
#
#   ./backend/start-compose.sh          — запуск
#   ./backend/stop-compose.sh           — остановка (данные БД сохраняются)
#
set -euo pipefail

PROJECT_ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
COMPOSE_FILE="$PROJECT_ROOT/backend/docker-compose.yml"
ENV_FILE="$PROJECT_ROOT/.env"

if ! command -v docker >/dev/null 2>&1; then
    echo "ERROR: docker is not installed" >&2
    exit 1
fi

if [ ! -f "$ENV_FILE" ]; then
    echo "ERROR: $ENV_FILE not found. Copy .env.example to .env and fill in the secrets." >&2
    exit 1
fi

cd "$PROJECT_ROOT"

echo "Stopping stale containers (database volume is preserved)..."
docker compose --env-file .env -f "$COMPOSE_FILE" down --remove-orphans

echo "Starting PostgreSQL and backend..."
docker compose --env-file .env -f "$COMPOSE_FILE" up -d --force-recreate --wait --wait-timeout 420

APP_PORT=$(grep -E '^APP_PORT=' .env | cut -d= -f2)
POSTGRES_PORT=$(grep -E '^POSTGRES_PORT=' .env | cut -d= -f2)
POSTGRES_DB=$(grep -E '^POSTGRES_DB=' .env | cut -d= -f2)
POSTGRES_USER=$(grep -E '^POSTGRES_USER=' .env | cut -d= -f2)
ADMIN_EMAIL=$(grep -E '^BOOTSTRAP_ADMIN_EMAIL=' .env | cut -d= -f2)
: "${APP_PORT:=8080}" "${POSTGRES_PORT:=55432}" "${POSTGRES_DB:=training_centre}" "${POSTGRES_USER:=training_centre_app}"

echo
echo "============================================================"
echo " TRAINING CENTRE IS READY"
echo "============================================================"
echo " Web UI:           http://localhost:$APP_PORT/"
echo " Swagger UI:       http://localhost:$APP_PORT/swagger-ui.html"
echo " REST API:         http://localhost:$APP_PORT/api"
echo " OpenAPI JSON:     http://localhost:$APP_PORT/v3/api-docs"
echo " Health:           http://localhost:$APP_PORT/actuator/health"
echo " JavaFX API:       http://localhost:$APP_PORT/api"
echo " Android emulator: http://10.0.2.2:$APP_PORT/api"
echo " PostgreSQL JDBC:  jdbc:postgresql://localhost:$POSTGRES_PORT/$POSTGRES_DB"
echo " PostgreSQL user:  $POSTGRES_USER"
echo " Admin login:      $ADMIN_EMAIL"
echo "============================================================"
echo " Passwords/secrets are not printed."
echo

docker compose --env-file .env -f "$COMPOSE_FILE" ps
