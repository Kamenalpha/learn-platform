#!/usr/bin/env bash
set -euo pipefail
release_dir=$(cd -- "$(dirname -- "$0")/../.." && pwd)
env_file=${RAG_ENV_FILE:-/etc/rag/server.env}
cd "$release_dir"
docker compose --env-file "$env_file" -f deploy/server/compose.yaml config --quiet
docker compose --env-file "$env_file" -f deploy/server/compose.yaml up -d --build
docker compose --env-file "$env_file" -f deploy/server/compose.yaml ps
