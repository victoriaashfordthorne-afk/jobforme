-- =====================================================================================
-- JobForMe - Google sign-in without SMS: accounts created by Google have no phone number.
-- Forward migration (PostgreSQL).
--
-- NOT run automatically. Apply manually (after a backup) BEFORE deploying the application
-- version that creates Google accounts without a phone number. Production uses
-- ddl-auto=validate, which does not check NOT NULL, so without this script the first Google
-- sign-up would fail with a NOT NULL violation (and nothing else would be affected).
--
-- One change only: users.phone_number becomes optional. Existing rows, values, the unique
-- constraint uk_users_phone_number and every other column are unchanged. PostgreSQL allows any
-- number of NULLs in a UNIQUE column, so phone numbers that ARE present stay unique.
-- No INSERT, UPDATE or DELETE. One transaction.
-- =====================================================================================

BEGIN;
SET LOCAL lock_timeout = '5s';

ALTER TABLE public.users
    ALTER COLUMN phone_number DROP NOT NULL;

COMMIT;

-- Verification (read-only, after COMMIT):
--   SELECT is_nullable FROM information_schema.columns
--   WHERE table_schema = 'public' AND table_name = 'users' AND column_name = 'phone_number';   -- YES
