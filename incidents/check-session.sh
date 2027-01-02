#!/usr/bin/env bash
# Runs inside the disposable API Pod. Keep the session cookie and random lab password there.
set -euo pipefail
base=http://drill-web
jar=$(mktemp)
trap 'rm -f -- "$jar"' EXIT
request() {
  curl --max-time 5 --silent --show-error --fail -b "$jar" -c "$jar" -o /dev/null -w '%{http_code}' "$@"
}
test "$(request "$base/api/auth/csrf")" = 200
token=$(awk '$6 == "XSRF-TOKEN" {print $7}' "$jar")
test -n "$token"

# The exercise generates a hex password. Send the JSON on stdin and discard response bodies.
code=$(printf '{"username":"admin","password":"%s"}' "$FOUNDRY_ADMIN_PASSWORD" |
  request -H 'Content-Type: application/json' -H "X-XSRF-TOKEN: $token" --data-binary @- "$base/api/auth/login")
test "$code" = 200
test "$(request "$base/api/dashboard/summary")" = 200
test "$(request -X POST -H "X-XSRF-TOKEN: $token" "$base/api/auth/logout")" = 204
