# Manual database scripts

The application has no migration tool. Development uses `ddl-auto: update` (Hibernate changes
the schema itself on startup) and production uses `ddl-auto: validate` (the application refuses
to start if a mapped column is missing). Schema changes for production are therefore applied
by hand, with the reviewed scripts in this folder, **before** deploying the code that needs them.

None of these scripts is run automatically.

## Step 3: manual payment confirmation

| File | Purpose |
|---|---|
| `2026-11-24_step3_manual_payments.sql` | Forward migration |
| `2026-11-24_step3_manual_payments_rollback.sql` | Rollback, last resort only |

Changes:

- `payments`: 5 nullable columns (`operator_transaction_id`, `proof_submitted_at`, `reviewed_at`,
  `reviewed_by`, `review_note`), foreign key `fk_payments_reviewed_by`, indexes
  `idx_payments_provider_created` and `idx_payments_status`.
- New table `payment_operator_transaction_ids`: permanent reservation of every operator
  transaction ID, unique per payment method (`uk_operator_txn_method_id`).
- `credit_transactions`: nullable `payment_id`, foreign key `fk_credit_transactions_payment`,
  unique `uk_credit_transactions_payment_type (payment_id, transaction_type)`.

### Applying to production

1. **Back up** the whole database, with data, in custom format:

   ```powershell
   & "C:\Program Files\PostgreSQL\18\bin\pg_dump.exe" --host=<host> --port=5432 --username=<user> --dbname=<database> --format=custom --password --file="jobforme-before-step3.dump"
   ```

2. **Test** on a copy first: restore the backup into a separate staging database
   (`pg_restore --dbname=<staging database> jobforme-before-step3.dump`), run the forward script
   there, then start the new application version against the staging copy and check it.
3. **Apply** in a quiet period:

   ```powershell
   & "C:\Program Files\PostgreSQL\18\bin\psql.exe" --host=<host> --username=<user> --dbname=<database> --password --set ON_ERROR_STOP=1 --file="db/manual/2026-11-24_step3_manual_payments.sql"
   ```

   The script runs in one transaction with `lock_timeout = 5s`: if a lock cannot be obtained,
   nothing is changed and it can simply be run again later.
4. **Verify** with `\d public.payments`, `\d public.payment_operator_transaction_ids` and
   `\d public.credit_transactions`.
5. **Then deploy** the application version containing step 3.
6. Review payments that are still `PENDING` from before step 3 (they have no transaction ID).

### Development database

With `ddl-auto: update`, starting the application with the step 3 code makes Hibernate add
the same columns, table and constraints to the development database by itself (the names are
declared in the entities and match this script). To keep the development database identical
to production, run the forward script on it first, after a backup.

### Rolling back

**Preferred: roll back the application code only and keep the schema.** Production validation
only checks the columns the code maps; the older code ignores the new nullable columns and the
new table.

The database rollback script destroys the permanent transaction-ID reservations, which must be
kept. Use it only as a last resort.

#### Before a database rollback

Export the data the rollback deletes (read-only commands):

```sql
\copy (SELECT * FROM public.payment_operator_transaction_ids ORDER BY id) TO 'step3-operator-transaction-ids.csv' WITH CSV HEADER
\copy (SELECT id, transaction_reference, operator_transaction_id, proof_submitted_at, reviewed_at, reviewed_by, review_note FROM public.payments WHERE operator_transaction_id IS NOT NULL OR reviewed_at IS NOT NULL ORDER BY id) TO 'step3-payment-reviews.csv' WITH CSV HEADER
\copy (SELECT id, payment_id, transaction_type FROM public.credit_transactions WHERE payment_id IS NOT NULL ORDER BY id) TO 'step3-credit-transaction-links.csv' WITH CSV HEADER
```

Then take a full backup (step 1 above) and run the rollback script with `psql` in the same way.

## Step 4: payment refunds

