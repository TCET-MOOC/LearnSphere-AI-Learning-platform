# On-call: first steps (one page)

Contain, then diagnose, then fix. Note every action with its time. Details are in the linked runbooks.

**Look first:** `docker compose ps` · `/actuator/health/readiness` on :8080 and :8081 · Grafana
"LearnSphere overview" · logs by `traceId` (`docker compose logs backend payments | grep <traceId>`).

| Situation | First five minutes | Then |
|---|---|---|
| **Student paid, not enrolled** (alert `LearnSpherePaidButNotEnrolled`, or a support ticket with a Razorpay payment id) | Find the payment id in payments logs (`stage=enroll`). Do **not** refund or insert ledger rows by hand. | Replay through `POST /internal/enroll` (idempotent per payment id): [failed-payment.md](failed-payment.md) §2 |
| **Checkout broken** (verification unavailable, signature failures) | Check `RAZORPAY_*` are set on the payments service and the backend is reachable from it. | [failed-payment.md](failed-payment.md) §3–4 |
| **Service down** | `docker compose ps`; `docker compose logs --tail 200 <service>`; restart once: `docker compose up -d --wait <service>`. | [service-down.md](service-down.md) |
| **Errors or slowness** | Grafana: error rate, p95, DB pool. Find the route and a `traceId`. | [high-error-rate.md](high-error-rate.md), [high-latency.md](high-latency.md) |
| **Database lost or corrupted** | **Stop writers:** `docker compose stop backend payments`. Find the latest good `pg_dump`. | Restore: [backup-restore.md](backup-restore.md) §2; then replay payments captured after the backup (§2.6) |
| **Bad release / migration failed** | Stop the new backend. A failed migration leaves the old schema (one transaction). | Roll back by restore + previous release: [migration-rehearsal.md](migration-rehearsal.md) §4 |
| **One account hijacked** | Admin → Users → **Blacklist** (cuts access now and revokes its sessions). | Password reset, reactivate, look back: [token-compromise.md](token-compromise.md) §1 |
| **User locked out** (forgot password) | Production does not show the reset code. Verify identity out of band first. | Hand over the code: [token-compromise.md](token-compromise.md) §1b |
| **`JWT_SECRET` leaked** | Rotate it in **both** services, restart both. Nobody is logged out. | YouTube reconnect side effect: [token-compromise.md](token-compromise.md) §2 |
| **Database/backup leaked** | Revoke every session: `update refresh_tokens set status='REVOKED' where status='ACTIVE'`. | Rotate `JWT_SECRET` and DB password: [token-compromise.md](token-compromise.md) §3 |
| **Service key / gateway secret leaked** | Rotate the secret where it is issued and in every service that uses it; restart together. | Table: [token-compromise.md](token-compromise.md) §4 |

**Never:** hand-edit the production schema · insert or delete ledger rows without the Razorpay
dashboard open · start a service with a default or empty secret · run the drill/rehearsal scripts
against production (they refuse a `prod` profile).

**Afterwards:** incident note (what, when, impact, actions, follow-up test or alert).
