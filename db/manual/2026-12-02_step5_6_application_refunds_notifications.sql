-- =====================================================================================
-- JobForMe - Steps 5 and 6: application refunds and notification keys. Forward migration
-- (PostgreSQL).
--
-- NOT run automatically. Apply manually after a full backup, BEFORE deploying the
-- application that contains steps 5 and 6. See db/manual/README.md.
--
-- Additions only: 3 nullable columns, 1 foreign key, 1 unique constraint.
-- No INSERT, UPDATE or DELETE. One transaction: any failure leaves the database unchanged.
-- =====================================================================================

BEGIN;
SET LOCAL lock_timeout = '5s';

-- 0. Safety checks (abort without changing anything).
DO $$
BEGIN
    IF to_regclass('public.payment_operator_transaction_ids') IS NULL THEN
        RAISE EXCEPTION 'Aborted: apply the step 3 migration first.';
    END IF;

    IF NOT EXISTS (SELECT 1 FROM information_schema.columns
                   WHERE table_schema = 'public' AND table_name = 'refund_requests'
                     AND column_name = 'refund_operator_transaction_id') THEN
        RAISE EXCEPTION 'Aborted: apply the step 4 migration first.';
    END IF;
END $$;

-- 1. Step 5: link credit movements to the job application that caused them.
ALTER TABLE public.credit_transactions
    ADD COLUMN job_application_id bigint;

ALTER TABLE public.credit_transactions
    ADD CONSTRAINT fk_credit_transactions_job_application
        FOREIGN KEY (job_application_id) REFERENCES public.job_applications (id);

-- At most one JOB_APPLICATION debit and one REFUND per application (NULLs are not compared,
-- so older rows without a link are unaffected).
ALTER TABLE public.credit_transactions
    ADD CONSTRAINT uk_credit_transactions_application_type
        UNIQUE (job_application_id, transaction_type);

-- 2. Step 6: notification message key and parameters (JSON object of strings).
ALTER TABLE public.notifications
    ADD COLUMN message_key varchar(100),
    ADD COLUMN message_params varchar(2000);

COMMIT;
