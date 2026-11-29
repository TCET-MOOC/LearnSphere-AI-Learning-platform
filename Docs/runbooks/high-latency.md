# Runbook: p95 above 1 s, or the database pool is saturated

Budget: catalogue, dashboard, player and media descriptors p95 < 1 s on seed data (`spec §7`, NFR-02).

1. The Grafana panel "Slowest endpoints (p95, 15 min)" shows the endpoint. Compare it with the baselines in TRACKER (for example catalogue search p95 45 ms over 300 courses, W8-05).
2. `hikaricp_connections_pending > 0`: requests are waiting for database connections. Look for long transactions (`pg_stat_activity` where `state <> 'idle'`, ordered by `query_start`) and for a traffic spike ("Requests per second").
3. Public catalogue, course detail and trending reads are cached for up to 60 s (NFR-03); a short spike right after many publishes or enrolments is expected while caches refill.
4. Do not add an index or a cache without a measured baseline (NFR-02); record the measurement in TRACKER with the fix.
