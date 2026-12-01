#!/usr/bin/env bash
set -euo pipefail
DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
if ! command -v java >/dev/null 2>&1; then
  echo "Java 17+ is required. Install OpenJDK 17+ and retry."
  exit 1
fi
exec java -jar "$DIR/milk-audit-desktop-1.0.0.jar" "$@"