| File | Purpose |
|---|---|
| `2026-11-25_step4_precheck_readonly.sql` | Read-only inspection to run first (constraint names, duplicates, historical refunds) |
| `2026-11-25_step4_refunds.sql` | Forward migration |
| `2026-11-25_step4_refunds_rollback.sql` | Rollback, only for a database where step 4 was never used |

Changes (no existing row is inserted, updated or deleted):

- `refund_requests`: 10 nullable columns (`reviewed_by`, `cancelled_at`, `cancelled_by`,
  `cancellation_reason`, `completed_at`, `completed_by`, `refund_operator_transaction_id`,
  `refunded_amount`, `refunded_currency`, `completion_note`); foreign keys
  `fk_refund_requests_reviewed_by`, `fk_refund_requests_cancelled_by`,
  `fk_refund_requests_completed_by`; `uk_refund_requests_payment UNIQUE (payment_id)` (one refund
  request per payment, ever); the status CHECK widened with `CANCELLED`;
  `ck_refund_requests_completed_details` (`NOT VALID`: applies to rows written from now on);
  indexes `idx_refund_requests_status` and `idx_refund_requests_provider_created`.
- `payments`: nullable `refunded_at`.
- `payment_operator_transaction_ids`: the `source` CHECK widened with `REFUND_PAYOUT`, so refund
  payout IDs are reserved permanently per payment method like payment receipts.
- `credit_transactions`: no change (step 3 already allows one `REFUND` entry per payment).

The two CHECK constraints are found **by their column**, not by name: the migration stops with no
changes unless exactly one single-column CHECK exists on `refund_requests.refund_status` and on
`payment_operator_transaction_ids.source`. The helper function lives in `pg_temp` (this session
only) and is never stored in the schema.

### 1. Read-only pre-check

Two independent read-only guarantees: the session setting and the `READ ONLY` transaction.

```powershell
$env:PGOPTIONS = "-c default_transaction_read_only=on"
& "C:\Program Files\PostgreSQL\18\bin\psql.exe" --host=<host> --port=5432 --username=<user> --dbname=<database> --password --set ON_ERROR_STOP=1 --file="db/manual/2026-11-25_step4_precheck_readonly.sql" --output="jobforme-step4-precheck.txt"
Remove-Item Env:PGOPTIONS
```

Expected: query 1 shows `1` on both rows; queries 3 and 4 return no rows. If query 1 shows 0 or
more than 1, do not migrate; investigate first (the migration would stop safely anyway).

Query 4 lists refunds marked `COMPLETED` by the old code, which never reversed credits. They are
**never changed automatically**: the migration only counts them (`NOTICE`), and the application
refuses to complete them again (409). Any correction is a decision for an administrator, made
through an audited credit adjustment.

### 2. Apply

1. Full backup (`pg_dump --format=custom`, see step 3 above).
2. Test the forward script on a staging copy restored from that backup.
3. Apply in a quiet period with `psql --set ON_ERROR_STOP=1 --file=db/manual/2026-11-25_step4_refunds.sql`;
   note the `NOTICE` lines (historical refunds count, the CHECKs replaced).
4. Verify: `\d public.refund_requests`, `\d public.payment_operator_transaction_ids`, `\d public.payments`.
5. Then deploy the application with step 4.

**Development database:** `ddl-auto: update` adds columns, foreign keys, unique constraints and
indexes by itself, but **never changes CHECK constraints**. Run the forward script on the
development database (after a backup) before cancelling or completing refunds there; otherwise
those operations fail on the old CHECKs.

### 3. Rolling back

The rollback script refuses to run, changing nothing, if **any** step 4 history exists: cancelled
or completed refunds, any value in the new `refund_requests` columns, `payments.refunded_at`, any
`REFUND_PAYOUT` reservation, or any `REFUND` ledger entry linked to a payment. It contains no
`DELETE` or `UPDATE` and never touches `credit_transactions`, reservations or refund rows.

Once step 4 has been used, roll back the **application code only** and keep the schema. Money
effects (reversed credits, `REFUND` ledger entries, negative balances, `REFUNDED` payments) are
never undone.

