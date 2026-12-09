#!/usr/bin/env bash
# Start isolated MySQL/RabbitMQ/MinIO for real integration tests and run a command.
# Usage: deploy/test-deps.sh [command ...]
set -euo pipefail

cd "$(dirname "$0")/.."
compose=(docker compose -p creator-test-deps -f deploy/compose.test.yml)

cleanup() {
  if [ "${CREATOR_KEEP_TEST_DEPS:-0}" != "1" ]; then
    "${compose[@]}" down -v >/dev/null 2>&1 || true
  fi
}
trap cleanup EXIT

"${compose[@]}" up -d --wait

# The broker tests use dedicated vhosts and a non-default test user.
"${compose[@]}" exec -T rabbitmq rabbitmqctl add_vhost creator_config_it >/dev/null 2>&1 || true
"${compose[@]}" exec -T rabbitmq rabbitmqctl add_vhost creator_worker_it >/dev/null 2>&1 || true
"${compose[@]}" exec -T rabbitmq rabbitmqctl set_permissions -p creator_config_it creator_test '.*' '.*' '.*' >/dev/null
"${compose[@]}" exec -T rabbitmq rabbitmqctl set_permissions -p creator_worker_it creator_test '.*' '.*' '.*' >/dev/null

if [ "$#" -eq 0 ]; then
  set -- mvn -q -f backend/pom.xml test
fi

CREATOR_RABBIT_IT_PORT=5673 \
CREATOR_FFMPEG_IT_DIR=/usr/bin \
CREATOR_MINIO_IT_PORT=9002 \
  "$@"
