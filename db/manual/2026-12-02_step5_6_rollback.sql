-- =====================================================================================
-- JobForMe - Steps 5 and 6: guarded rollback (PostgreSQL).
--
-- Refuses to run, changing nothing, as soon as any row uses the new columns: those rows are
-- financial history (credit refunds) or user notifications and must not be lost. In that
-- case roll back the application code only and keep the columns.
-- No DELETE and no UPDATE.
-- =====================================================================================

BEGIN;
SET LOCAL lock_timeout = '5s';

DO $$
DECLARE
    linked_credits bigint;
    keyed_notifications bigint;
BEGIN
    SELECT COUNT(*) INTO linked_credits FROM public.credit_transactions WHERE job_application_id IS NOT NULL;
    SELECT COUNT(*) INTO keyed_notifications FROM public.notifications
        WHERE message_key IS NOT NULL OR message_params IS NOT NULL;

    IF linked_credits > 0 OR keyed_notifications > 0 THEN
        RAISE EXCEPTION 'Rollback refused: % credit transaction(s) linked to applications and % notification(s) with a key exist. Roll back the code only.',
            linked_credits, keyed_notifications;
    END IF;
END $$;

ALTER TABLE public.notifications
    DROP COLUMN message_params,
    DROP COLUMN message_key;

ALTER TABLE public.credit_transactions
    DROP CONSTRAINT uk_credit_transactions_application_type;

ALTER TABLE public.credit_transactions
    DROP CONSTRAINT fk_credit_transactions_job_application;

ALTER TABLE public.credit_transactions
    DROP COLUMN job_application_id;

COMMIT;
