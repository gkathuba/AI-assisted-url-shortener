#!/usr/bin/env bash
set -euo pipefail
requests="${REQUESTS:-1000}"
concurrency="${CONCURRENCY:-25}"
port="${PORT:-18080}"
report="${1:-evidence/validation/load-test.txt}"
database_dir="$(mktemp -d)"
log_file="$(mktemp)"
cleanup() {
  if [[ -n "${service_pid:-}" ]]; then kill "$service_pid" 2>/dev/null || true; wait "$service_pid" 2>/dev/null || true; fi
  for _ in {1..5}; do rm -rf "$database_dir" 2>/dev/null && break; sleep 0.2; done
  rm -f "$log_file"
}
trap cleanup EXIT
PORT="$port" DATABASE_URL="jdbc:h2:file:$database_dir/load" RATE_LIMIT_PER_MINUTE=100000 java -jar target/url-shortener-1.0.0.jar >"$log_file" 2>&1 &
service_pid=$!
for _ in {1..60}; do if curl --fail --silent "http://localhost:$port/actuator/health/readiness" >/dev/null; then break; fi; sleep 0.5; done
curl --fail --silent "http://localhost:$port/actuator/health/readiness" >/dev/null
curl --fail --silent -X POST "http://localhost:$port/api/v1/links" -H 'Content-Type: application/json' -d '{"url":"https://example.com/load","customAlias":"load_test"}' >/dev/null
redirect_status="$(curl --silent --output /dev/null --write-out '%{http_code}' "http://localhost:$port/load_test")"
[[ "$redirect_status" == "302" ]] || { echo "Expected 302, got $redirect_status" >&2; exit 1; }
mkdir -p "$(dirname "$report")"
ab -n "$requests" -c "$concurrency" "http://localhost:$port/load_test" >"$report"
failed="$(awk '/Failed requests:/ {print $3}' "$report")"
non_success="$(awk '/Non-2xx responses:/ {print $3}' "$report")"
[[ "$failed" == "0" ]] || { echo "Load test failed: $failed requests failed" >&2; exit 1; }
[[ "$non_success" == "$requests" ]] || { echo "Expected $requests redirects, observed $non_success" >&2; exit 1; }
echo "Load test passed: $requests requests at concurrency $concurrency"
