# Runbook: 5xx rate above 2 % (`LearnSphereApiErrorRateHigh`)

1. In Grafana (`LearnSphere — service health`) find the endpoint with errors:
   `topk(5, sum by (uri, status) (rate(http_server_requests_seconds_count{status=~"5.."}[5m])))`.
2. Search the logs for `Unhandled exception` in that window. Each line has a `traceId` and the stack trace; clients only see `INTERNAL_ERROR` with the same `traceId` (P0-09).
3. Common causes: the database is unavailable ([service-down.md](service-down.md)); the connection pool is exhausted ([high-latency.md](high-latency.md)); a bad deploy. The AI and YouTube endpoints degrade without a 5xx since W8-01…W8-04, so a 5xx there is a bug.
4. If a recent deploy is the cause, roll back to the previous image first, then investigate.
