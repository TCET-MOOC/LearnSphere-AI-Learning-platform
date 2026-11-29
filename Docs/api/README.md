# LearnSphere API reference (OpenAPI)

Machine-readable API contracts for both services, generated from the running code. Don't edit
these files by hand. Regenerate them using the steps below.

| File | Service | Operations | Live document (dev) |
|---|---|---|---|
| [`openapi-backend.json`](openapi-backend.json) | Main backend, port 8080 | 256 in 13 groups (28 public, 1 internal) | `http://localhost:8080/v3/api-docs`, Swagger UI at `/swagger-ui.html` |
| [`openapi-payments.json`](openapi-payments.json) | Razorpay payments service, port 8081 | 4 (Orders, Webhooks) | `http://localhost:8081/v3/api-docs`, Swagger UI at `/swagger-ui.html` |

Both live endpoints are turned off in the `prod` profile (`springdoc.api-docs.enabled=false` in
each service's `application-prod.properties`). Production serves no API docs. These snapshots are the reference.

## Reading the documents

- **Browser:** serve this folder and open [`index.html`](index.html), a Redoc viewer with a
  switch between the two services:
  ```bash
  cd Docs/api && python -m http.server 8090
  # then open http://localhost:8090/
  ```
  Opening the HTML file directly from disk (`file://`) doesn't work, because browsers block loading the JSON that way.
- **Swagger UI with "Try it out":** run the stack and open `/swagger-ui.html` on either port.
  Log in through `POST /api/auth/login`, copy the `accessToken` into **Authorize → bearerAuth**,
  then call the protected endpoints.
- **Client generation:** any OpenAPI 3 generator can produce a client, for example
  `npx @openapitools/openapi-generator-cli generate -i Docs/api/openapi-backend.json -g typescript-angular -o /tmp/client`.

## What the documents show

- **Groups (tags):** each backend operation belongs to one functional group (Auth & session,
  Courses & catalogue, Assessments, Commerce & reports and so on) rather than to a Java class name.
  The mapping lives in `learnsphere-backend/.../Config/OpenApiReferenceCustomizer.java`.
- **Security matches `SecurityConfig`:**
  - Bearer token (`bearerAuth`, the 15-minute access token) is the default.
  - Public operations show an empty `security: []`. Examples: login, the catalogue, the course page and outline, instructor profiles, certificate verification, preview playback.
  - `/internal/**` uses `internalKey` (`X-Internal-Key`, sent together with `X-Service-Id`).
  - The Razorpay webhook is public but signed with the `X-Razorpay-Signature` header.
- **Errors:** failures use `application/problem+json` (`Problem` schema); paged lists use
  `PageResponse`. See `Docs/plan/api-catalogue.md` for permissions and cache policy per endpoint.
  That catalogue remains the planning source. These files are the generated contract.
- **Not documented:** test-profile fakes, such as the payments `simulate-success` simulation, are
  removed from the payments document. `PaymentsOpenApiDocumentTests` checks this.

## Regenerating

Each suite writes its document to `target/openapi.json`:

```bash
cd learnsphere-backend && ./mvnw test -Dtest='OpenApiDocument*'
cd learnsphere-payments-service && ./mvnw test -Dtest=PaymentsOpenApiDocumentTests
```

Then copy the two documents here, pretty-printed and with the local server URL:

```bash
python - <<'EOF'
import json
for src, dst, url in [
    ("learnsphere-backend/target/openapi.json", "Docs/api/openapi-backend.json", "http://localhost:8080"),
    ("learnsphere-payments-service/target/openapi.json", "Docs/api/openapi-payments.json", "http://localhost:8081"),
]:
    d = json.load(open(src, encoding="utf-8"))
    d["servers"] = [{"url": url, "description": "Local development"}]
    open(dst, "w", encoding="utf-8", newline="\n").write(json.dumps(d, indent=2, ensure_ascii=False) + "\n")
EOF
```

CI uploads both generated documents on every run (artifacts `openapi-document` and
`openapi-document-payments`). The build fails if either one isn't generated. Refresh these snapshots whenever an endpoint changes.

**Guard tests:**
- `OpenApiDocumentQualityTests` checks that every operation has a summary and a described group, and that the security shown matches `SecurityConfig`.
- `PaymentsOpenApiDocumentTests` checks the payments service's title, tags and security, that the webhook is public, and that no test fake appears.
