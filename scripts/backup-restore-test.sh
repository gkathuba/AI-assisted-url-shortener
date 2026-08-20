#!/usr/bin/env bash
set -euo pipefail
source_port="${SOURCE_PORT:-18081}"
restore_port="${RESTORE_PORT:-18082}"
report="${1:-evidence/validation/backup-restore.txt}"
test_root="$(mktemp -d)"
source_dir="$test_root/source"; restore_dir="$test_root/restore"; log_file="$test_root/service.log"
mkdir -p "$source_dir" "$restore_dir" "$(dirname "$report")"
stop_service() { if [[ -n "${service_pid:-}" ]]; then kill "$service_pid" 2>/dev/null || true; wait "$service_pid" 2>/dev/null || true; unset service_pid; fi; }
cleanup() { stop_service; rm -rf "$test_root"; }
trap cleanup EXIT
start_service() {
  local port="$1"; local database="$2"
  PORT="$port" DATABASE_URL="jdbc:h2:file:$database" java -jar target/url-shortener-1.0.0.jar >"$log_file" 2>&1 & service_pid=$!
  for _ in {1..60}; do if curl --fail --silent "http://localhost:$port/actuator/health/readiness" >/dev/null; then return; fi; sleep 0.5; done
  exit 1
}
start_service "$source_port" "$source_dir/shortener"
curl --fail --silent -X POST "http://localhost:$source_port/api/v1/links" -H 'Content-Type: application/json' -d '{"url":"https://example.com/restored","customAlias":"restored_link"}' >/dev/null
stop_service
cp "$source_dir/shortener.mv.db" "$restore_dir/shortener.mv.db"
start_service "$restore_port" "$restore_dir/shortener"
restored_destination="$(curl --fail --silent "http://localhost:$restore_port/api/v1/links/restored_link" | sed -n 's/.*"destination":"\([^"]*\)".*/\1/p')"
[[ "$restored_destination" == "https://example.com/restored" ]] || exit 1
printf '%s\n' 'Validation date: 2026-08-19' 'Method: stopped H2 cold copy into clean restore directory' 'Source create: passed' 'Restored startup: passed' 'Restored alias lookup: passed' "Restored destination: $restored_destination" >"$report"
echo "Backup/restore test passed"
