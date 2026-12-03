-- H-05 migration rehearsal: production-like volume on a V30 `MOOC` database.
-- Used only by scripts/migration-rehearsal.sh on a disposable stack. Run with
--   psql -v ON_ERROR_STOP=1 -v scale=<n> -f prod-like-data.sql
-- scale 1 ≈ 20 000 users, 400 courses, 60 000 enrolments, 50 000 ledger rows.
-- PLAN.md §5 sizes the first college cohort; the ledger shape mirrors what the retired simulated
-- checkout (PENDING orders without a gateway payment id) and /internal/enroll (SUCCESS rows) wrote,
-- plus exact duplicate deliveries of one captured payment — the case V31 resolves.

\set users      (20000 * :scale)
\set teachers   (200 * :scale)
\set courses    (400 * :scale)
\set paid       (40000 * :scale)
\set pending    (8000 * :scale)
\set failed     (1500 * :scale)
\set dupes      (150 * :scale)

BEGIN;

INSERT INTO users (email, full_name, password, status, created_at, royalty_balance, leaderboard_points)
SELECT 'rehearsal.teacher' || g || '@learnsphere.test', 'Rehearsal Teacher ' || g, '{noop}x', 'ACTIVE',
       now() - (g % 365) * interval '1 day', 0, 0
FROM generate_series(1, :teachers) g;

INSERT INTO users (email, full_name, password, status, created_at, royalty_balance, leaderboard_points)
SELECT 'rehearsal.student' || g || '@learnsphere.test', 'Rehearsal Student ' || g, '{noop}x',
       CASE WHEN g % 97 = 0 THEN 'FLAGGED' ELSE 'ACTIVE' END,
       now() - (g % 365) * interval '1 day', 0, g % 500
FROM generate_series(1, :users) g;

CREATE TEMP TABLE r_teachers AS
SELECT row_number() OVER (ORDER BY user_id) AS n, user_id FROM users WHERE email LIKE 'rehearsal.teacher%';
CREATE TEMP TABLE r_students AS
SELECT row_number() OVER (ORDER BY user_id) AS n, user_id FROM users WHERE email LIKE 'rehearsal.student%';

INSERT INTO courses (title, description, status, price, teacher_id, created_at)
SELECT 'Rehearsal course ' || g, 'Production-like rehearsal data', 'LIVE',
       CASE WHEN g % 4 = 0 THEN 0 ELSE 299 + (g % 7) * 100 END,
       (SELECT user_id FROM r_teachers WHERE n = 1 + (g % :teachers)),
       now() - (g % 200) * interval '1 day'
FROM generate_series(1, :courses) g;

CREATE TEMP TABLE r_courses AS
SELECT row_number() OVER (ORDER BY id) AS n, id, price FROM courses WHERE title LIKE 'Rehearsal course %';
CREATE TEMP TABLE r_paid_courses AS
SELECT row_number() OVER (ORDER BY id) AS n, id, price FROM r_courses WHERE price > 0;

-- Captured payments, one gateway payment id each (what /internal/enroll wrote).
INSERT INTO payments (user_id, course_id, amount, currency, status, gateway_order_id, gateway_payment_id, created_at, paid_at)
SELECT s.user_id, c.id, c.price, 'INR', 'SUCCESS', 'order_r' || g, 'pay_r' || g,
       now() - (g % 300) * interval '1 day', now() - (g % 300) * interval '1 day' + interval '2 minutes'
FROM generate_series(1, :paid) g
JOIN r_students s ON s.n = 1 + (g % :users)
JOIN r_paid_courses c ON c.n = 1 + ((g * 7) % (SELECT count(*) FROM r_paid_courses));

-- Abandoned orders from the retired simulated checkout: no gateway payment id.
INSERT INTO payments (user_id, course_id, amount, currency, status, gateway_order_id, gateway_payment_id, created_at)
SELECT s.user_id, c.id, c.price, 'INR', 'PENDING', 'order_p' || g, NULL, now() - (g % 300) * interval '1 day'
FROM generate_series(1, :pending) g
JOIN r_students s ON s.n = 1 + ((g * 3) % :users)
JOIN r_paid_courses c ON c.n = 1 + ((g * 5) % (SELECT count(*) FROM r_paid_courses));

INSERT INTO payments (user_id, course_id, amount, currency, status, gateway_order_id, gateway_payment_id, created_at)
SELECT s.user_id, c.id, c.price, 'INR', 'FAILED', 'order_f' || g, NULL, now() - (g % 300) * interval '1 day'
FROM generate_series(1, :failed) g
JOIN r_students s ON s.n = 1 + ((g * 11) % :users)
JOIN r_paid_courses c ON c.n = 1 + ((g * 13) % (SELECT count(*) FROM r_paid_courses));

-- Exact duplicate deliveries of captured payments (same ids, user, course, amount, status).
INSERT INTO payments (user_id, course_id, amount, currency, status, gateway_order_id, gateway_payment_id, created_at, paid_at)
SELECT user_id, course_id, amount, currency, status, gateway_order_id, gateway_payment_id, created_at + interval '1 second', paid_at
FROM payments WHERE status = 'SUCCESS' ORDER BY id LIMIT :dupes;

-- Enrolments: every captured purchase, plus free-course learners.
INSERT INTO enrollments (user_id, course_id, role, enrolled_at)
SELECT DISTINCT user_id, course_id, 'STUDENT', min(paid_at) OVER (PARTITION BY user_id, course_id)
FROM payments WHERE status = 'SUCCESS' AND gateway_order_id LIKE 'order_r%'
ON CONFLICT DO NOTHING;

INSERT INTO enrollments (user_id, course_id, role, enrolled_at)
SELECT s.user_id, c.id, 'STUDENT', now() - (g % 300) * interval '1 day'
FROM generate_series(1, :users) g
JOIN r_students s ON s.n = g
JOIN r_courses c ON c.n = 1 + ((g * 17) % (SELECT count(*) FROM r_courses))
WHERE c.price = 0
ON CONFLICT DO NOTHING;

COMMIT;

ANALYZE users;
ANALYZE courses;
ANALYZE payments;
ANALYZE enrollments;
