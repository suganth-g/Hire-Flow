# HireFlow — Monitoring, Incident Response & Backup / Restore Guide

## 1. Operational Monitoring

Accessible strictly to `ADMIN` role via `/admin` (Platform Operations Console) and API endpoints:
- `GET /actuator/health/liveness` & `GET /actuator/health/readiness`: Public Kubernetes/Docker probes.
- `GET /api/v1/platform/health?record=true`: Live probes across PostgreSQL (`SELECT 1`), Redis socket, Storage write check, AI circuit breaker, Judge0 `/about`, LiveKit TCP, SMTP TCP, Payment gateway config, plus JVM memory/CPU/uptime and active WebSocket room counts.
- `GET /api/v1/platform/metrics`: Real request totals, 4xx/5xx error rate %, average and p95 latencies, recent non-PII 5xx error correlation IDs (`X-Correlation-ID`), and historical probe logs.

Never log credentials, Authorization headers, JWTs, or payment secrets (`logging.pattern.console` includes `%X{correlationId}`).

## 2. Incident Response Workflow

1. **Detection**: Alert triggered by probe `DOWN`/`DEGRADED` status, rising 5xx error rate, or customer escalation.
2. **Declare Incident** (`POST /api/v1/platform/incidents`): Set `severity` (`CRITICAL`, `HIGH`, `MEDIUM`, `LOW`), `ownerEmail`, and `customerImpact`.
3. **Investigate & Log Timeline** (`POST /api/v1/platform/incidents/{id}/events`): Correlate backend logs using `X-Correlation-ID`.
4. **Mitigate & Resolve** (`PUT /api/v1/platform/incidents/{id}`): Record `recoveryActions`, `postIncidentReport`, and transition status to `MONITORING` then `RESOLVED`.

## 3. PostgreSQL Backup & Restore Drill

**Automated Logical Backup (non-destructive):**
```bash
docker compose -f docker-compose.prod.yml exec -T postgres \
  pg_dump -U "$POSTGRES_USER" -Fc "$POSTGRES_DB" > "hireflow-backup-$(date +%F).dump"
```

**Verified Restore (into isolated target database):**
```bash
createdb -h localhost -U hireflow hireflow_restore_verify
pg_restore -h localhost -U hireflow -d hireflow_restore_verify --no-owner hireflow-backup-YYYY-MM-DD.dump
```

Always validate Flyway `flyway_schema_history` checksums after restoration before routing production traffic.
