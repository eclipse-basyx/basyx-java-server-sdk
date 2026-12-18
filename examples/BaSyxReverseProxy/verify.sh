#!/usr/bin/env bash
set -euo pipefail

origin=${1:-http://localhost}
for docs in aas-env/v3/api-docs aas-registry/api-docs sm-registry/api-docs aas-discovery/v3/api-docs; do
  expected="$origin/${docs%%/*}"
  actual=$(curl -fsS "$origin/$docs" | jq -er '.servers[0].url')
  if [[ "$actual" != "$expected" ]]; then
    echo "$docs advertised $actual instead of $expected" >&2
    exit 1
  fi
done

for path in aas-env aas-registry sm-registry aas-discovery aas-ui; do
  redirect=$(curl -fsS -o /dev/null -w '%{redirect_url}' "$origin/$path")
  if [[ "$redirect" != "$origin/$path/" ]]; then
    echo "Unexpected redirect for /$path: $redirect" >&2
    exit 1
  fi
done
status=$(curl -fsS -o /dev/null -w '%{http_code}' "$origin/aas-ui/")
if [[ "$status" != 200 ]]; then
  echo "Expected HTTP 200 for /aas-ui/, got $status" >&2
  exit 1
fi
