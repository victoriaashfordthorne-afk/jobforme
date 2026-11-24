-- =====================================================================================
-- JobForMe - Step 3 ROLLBACK (LAST RESORT ONLY)
--
-- WARNING: this deletes the permanent reservation history of operator transaction IDs,
-- the administrator review data (reviewer, date, notes) and the links between credit
-- ledger entries and payments. Credits already added stay in the balances and the ledger;
-- only their link to the payment is lost.
--
-- Preferred rollback: roll back the APPLICATION CODE ONLY and keep this schema. Production
-- validation only checks that the columns the code maps exist; the older code ignores the
-- added nullable columns and the new table, so no database change is needed.
--
-- If this script must still be run, FIRST export the data it destroys (see README.md,
-- "Before a database rollback"), and take a full backup.
-- =====================================================================================

BEGIN;

SET LOCAL lock_timeout = '5s';

ALTER TABLE public.credit_transactions DROP CONSTRAINT IF EXISTS uk_credit_transactions_payment_type;
ALTER TABLE public.credit_transactions DROP CONSTRAINT IF EXISTS fk_credit_transactions_payment;
ALTER TABLE public.credit_transactions DROP COLUMN IF EXISTS payment_id;

DROP TABLE IF EXISTS public.payment_operator_transaction_ids;

DROP INDEX IF EXISTS public.idx_payments_status;
DROP INDEX IF EXISTS public.idx_payments_provider_created;

ALTER TABLE public.payments DROP CONSTRAINT IF EXISTS fk_payments_reviewed_by;

ALTER TABLE public.payments
    DROP COLUMN IF EXISTS review_note,
    DROP COLUMN IF EXISTS reviewed_by,
    DROP COLUMN IF EXISTS reviewed_at,
    DROP COLUMN IF EXISTS proof_submitted_at,
    DROP COLUMN IF EXISTS operator_transaction_id;

COMMIT;
