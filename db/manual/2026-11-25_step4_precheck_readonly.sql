-- =====================================================================================
-- JobForMe - Step 4 READ-ONLY pre-check. Contains only SELECT statements.
-- Runs in a READ ONLY transaction that is rolled back; it cannot change anything.
-- Run it with PGOPTIONS="-c default_transaction_read_only=on" as well (see README).
-- Prerequisite: the step 3 schema is present.
-- =====================================================================================

BEGIN TRANSACTION READ ONLY;

-- 1. What the migration's helper would find: exactly one single-column CHECK per target column.
--    Expected: single_column_checks = 1 on both rows.
SELECT t.tbl::text AS table_name,
       t.col AS column_name,
       COUNT(c.oid) AS single_column_checks,
       string_agg(c.conname::text, ', ') AS constraint_names,
       string_agg(pg_get_constraintdef(c.oid), ' | ') AS definitions
FROM (VALUES ('public.refund_requests'::regclass, 'refund_status'::name),
             ('public.payment_operator_transaction_ids'::regclass, 'source'::name)) AS t(tbl, col)
JOIN pg_attribute a ON a.attrelid = t.tbl AND a.attname = t.col AND NOT a.attisdropped
LEFT JOIN pg_constraint c ON c.conrelid = t.tbl AND c.contype = 'c' AND c.conkey = ARRAY[a.attnum]
GROUP BY t.tbl, t.col
ORDER BY 1;

-- 2. Every CHECK and UNIQUE constraint on the two tables, with its columns.
SELECT c.conrelid::regclass AS table_name,
       c.conname AS constraint_name,
       CASE c.contype WHEN 'c' THEN 'CHECK' WHEN 'u' THEN 'UNIQUE' END AS type,
       (SELECT string_agg(a.attname::text, ', ' ORDER BY a.attnum)
        FROM pg_attribute a
        WHERE a.attrelid = c.conrelid AND a.attnum = ANY (c.conkey)) AS columns,
       pg_get_constraintdef(c.oid) AS definition
FROM pg_constraint c
WHERE c.conrelid IN ('public.refund_requests'::regclass, 'public.payment_operator_transaction_ids'::regclass)
  AND c.contype IN ('c', 'u')
ORDER BY 1, 2;

-- 3. Payments with more than one refund request. Expected: no rows.
SELECT payment_id, COUNT(*) AS requests
FROM public.refund_requests
GROUP BY payment_id
HAVING COUNT(*) > 1;

-- 4. Refunds already COMPLETED without a REFUND ledger entry (historical; never changed automatically).
SELECT rr.id AS refund_id, rr.payment_id, p.transaction_reference, p.amount, p.credits_to_receive,
       p.payment_status, rr.provider_profile_id, pp.credits_balance, rr.reviewed_at
FROM public.refund_requests rr
JOIN public.payments p ON p.id = rr.payment_id
JOIN public.provider_profiles pp ON pp.id = rr.provider_profile_id
WHERE rr.refund_status = 'COMPLETED'
  AND NOT EXISTS (SELECT 1 FROM public.credit_transactions ct
                  WHERE ct.payment_id = rr.payment_id AND ct.transaction_type = 'REFUND')
ORDER BY rr.id;

-- 5. Row counts by status (context only).
SELECT refund_status, COUNT(*) FROM public.refund_requests GROUP BY refund_status ORDER BY 1;
SELECT source, COUNT(*) FROM public.payment_operator_transaction_ids GROUP BY source ORDER BY 1;

ROLLBACK;
