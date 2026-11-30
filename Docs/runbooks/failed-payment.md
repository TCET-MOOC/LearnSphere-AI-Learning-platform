# Runbook: a payment failed

Use this when a learner reports "I paid but have no access", or when a payment alert fires.

## 1. Find the failure

Every failure in the payments service writes one log line and increments one counter:

```
payment_failure stage=<stage> order_id=<razorpay order> payment_id=<razorpay payment> reason=<code>
learnsphere_payment_failures_total{stage="<stage>"}
```

| `stage` | Meaning | Money taken? |
|---|---|---|
| `create_order` | The Razorpay order could not be created | No |
| `verify_config` | `RAZORPAY_KEY_SECRET` missing; verification fails closed | Possibly (the gateway captured; we could not verify) |
| `verify_signature` | The checkout callback signature did not match | No (treated as forged) |
| `gateway_failed` | Razorpay reported `payment.failed` (webhook); `reason` is the gateway error code | No |
| `webhook_signature` | The webhook signature did not match | No |
| `webhook_error` | The webhook could not be processed | Unknown: check §2 |
| `enroll` | Payment captured, but `POST /internal/enroll` on the backend failed | **Yes: the learner has no access** |

Search the payments logs for the learner's order or payment id (from the Razorpay dashboard or the learner's receipt):

```
payment_failure .* order_id=order_XXXX
```

Take the `traceId` of that line and search **both** services' logs for it; the backend side of the same checkout carries the same `traceId`.

## 2. `stage=enroll` (paid, not enrolled): critical

1. Confirm the payment is captured in the payments database (`learnsphere_payments`):
   ```sql
   SELECT o.razorpay_order_id, o.user_id, o.course_id, o.amount, o.status, p.razorpay_payment_id, p.status
   FROM orders o JOIN payments p ON p.order_id = o.id
   WHERE o.razorpay_order_id = 'order_XXXX';
   ```
   Expect `orders.status = PAID` and `payments.status = CAPTURED`.
2. Check the backend ledger and enrolment (database `MOOC`):
   ```sql
   SELECT * FROM payments WHERE gateway_payment_id = 'pay_XXXX';
   SELECT * FROM enrollments WHERE user_id = <user_id> AND course_id = <course_id>;
   ```
3. Read the `reason` and the backend log lines with the same `traceId`:
   - `internal_enroll: ResourceAccessException` (or a connection error): the backend was down or unreachable from the payments service. Check `MAIN_BACKEND_URL` and [service-down.md](service-down.md).
   - `internal_enroll_status: 401`: `INTERNAL_API_KEY` differs between the two services.
   - `internal_enroll_status: <other>`: read the backend log line for the same `traceId`.
4. After fixing the cause, replay the enrolment. `/internal/enroll` is idempotent per gateway payment id and recomputes the price itself, ignoring `amount` (W6-05), so a replay cannot double-charge or double-enrol. Run it from inside the network (the endpoint must not be public):
   ```bash
   curl -sS -X POST "$MAIN_BACKEND_URL/internal/enroll" \
     -H "X-Internal-Key: $INTERNAL_API_KEY" -H "X-Service-Id: payments-service" \
     -H "Content-Type: application/json" -H "X-Request-Id: replay-pay_XXXX" \
     -d '{"userId": <user_id>, "courseId": <course_id>, "orderId": "order_XXXX", "paymentId": "pay_XXXX", "amount": <rupees>}'
   ```
5. Confirm the `enrollments` row exists and the learner sees the course under My Courses, then reply to the learner.

What the learner saw (H-02): when the enrolment call fails, the verify endpoint answers `202` with `status: ENROLLMENT_PENDING`, and the course page says the payment is received and the enrolment is still being confirmed. It polls the real enrolment for a minute, then asks the learner to refresh later or contact support with the payment ID. It never claims an enrolment that did not happen.

## 3. `verify_config`, `create_order`, `webhook_error`: checkout broken

- `verify_config`: set `RAZORPAY_KEY_SECRET` on the payments service and restart. Payments captured in the meantime are recorded by the `payment.captured` webhook if `RAZORPAY_WEBHOOK_SECRET` is set; otherwise treat each one as §2.
- `create_order` with `reason=razorpay_orders_api: …`: check `RAZORPAY_KEY_ID`/`RAZORPAY_KEY_SECRET` and the Razorpay status page. No money is taken.
- `webhook_error`: read the stack trace with the same `traceId`, then run §2 steps 1–2 for the payment ids in that window.

## 4. `verify_signature`, `webhook_signature`: signature failures

- A few per day: forged or replayed callbacks; no action (nothing is stored and the order stays `CREATED`).
- A burst right after a deploy or key rotation: the key secret or webhook secret is wrong. Compare the configured secrets with the Razorpay dashboard and restart.

## 5. Close out

Record the order id, payment id, stage, cause and fix in the incident log. For `stage=enroll`, list every affected payment id and confirm each replay.
