-- =====================================================================================
-- JobForMe - rollback of 2026-12-09_google_accounts_without_phone.sql (PostgreSQL).
--
-- Refuses to run, changing nothing, while any account has no phone number (accounts created by
-- Google sign-in): those accounts must not be altered or deleted. No UPDATE and no DELETE.
-- =====================================================================================

BEGIN;
SET LOCAL lock_timeout = '5s';

DO $$
DECLARE
    without_phone bigint;
BEGIN
    SELECT COUNT(*) INTO without_phone FROM public.users WHERE phone_number IS NULL;
    IF without_phone > 0 THEN
        RAISE EXCEPTION 'Rollback refused: % account(s) have no phone number (Google sign-in). Roll back the code only.',
            without_phone;
    END IF;
END $$;

ALTER TABLE public.users
    ALTER COLUMN phone_number SET NOT NULL;

COMMIT;