## Steps 5 and 6: application refunds and notification keys

Script: `2026-12-02_step5_6_application_refunds_notifications.sql` (rollback:
`2026-12-02_step5_6_rollback.sql`). Apply after steps 3 and 4, after a full backup, **before**
deploying the application. Additions only:

| Table | Change |
|---|---|
| `credit_transactions` | `job_application_id bigint` (nullable), foreign key `fk_credit_transactions_job_application`, unique `uk_credit_transactions_application_type (job_application_id, transaction_type)` |
| `notifications` | `message_key varchar(100)`, `message_params varchar(2000)` (both nullable) |

```bash
pg_dump -Fc -d JobForMe_db -f jobforme_before_step5_6.dump
psql -d JobForMe_db -v ON_ERROR_STOP=1 -f 2026-12-02_step5_6_application_refunds_notifications.sql
```

The rollback refuses to run once any credit transaction is linked to an application or any
notification has a key; then roll back the code only. The development database
(`ddl-auto: update`) adds these columns by itself when the application starts.

## Administrator account

No endpoint can grant the ADMIN role. Set these environment variables before starting the
backend; at start-up the account with `ADMIN_EMAIL` becomes an administrator (created if it
does not exist). Running again changes nothing; an existing account keeps its password.

| Variable | Needed |
|---|---|
| `ADMIN_EMAIL` | always |
| `ADMIN_PHONE_NUMBER` | always, international format (`+2376…`). For an existing account it must be that account's verified phone number: email addresses are not verified, so the email alone never promotes an account. |
| `ADMIN_PASSWORD` | only to create a new account (8 to 72 characters) |
| `ADMIN_FULL_NAME` | optional (default "Administrator") |

Remove `ADMIN_PASSWORD` from the environment once the account exists.

## Step 7: SMS

There is no production SMS provider yet. Outside the `dev` profile, requesting a verification
code returns **503** and nothing is stored; the application logs an error at start-up. In
`dev`, the code is printed in the backend console. A provider failure also returns 503 (never
a false "OTP sent"). Adding a real provider means one new `SmsService` implementation and its
credentials in environment variables (never in `application.yml`).

## Frontend integration (done on 2 December 2026)

Items 1 to 6 below are now implemented in the Angular app (provider credits page, admin payments,
refunds and jobs pages). Translating notifications from `messageKey` is still optional: the app
shows the French `message`. Deployment: see `RENDER_DEPLOYMENT.md`; a new database is initialised
with `db/schema/jobforme_initial_schema_postgresql.sql`.

Original list:

1. Refund decision dialog: require a reason for **approval** as well as rejection
   (`frontend/src/app/features/admin/admin-pages.ts`, around lines 638–640). Approving without a
   reason now returns 400.
2. "Complete" action: show a form for the refund operator transaction ID, the amount (prefilled
   with the payment amount, read-only) and the currency (`XAF`), and send them as the JSON body of
   `PATCH /api/refunds/{id}/complete` (`frontend/src/app/core/api/api.ts` line 217 and
   `admin-pages.ts` around lines 646–649). A call without a body now returns 400.
3. `CANCELLED` status: add it to `RefundStatus` (`frontend/src/app/core/models/api.models.ts`
   line 19), to the status filter (`admin-pages.ts` line 622) and to the French and English
   translations (`frontend/i18n-src/01-common.json`, `refundStatus`).
4. Cancel action: a button on approved refunds with a required reason, calling
   `PATCH /api/refunds/{id}/cancel` with `{ "reason": "…" }`.
5. Display the new refund fields (completion details, cancellation reason), `refundedAt` on
   payments, and a negative credit balance with a "buy credits to apply again" message.
6. Steps 5 and 6: an admin "Delete job" action with a required reason
   (`DELETE /api/admin/jobs/{id}` with `{ "reason": "…" }`; 409 when a provider was accepted);
   handle 409 on the customer's own deletion; optionally translate notifications from
   `messageKey` and `messageParams` (French `message` stays available).
