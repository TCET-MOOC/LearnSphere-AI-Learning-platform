-- V31__payment_ledger_integrity.sql
-- H-05 ships M-07 (PLAN.md §8; A-21): ledger integrity on the existing `payments` table.
-- "One ledger row per gateway payment id" (CLAUDE.md) becomes a database guarantee.
--
-- 1. Check what cannot be resolved safely and stop with a report (nothing is changed):
--    - conflicting duplicates: one gateway_payment_id on rows that differ in user, course, amount,
--      status or order id (which purchase is real needs a person and the Razorpay dashboard);
--    - rows missing user_id, course_id or amount;
--    - rows with amount <= 0.
--    Runbook: Docs/runbooks/migration-rehearsal.md §3.
-- 2. Resolve exact duplicates (same gateway payment id, user, course, amount, status, order id;
--    only the timestamps may differ): keep the earliest row (lowest id). No table references
--    payments.id, so the removed rows carry no dependants.
-- 3. Normalise the status vocabulary (PENDING -> CREATED, SUCCESS -> PAID; FAILED unchanged).
-- 4. Constraints: UNIQUE gateway_payment_id (NULLs allowed: an unpaid order has none), NOT NULL
--    user_id/course_id/amount, CHECK amount > 0, CHECK status, index (status, paid_at).
--
-- PostgreSQL runs this file in one transaction: a failed check leaves the schema at V30.

DO $$
DECLARE
    conflicting bigint;
    missing     bigint;
    nonpositive bigint;
    duplicates  bigint;
    problems    text := '';
BEGIN
    SELECT count(*) INTO conflicting FROM (
        SELECT gateway_payment_id
        FROM payments
        WHERE gateway_payment_id IS NOT NULL
        GROUP BY gateway_payment_id
        HAVING count(DISTINCT concat_ws('|', coalesce(user_id::text, '-'), coalesce(course_id::text, '-'),
                                        coalesce(amount::text, '-'), coalesce(status, '-'),
                                        coalesce(gateway_order_id, '-'))) > 1
    ) d;

    SELECT count(*) INTO missing FROM payments WHERE user_id IS NULL OR course_id IS NULL OR amount IS NULL;
    SELECT count(*) INTO nonpositive FROM payments WHERE amount <= 0;

    IF conflicting > 0 THEN
        problems := problems || format(' %s gateway payment id(s) with conflicting duplicate rows;', conflicting);
    END IF;
    IF missing > 0 THEN
        problems := problems || format(' %s row(s) missing user_id, course_id or amount;', missing);
    END IF;
    IF nonpositive > 0 THEN
        problems := problems || format(' %s row(s) with amount <= 0;', nonpositive);
    END IF;
    IF problems <> '' THEN
        RAISE EXCEPTION 'M-07 ledger check failed:% resolve them first (Docs/runbooks/migration-rehearsal.md §3)', problems;
    END IF;

    SELECT count(*) INTO duplicates
    FROM payments p
    WHERE EXISTS (SELECT 1 FROM payments q WHERE q.gateway_payment_id = p.gateway_payment_id AND q.id < p.id);
    RAISE NOTICE 'M-07: removing % exact duplicate ledger row(s)', duplicates;
END $$;

DELETE FROM payments p
USING payments q
WHERE p.gateway_payment_id = q.gateway_payment_id
  AND p.id > q.id;

ALTER TABLE payments DROP CONSTRAINT IF EXISTS payments_status_check;
UPDATE payments SET status = 'CREATED' WHERE status = 'PENDING';
UPDATE payments SET status = 'PAID' WHERE status = 'SUCCESS';
ALTER TABLE payments ADD CONSTRAINT payments_status_check CHECK (status IN ('CREATED', 'PAID', 'FAILED'));

ALTER TABLE payments ALTER COLUMN user_id SET NOT NULL;
ALTER TABLE payments ALTER COLUMN course_id SET NOT NULL;
ALTER TABLE payments ALTER COLUMN amount SET NOT NULL;
ALTER TABLE payments ADD CONSTRAINT payments_amount_positive CHECK (amount > 0);
ALTER TABLE payments ADD CONSTRAINT payments_gateway_payment_id_key UNIQUE (gateway_payment_id);

CREATE INDEX IF NOT EXISTS idx_payments_status_paid_at ON payments (status, paid_at);
