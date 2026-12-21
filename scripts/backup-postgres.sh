#!/usr/bin/env bash
set -euo pipefail

# Non-destructive PostgreSQL logical backup with SHA-256 checksum & optional GPG encryption.
# Usage: POSTGRES_DB=hireflow POSTGRES_USER=hireflow ./scripts/backup-postgres.sh [output_dir]

OUT_DIR="${1:-./backups}"
DB_HOST="${POSTGRES_HOST:-localhost}"
DB_PORT="${POSTGRES_PORT:-5432}"
DB_NAME="${POSTGRES_DB:?POSTGRES_DB is required}"
DB_USER="${POSTGRES_USER:?POSTGRES_USER is required}"
RETENTION_DAYS="${BACKUP_RETENTION_DAYS:-30}"
TS="$(date -u +%Y%m%dT%H%M%SZ)"
DUMP_FILE="${OUT_DIR}/hireflow-${DB_NAME}-${TS}.dump"

mkdir -p "${OUT_DIR}"

echo "[backup] Starting non-destructive pg_dump for ${DB_NAME} -> ${DUMP_FILE}"
pg_dump -h "${DB_HOST}" -p "${DB_PORT}" -U "${DB_USER}" -Fc --no-owner --no-privileges "${DB_NAME}" > "${DUMP_FILE}"

sha256sum "${DUMP_FILE}" > "${DUMP_FILE}.sha256"
SIZE_BYTES="$(wc -c < "${DUMP_FILE}")"
CHECKSUM="$(awk '{print $1}' "${DUMP_FILE}.sha256")"

if [[ -n "${BACKUP_GPG_RECIPIENT:-}" ]]; then
  echo "[backup] Encrypting backup for recipient ${BACKUP_GPG_RECIPIENT}"
  gpg --yes --batch --encrypt -r "${BACKUP_GPG_RECIPIENT}" -o "${DUMP_FILE}.gpg" "${DUMP_FILE}"
  rm -f "${DUMP_FILE}"
  echo "[backup] Encrypted backup ready: ${DUMP_FILE}.gpg"
fi

echo "[backup] Pruning local backups older than ${RETENTION_DAYS} days"
find "${OUT_DIR}" -name "hireflow-${DB_NAME}-*.dump*" -mtime +"${RETENTION_DAYS}" -delete

echo "[backup] COMPLETED size_bytes=${SIZE_BYTES} sha256=${CHECKSUM}"
echo "[backup] Next: register metadata via POST /api/v1/global/disaster-recovery/backups and run scripts/restore-drill.sh in an isolated DB."
