#!/usr/bin/env bash
# Install or update Tasko from the newest GitHub release.
# The database volume is left in place. This script never deletes it.
#
#   ./scripts/deploy.sh
#
# TASKO_DIR       install directory (default: ~/tasko)
# TASKO_PROJECT   compose project name (default: the existing database volume, otherwise tasko)
# TASKO_REPO      GitHub repo (default: zainalhassan/tasko)
set -euo pipefail

repo="${TASKO_REPO:-zainalhassan/tasko}"
dest="${TASKO_DIR:-$HOME/tasko}"

if [[ ! -S /var/run/docker.sock && ! -S /run/docker.sock && -z "${DOCKER_HOST:-}" ]]; then
  bind="/mnt/wsl/docker-desktop-bind-mounts/Ubuntu/docker.sock"
  if [[ -S "$bind" ]]; then
    export DOCKER_HOST="unix://${bind}"
  fi
fi

if ! command -v curl >/dev/null 2>&1; then
  echo "curl is required." >&2
  exit 1
fi
if ! command -v python3 >/dev/null 2>&1; then
  echo "python3 is required." >&2
  exit 1
fi
if ! command -v docker >/dev/null 2>&1; then
  echo "Docker is required." >&2
  exit 1
fi
if docker compose version >/dev/null 2>&1; then
  compose=(docker compose)
elif command -v docker-compose >/dev/null 2>&1; then
  compose=(docker-compose)
else
  echo "Docker Compose is required." >&2
  exit 1
fi

dest="$(python3 -c 'import os,sys; print(os.path.abspath(sys.argv[1]))' "$dest")"
if [[ "$dest" == "/" || "$dest" == "$HOME" ]]; then
  echo "Refusing to deploy into ${dest}. Set TASKO_DIR to a dedicated directory." >&2
  exit 1
fi

release="$(curl -fsSL -H "Accept: application/vnd.github+json" -H "User-Agent: tasko-deploy" "https://api.github.com/repos/${repo}/releases/latest")"
tag="$(printf '%s' "$release" | python3 -c 'import json,sys; print(json.load(sys.stdin)["tag_name"])')"
if [[ -z "$tag" || "$tag" == null ]]; then
  echo "No published release was found for ${repo}." >&2
  exit 1
fi

project="${TASKO_PROJECT:-}"
if [[ -z "$project" ]]; then
  mapfile -t volumes < <(docker volume ls -q | grep -E '(^|_)tasko-data$' || true)
  if [[ ${#volumes[@]} -eq 1 ]]; then
    volume="${volumes[0]}"
    if [[ "$volume" == *_tasko-data ]]; then
      project="${volume%_tasko-data}"
    else
      project="tasko"
    fi
  elif [[ ${#volumes[@]} -eq 0 ]]; then
    project="tasko"
  else
    echo "More than one Tasko database volume. Set TASKO_PROJECT to the one you want to keep:" >&2
    printf '  %s\n' "${volumes[@]}" >&2
    exit 1
  fi
fi

archive="$(mktemp)"
staging="$(mktemp -d)"
trap 'rm -rf "$archive" "$staging"' EXIT
echo "Downloading ${repo} ${tag}"
curl -fsSL -o "$archive" "https://github.com/${repo}/archive/refs/tags/${tag}.tar.gz"
tar -xzf "$archive" -C "$staging"
src="$(find "$staging" -mindepth 1 -maxdepth 1 -type d | head -n 1)"

next="${dest}.next"
prev="${dest}.prev"
rm -rf "$next"
mkdir -p "$next"
cp -a "$src/." "$next/"
if [[ -f "$dest/docker-compose.yml" ]] && ! cmp -s "$dest/docker-compose.yml" "$next/docker-compose.yml"; then
  cp "$dest/docker-compose.yml" "$next/docker-compose.yml"
  echo "Kept the docker-compose.yml already in ${dest}"
fi
if [[ -f "$dest/.env" ]]; then
  cp "$dest/.env" "$next/.env"
fi
if [[ -d "$dest/data" ]]; then
  rm -rf "$next/data"
  mv "$dest/data" "$next/data"
fi

rm -rf "$prev"
if [[ -d "$dest" ]]; then
  mv "$dest" "$prev"
fi
mv "$next" "$dest"

echo "Starting ${tag} (project ${project})"
if ! (cd "$dest" && COMPOSE_PROJECT_NAME="$project" "${compose[@]}" up --build -d); then
  echo "Docker did not start. The previous files are still in ${prev}." >&2
  exit 1
fi
rm -rf "$prev"

ready=0
for _ in 1 2 3 4 5 6 7 8 9 10 11 12 13 14 15; do
  if curl -fsS -o /dev/null "http://127.0.0.1:8787/api/health"; then
    ready=1
    break
  fi
  sleep 1
done

echo "Deployed ${tag} into ${dest}"
if [[ "$ready" -eq 1 ]]; then
  echo "Tasko is answering on port 8787."
else
  echo "The container is up. It was not answering on port 8787 yet."
fi
