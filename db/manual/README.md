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
