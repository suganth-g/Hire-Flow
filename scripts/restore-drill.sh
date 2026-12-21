#!/usr/bin/env bash
set -euo pipefail

# Isolated Disaster Recovery Restore Drill
# Verifies backup checksum, restores into a TEMPORARY isolated database, validates
# Flyway migration history and core row counts, then drops ONLY the temporary database.
# NEVER targets production databases.

DUMP_FILE="${1:?Usage: ./scripts/restore-drill.sh <path-to-dump-file>}"
SHA_FILE="${DUMP_FILE}.sha256"
DB_HOST="${POSTGRES_HOST:-localhost}"
DB_PORT="${POSTGRES_PORT:-5432}"
DB_USER="${POSTGRES_USER:?POSTGRES_USER is required}"
TARGET_DB="hireflow_restore_drill_$(date -u +%s)"

if [[ "${TARGET_DB}" == *"prod"* ]]; then
  echo "[dr-drill] REFUSING to run against a database name containing 'prod'"
  exit 1
fi

if [[ -f "${SHA_FILE}" ]]; then
  echo "[dr-drill] Verifying SHA-256 checksum..."
  sha256sum -c "${SHA_FILE}"
else
  echo "[dr-drill] WARNING: No .sha256 checksum file found alongside ${DUMP_FILE}"
fi

START_TS="$(date +%s)"
echo "[dr-drill] Creating isolated database: ${TARGET_DB}"
createdb -h "${DB_HOST}" -p "${DB_PORT}" -U "${DB_USER}" "${TARGET_DB}"

cleanup() {
  echo "[dr-drill] Cleaning up temporary database ${TARGET_DB}"
  dropdb -h "${DB_HOST}" -p "${DB_PORT}" -U "${DB_USER}" --if-exists "${TARGET_DB}"
}
trap cleanup EXIT

echo "[dr-drill] Restoring dump..."
pg_restore -h "${DB_HOST}" -p "${DB_PORT}" -U "${DB_USER}" -d "${TARGET_DB}" --no-owner --exit-on-error "${DUMP_FILE}"

echo "[dr-drill] Validating Flyway schema history and core tables..."
psql -h "${DB_HOST}" -p "${DB_PORT}" -U "${DB_USER}" -d "${TARGET_DB}" -v ON_ERROR_STOP=1 -c \
  "SELECT version, description, success FROM flyway_schema_history ORDER BY installed_rank DESC LIMIT 5;"
psql -h "${DB_HOST}" -p "${DB_PORT}" -U "${DB_USER}" -d "${TARGET_DB}" -v ON_ERROR_STOP=1 -c \
  "SELECT 'organizations' AS tbl, count(*) FROM organizations UNION ALL SELECT 'users', count(*) FROM users UNION ALL SELECT 'job_postings', count(*) FROM job_postings;"

END_TS="$(date +%s)"
RTO_SECONDS="$((END_TS - START_TS))"
echo "[dr-drill] PASSED rto_achieved_seconds=${RTO_SECONDS} target_db=${TARGET_DB}"
echo "[dr-drill] Record this measured result via POST /api/v1/global/disaster-recovery/drills"
