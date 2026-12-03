# Runbook: token or secret compromise

Use this when a user's session, a signing secret, a service key or a gateway credential may be in
someone else's hands. Contain first, then rotate, then look back. Record every step with its time
in the incident log.

## What a session is (W1-04, W1-05)

- **Access token:** JWT, 15 minutes, held in memory by the browser only; signed with `JWT_SECRET`
  (issuer `learnsphere`, audience `learnsphere-web`). The backend reloads the account on every
  request, so a `BLACKLISTED` account is refused at once, even with a valid token.
- **Refresh token:** opaque random string in an `HttpOnly` cookie (`Path=/api/auth`), 7 days,
  one row in `refresh_tokens` (`ACTIVE` → `ROTATED` on use). Replaying a rotated token revokes its
  whole family. Refresh tokens are **not** signed with `JWT_SECRET`; rotating the secret does not
  end them.

## 1. One account is compromised (stolen cookie, phished password)

1. **Contain:** Admin → Users → the account → **Blacklist**. Access stops on the next request, and
   every refresh token of the account is revoked (H-06), so un-blacklisting later does not revive
   the attacker's session.
2. **Recover the account:** the owner resets the password (`/forgot-password`, code handed over as
   in §1b after an identity check). A reset also
   revokes every session of the account (H-06). Then set the account back to `ACTIVE`.
3. **Look back:** Admin → Users → **Inspect** (recent ledger rows and audit trail); search logs for
   the user id since the suspected time (`traceId` links backend and payments lines).

## 1b. A user is locked out (no e-mail delivery yet)

Production never returns the reset code to the browser (H-06: that let anyone reset any account).
Until e-mail delivery exists, an administrator hands the code over after checking who is asking:

1. Confirm identity out of band (college e-mail thread, call-back to the number on record). Never
   on the strength of the request alone.
2. The user requests a reset on `/forgot-password` (the code is valid for 1 hour).
3. Read the newest unused code:
   ```bash
   docker compose exec -T db psql -U "$POSTGRES_USER" -d MOOC -c      "select t.token, t.expires_at from password_reset_tokens t join users u on u.user_id = t.user_id
      where u.email = '<email>' and not t.used and t.expires_at > now() order by t.id desc limit 1"
   ```
4. Give it to the user over the verified channel; they enter it with a new password. The reset ends
   every existing session of the account.

## 2. `JWT_SECRET` is leaked

Anyone with it can mint access tokens for any account, including admins.

1. Generate a new secret (≥ 32 random bytes, e.g. `openssl rand -base64 48`) and set it in the
   secret store for **both** services (backend and payments validate the same tokens).
2. Restart both: `docker compose up -d --wait backend payments`. Every outstanding access token
   is now invalid; users' browsers refresh silently with their cookie, so nobody is logged out.
3. If the leak may also have exposed the database, do §3 too.
4. **Side effect:** stored YouTube OAuth tokens are encrypted with a key derived from `JWT_SECRET`
   (`YouTubeTokenCipher`); after the rotation they cannot be decrypted. Teachers who publish to
   YouTube must reconnect their channel (`POST /api/teacher/media/youtube/connect`; there is no
   screen for it yet). Publishing jobs fail with a reason until then (`YouTubePublishProcessor`);
   nothing else is affected.

## 3. Database or backup leaked, or "log everyone out"

Refresh tokens are stored as issued (TRACKER §6), so a copy of `refresh_tokens` is a set of live
sessions. End them all:

```bash
docker compose exec -T db psql -U "$POSTGRES_USER" -d MOOC -c \
  "update refresh_tokens set status = 'REVOKED' where status = 'ACTIVE'"
```

Every user must sign in again within 15 minutes (when their access token expires). Then do §2
(the database also reveals password hashes and reset tokens: force a password reset for admins
and teachers first) and treat the backup copies the same way.

## 4. A service or gateway credential is leaked

| Secret | Who can misuse it | Rotate |
|---|---|---|
| `INTERNAL_API_KEY` | anyone can call `/internal/enroll` (enrol + ledger row for a real course price) | new value in **both** services' secret store, restart both together; check the ledger for rows without a matching Razorpay payment ([failed-payment.md](failed-payment.md) §1) |
| `RAZORPAY_KEY_SECRET` | forge payment signatures | regenerate in the Razorpay dashboard (Settings → API Keys), update the payments service, restart |
| `RAZORPAY_WEBHOOK_SECRET` | forge webhooks | change it in Razorpay (Webhooks) and the payments service together; restart |
| `YOUTUBE_CLIENT_SECRET` | impersonate the app to Google | reset in Google Cloud Console, update backend, restart; teachers stay connected |
| `METRICS_TOKEN` | read metrics | new value in backend, payments and the Prometheus scrape config |
| `POSTGRES_PASSWORD` | the database | `alter role … password …`, update both services, restart; then §3 |
| `NVIDIA_NIM_API_KEY` | AI usage billed to us | revoke in the NVIDIA console, update backend; AI degrades to "unavailable" meanwhile (W8-01) |

Every secret has no default (H-02, `NoDefaultSecretsTests`): a service started without one fails
or keeps the feature off, instead of falling back to a known value.

## 5. Close out

Write down: what leaked, how, when it was contained, what was rotated, which users were affected
and told. Add a test or alert if the leak could recur.
