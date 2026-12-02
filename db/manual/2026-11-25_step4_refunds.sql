-- =====================================================================================
-- JobForMe - Step 4: payment refunds. Forward migration (PostgreSQL).
--
-- NOT run automatically. Apply manually after a full backup and the read-only pre-check
-- (2026-11-25_step4_precheck_readonly.sql), BEFORE deploying the step 4 application.
-- See db/manual/README.md for the complete procedure.
--
-- No INSERT, UPDATE or DELETE: adds columns, constraints and indexes, and widens two CHECKs.
-- Runs in one transaction: any failure leaves the database exactly as it was.
-- =====================================================================================

BEGIN;
SET LOCAL lock_timeout = '5s';

-- 0. Safety checks (abort without changing anything) and a read-only count.
DO $$
DECLARE
    duplicates text;
    legacy_completed integer;
BEGIN
    IF to_regclass('public.payment_operator_transaction_ids') IS NULL THEN
        RAISE EXCEPTION 'Step 4 aborted: apply the step 3 migration first.';
    END IF;

    SELECT string_agg(payment_id::text, ', ') INTO duplicates
    FROM (SELECT payment_id FROM public.refund_requests GROUP BY payment_id HAVING COUNT(*) > 1) d;
    IF duplicates IS NOT NULL THEN
        RAISE EXCEPTION 'Step 4 aborted: payments with more than one refund request: %. Resolve them first (see README).', duplicates;
    END IF;

    SELECT COUNT(*) INTO legacy_completed
    FROM public.refund_requests rr
    WHERE rr.refund_status = 'COMPLETED'
      AND NOT EXISTS (SELECT 1 FROM public.credit_transactions ct
                      WHERE ct.payment_id = rr.payment_id AND ct.transaction_type = 'REFUND');
    RAISE NOTICE 'Refunds already COMPLETED without a credit reversal (left unchanged, review manually): %', legacy_completed;
END $$;

-- Session-only helper: drops the single CHECK constraint whose only column is <col> on <tbl>.
-- Aborts the whole transaction unless exactly one such constraint exists.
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

-- 1. refund_requests: decision, cancellation and completed money refund
ALTER TABLE public.refund_requests
    ADD COLUMN reviewed_by bigint,
    ADD COLUMN cancelled_at timestamp(6) without time zone,
    ADD COLUMN cancelled_by bigint,
    ADD COLUMN cancellation_reason character varying(1000),
    ADD COLUMN completed_at timestamp(6) without time zone,
    ADD COLUMN completed_by bigint,
    ADD COLUMN refund_operator_transaction_id character varying(100),
    ADD COLUMN refunded_amount numeric(12,2),
    ADD COLUMN refunded_currency character varying(3),
    ADD COLUMN completion_note character varying(1000);

ALTER TABLE public.refund_requests
    ADD CONSTRAINT fk_refund_requests_reviewed_by  FOREIGN KEY (reviewed_by)  REFERENCES public.users(id),
    ADD CONSTRAINT fk_refund_requests_cancelled_by FOREIGN KEY (cancelled_by) REFERENCES public.users(id),
    ADD CONSTRAINT fk_refund_requests_completed_by FOREIGN KEY (completed_by) REFERENCES public.users(id),
    ADD CONSTRAINT uk_refund_requests_payment UNIQUE (payment_id);

-- 2. Status CANCELLED: replace the status CHECK with a superset; existing rows are re-validated.
SELECT pg_temp.drop_single_column_check('public.refund_requests', 'refund_status');
ALTER TABLE public.refund_requests
    ADD CONSTRAINT refund_requests_refund_status_check
        CHECK (refund_status IN ('PENDING', 'APPROVED', 'REJECTED', 'COMPLETED', 'CANCELLED'));

-- 3. COMPLETED refunds written from now on must carry their completion details.
--    NOT VALID: existing rows are neither checked nor changed.
ALTER TABLE public.refund_requests
    ADD CONSTRAINT ck_refund_requests_completed_details
        CHECK (refund_status <> 'COMPLETED'
               OR (completed_at IS NOT NULL AND completed_by IS NOT NULL
                   AND refund_operator_transaction_id IS NOT NULL
                   AND refunded_amount IS NOT NULL AND refunded_currency IS NOT NULL))
        NOT VALID;

CREATE INDEX idx_refund_requests_status ON public.refund_requests (refund_status);
CREATE INDEX idx_refund_requests_provider_created ON public.refund_requests (provider_profile_id, created_at DESC);

-- 4. payments: when the money was returned
ALTER TABLE public.payments ADD COLUMN refunded_at timestamp(6) without time zone;

-- 5. Refund payout IDs reserved permanently, per payment method: widen the source CHECK.
SELECT pg_temp.drop_single_column_check('public.payment_operator_transaction_ids', 'source');
ALTER TABLE public.payment_operator_transaction_ids
    ADD CONSTRAINT payment_operator_transaction_ids_source_check
        CHECK (source IN ('PROVIDER_SUBMISSION', 'ADMIN_CORRECTION', 'REFUND_PAYOUT'));

COMMIT;

-- Verification after COMMIT (read-only):
--   \d public.refund_requests
--   \d public.payment_operator_transaction_ids
--   \d public.payments
