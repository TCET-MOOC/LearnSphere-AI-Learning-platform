# LearnSphere runbooks (W8-08)

**On call? Start with [on-call.md](on-call.md)** — first steps for every incident on one page (H-06).

Each alert in `ops/prometheus/alerts.yml` links to one of these pages.

| Alert | Severity | Runbook |
|---|---|---|
| `LearnSpherePaidButNotEnrolled` | critical | [failed-payment.md](failed-payment.md) §2 |
| `LearnSpherePaymentVerificationUnavailable` | critical | [failed-payment.md](failed-payment.md) §3 |
| `LearnSpherePaymentSignatureFailures` | warning | [failed-payment.md](failed-payment.md) §4 |
| `LearnSphereServiceDown` | critical | [service-down.md](service-down.md) |
| `LearnSphereApiErrorRateHigh` | warning | [high-error-rate.md](high-error-rate.md) |
| `LearnSphereApiLatencyHigh`, `LearnSphereDbPoolSaturated` | warning | [high-latency.md](high-latency.md) |

Not alert-driven:

| Situation | Runbook |
|---|---|
| Database lost or corrupted; restore drill (W8-09) | [backup-restore.md](backup-restore.md) |
| Release with a schema migration; rehearsal and rollback (H-05) | [migration-rehearsal.md](migration-rehearsal.md) |
| Stolen session, leaked secret or key, leaked database (H-06) | [token-compromise.md](token-compromise.md) |

## Shared facts

- **Logs** are JSON (logstash encoder) and every line has `traceId`. A client may send `X-Request-Id`; otherwise the service generates one and returns it as `X-Trace-Id`. The payments service forwards the trace id to the backend (`AppConfig` RestTemplate interceptor), so one checkout has one `traceId` in both services' logs.
- **Metrics** are at `/actuator/prometheus` on both services and need `Authorization: Bearer $METRICS_TOKEN` (unset means closed: 404). Scrape config: `ops/prometheus/prometheus.yml`. Dashboard: `ops/grafana/learnsphere-overview.json` (import into Grafana and pick the Prometheus data source).
- **Health:** `/actuator/health`, `/actuator/health/readiness` (includes the database) and `/actuator/health/liveness`; no details are exposed.
- **Databases:** backend `MOOC` (ledger table `payments`, `enrollments`); payments service `learnsphere_payments` (`orders`, `payments`).
