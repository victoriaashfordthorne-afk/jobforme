-- =====================================================================================
-- JobForMe - Step 4 ROLLBACK. Only for a database where step 4 was NEVER used.
--
-- No INSERT, UPDATE or DELETE; never touches credit_transactions, reservations or refund rows.
-- Refuses to run (changing nothing) if any step 4 financial history exists.
-- Once step 4 has been used, roll back the APPLICATION CODE ONLY and keep this schema:
-- production validation only checks the columns the code maps, so older code runs fine.
-- =====================================================================================

BEGIN;
SET LOCAL lock_timeout = '5s';

-- 0. Guard: any step 4 history means the schema must stay.
DO $$
DECLARE
    history text := '';
BEGIN
    IF EXISTS (SELECT 1 FROM public.refund_requests
               WHERE refund_status = 'CANCELLED'
                  OR reviewed_by IS NOT NULL OR cancelled_at IS NOT NULL OR cancelled_by IS NOT NULL
                  OR cancellation_reason IS NOT NULL OR completed_at IS NOT NULL OR completed_by IS NOT NULL
                  OR refund_operator_transaction_id IS NOT NULL OR refunded_amount IS NOT NULL
                  OR refunded_currency IS NOT NULL OR completion_note IS NOT NULL) THEN
        history := history || ' refund decisions, cancellations or completions;';
    END IF;
    IF EXISTS (SELECT 1 FROM public.payments WHERE refunded_at IS NOT NULL) THEN
        history := history || ' refunded payments;';
    END IF;
    IF EXISTS (SELECT 1 FROM public.payment_operator_transaction_ids WHERE source = 'REFUND_PAYOUT') THEN
        history := history || ' refund payout reservations;';
    END IF;
    IF EXISTS (SELECT 1 FROM public.credit_transactions
               WHERE transaction_type = 'REFUND' AND payment_id IS NOT NULL) THEN
        history := history || ' REFUND ledger entries;';
    END IF;
    IF history <> '' THEN
        RAISE EXCEPTION 'Rollback refused, nothing changed. Step 4 financial history exists:% Roll back the application code only.', history;
    END IF;
END $$;

-- Same session-only helper as the forward script.
CREATE FUNCTION pg_temp.drop_single_column_check(tbl regclass, col name) RETURNS void
LANGUAGE plpgsql AS $$
DECLARE
    found_names text[];
    found_definition text;
BEGIN
    SELECT array_agg(c.conname::text ORDER BY c.conname), min(pg_get_constraintdef(c.oid))
      INTO found_names, found_definition
    FROM pg_constraint c
    JOIN pg_attribute a ON a.attrelid = c.conrelid AND a.attname = col AND NOT a.attisdropped
    WHERE c.conrelid = tbl
      AND c.contype = 'c'
      AND c.conkey = ARRAY[a.attnum];

    IF found_names IS NULL OR cardinality(found_names) <> 1 THEN
        RAISE EXCEPTION 'Aborted: expected exactly one CHECK constraint on %.%, found: %',
            tbl, col, COALESCE(array_to_string(found_names, ', '), 'none');
    END IF;

    RAISE NOTICE 'Replacing CHECK % on %.%: %', found_names[1], tbl, col, found_definition;
    EXECUTE format('ALTER TABLE %s DROP CONSTRAINT %I', tbl, found_names[1]);
END $$;

-- 1. Narrow the source CHECK back (re-validates rows; fails if any REFUND_PAYOUT row exists).
SELECT pg_temp.drop_single_column_check('public.payment_operator_transaction_ids', 'source');
ALTER TABLE public.payment_operator_transaction_ids
    ADD CONSTRAINT payment_operator_transaction_ids_source_check
        CHECK (source IN ('PROVIDER_SUBMISSION', 'ADMIN_CORRECTION'));

-- 2. Reached only when the guard found no history: these columns are empty, so no data is lost.
ALTER TABLE public.payments DROP COLUMN refunded_at;

DROP INDEX public.idx_refund_requests_provider_created;
DROP INDEX public.idx_refund_requests_status;

-- Created by the forward script under this exact name; aborts if it is missing.
ALTER TABLE public.refund_requests DROP CONSTRAINT ck_refund_requests_completed_details;

-- Narrow the status CHECK back (re-validates rows; fails if any CANCELLED row exists).
SELECT pg_temp.drop_single_column_check('public.refund_requests', 'refund_status');
ALTER TABLE public.refund_requests
    ADD CONSTRAINT refund_requests_refund_status_check
        CHECK (refund_status IN ('PENDING', 'APPROVED', 'REJECTED', 'COMPLETED'));

ALTER TABLE public.refund_requests
    DROP CONSTRAINT uk_refund_requests_payment,
    DROP CONSTRAINT fk_refund_requests_completed_by,
    DROP CONSTRAINT fk_refund_requests_cancelled_by,
    DROP CONSTRAINT fk_refund_requests_reviewed_by;

ALTER TABLE public.refund_requests
    DROP COLUMN completion_note,
    DROP COLUMN refunded_currency,
    DROP COLUMN refunded_amount,
    DROP COLUMN refund_operator_transaction_id,
    DROP COLUMN completed_by,
    DROP COLUMN completed_at,
    DROP COLUMN cancellation_reason,
    DROP COLUMN cancelled_by,
    DROP COLUMN cancelled_at,
    DROP COLUMN reviewed_by;

COMMIT;
