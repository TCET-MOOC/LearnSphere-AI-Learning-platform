# Runbook: a service is down (`LearnSphereServiceDown`)

1. `curl -fsS http://<host>:8080/actuator/health/liveness` (backend) or port 8081 (payments). No answer means the process is down: check the container (`docker compose ps`, `docker compose logs --tail=200 backend` or `payments`).
2. Liveness up but readiness `DOWN` (`/actuator/health/readiness`): the database check is failing. Check PostgreSQL (`docker compose ps db`, connections, disk). Readiness includes `db` only.
3. Startup failing on Flyway: read the first `ERROR` in the log. Migrations are forward-only; never edit an applied migration, fix forward (CLAUDE.md; ADR-07).
4. Both services healthy but Prometheus still reports `up == 0`: the scrape is rejected. Check that `METRICS_TOKEN` on the service matches `/etc/prometheus/secrets/metrics-token` (a wrong token returns 404).
5. If the backend was down, run [failed-payment.md](failed-payment.md) §2 for every `stage=enroll` failure in the outage window.
