# Deploying JobForMe on Render

Nothing here has been deployed. Follow this list only when you decide to deploy.

Architecture:

| Part | Render service | Source |
|---|---|---|
| Spring Boot API (Java 21) | **Web Service**, runtime **Docker** | backend repository (`Dockerfile`, `render.yaml`) |
| Angular app | **Static Site** | frontend repository (`render.yaml`) |
| Database | **PostgreSQL** | created in Render |

The browser only talks to the Static Site. Its rewrite rules forward `/api/*`, `/oauth2/*` and
`/login/oauth2/*` to the backend, so the app and the API share one origin (no CORS problems, and
the Google sign-in cookie stays on the app's domain).

## 1. PostgreSQL

1. Create a Render PostgreSQL database (same region as the backend).
2. Initialise the **empty** database once with the complete schema:
   ```bash
   psql "<External Database URL from Render>" -v ON_ERROR_STOP=1 \
        -f db/schema/jobforme_initial_schema_postgresql.sql
   ```
   - The script creates every table, foreign key, unique constraint, CHECK constraint and index
     the entities need, in one transaction.
   - It **refuses to run** if the database already has JobForMe tables, so it can never touch
     existing data. It contains no DROP, DELETE, UPDATE or TRUNCATE.
   - The incremental scripts in `db/manual/` (steps 3 to 6) are only for upgrading an existing
     database created before those steps. A fresh database needs only this script.
3. The backend runs with `ddl-auto: validate`: it checks the schema at start-up and never changes it.

## 2. Backend Web Service

| Setting | Value |
|---|---|
| Runtime | Docker |
| Dockerfile path | `./Dockerfile` (repository root) |
| Build command / Start command | none: both are in the Dockerfile |
| Health check path | `/actuator/health` |
| Instance | at least 512 MB RAM |
| Auto-deploy | off until the first deployment is checked |

The container listens on Render's `PORT` (Spring: `server.port=${PORT:8080}`).

### Environment variables (backend)

| Variable | Required | Meaning |
|---|---|---|
| `SPRING_PROFILES_ACTIVE` | yes | `prod`. |
| `DB_URL` | yes | `jdbc:postgresql://<internal host>:5432/<database>` (from the database's **internal** address; Render's `postgres://…` URL is not a JDBC URL). |
| `DB_USERNAME`, `DB_PASSWORD` | yes | Database user and password (Render can link them from the database). |
| `JWT_SECRET` | yes | Random Base64, at least 44 characters: `openssl rand -base64 48`. |
| `FRONTEND_URL` | yes | `https://<frontend>.onrender.com`, no trailing slash. Used for CORS and for the Google sign-in return page. |
| `GOOGLE_CLIENT_ID`, `GOOGLE_CLIENT_SECRET` | yes | From Google Cloud (OAuth client "Web application"). The application does not start without them. |
| `GOOGLE_REDIRECT_URI` | yes in production | `https://<frontend>.onrender.com/login/oauth2/code/google` |
| `ADMIN_EMAIL`, `ADMIN_PHONE_NUMBER` | first start | The first administrator. An existing account is promoted only if **both** its email and its verified phone number match (emails are not verified, phone numbers are). |
| `ADMIN_PASSWORD` | to create the account, or with `ADMIN_RESET_PASSWORD` | 8 to 72 characters; no spaces at the start or end, no quotes around it, no line breaks (such values are refused). For an existing account it is ignored unless `ADMIN_RESET_PASSWORD=true`; the log warns when it differs from the stored password. Remove it once it has been applied. |
| `ADMIN_RESET_PASSWORD` | one start only | `true` replaces the existing administrator's password with `ADMIN_PASSWORD`, only if the account's email **and** verified phone match `ADMIN_EMAIL` and `ADMIN_PHONE_NUMBER`. Roles and data are untouched. Remove it (and `ADMIN_PASSWORD`) after that start. |
| `ADMIN_FULL_NAME` | optional | Name of a newly created administrator (default "Administrator"). |
| `PAYMENT_MTN_ACCOUNT_NAME`, `PAYMENT_MTN_ACCOUNT_NUMBER` | for MTN payments | Official MTN Mobile Money account (from Mbemnova). Empty = MTN unavailable (503). |
| `PAYMENT_ORANGE_ACCOUNT_NAME`, `PAYMENT_ORANGE_ACCOUNT_NUMBER` | for Orange payments | Official Orange Money account. Empty = Orange unavailable. |
| `PAYMENT_*_INSTRUCTIONS_FR`, `PAYMENT_*_INSTRUCTIONS_EN` | optional | Extra payment instructions shown to providers. |
| `TWILIO_ACCOUNT_SID`, `TWILIO_AUTH_TOKEN`, `TWILIO_FROM_NUMBER` | for registration | Twilio credentials and sending number (international format). All three enable SMS verification codes; without them, code requests answer 503. In Twilio, enable Cameroon under Messaging → Geo permissions; a trial account only delivers to numbers verified in Twilio. |
| `PORT` | set by Render | Do not set it yourself. |
| `JWT_EXPIRATION_MS` | optional | Default 1800000 (30 minutes). |

Never put these values in Git: enter them in Render's Environment tab.

## 3. Frontend Static Site

| Setting | Value |
|---|---|
| Build command | `npm ci && npm run build` |
| Publish directory | `dist/frontend/browser` |
| Environment | `NODE_VERSION=22` |
| Redirects/Rewrites (in this order) | `/api/*` → `https://<backend>.onrender.com/api/*` (Rewrite)<br>`/oauth2/*` → `https://<backend>.onrender.com/oauth2/*` (Rewrite)<br>`/login/oauth2/*` → `https://<backend>.onrender.com/login/oauth2/*` (Rewrite)<br>`/*` → `/index.html` (Rewrite) |

The app calls the API at `/api` on its own address; no API URL is compiled into the build.

## 4. Google sign-in on Render: how the cookie and the callback work

1. "Continue with Google" opens `https://<frontend>/oauth2/authorization/google`; the Static Site
   rewrites it to the backend, which redirects the browser to Google.
2. Google sends the browser back to `GOOGLE_REDIRECT_URI` = `https://<frontend>/login/oauth2/code/google`,
   also rewritten to the backend. The backend checks the `state` saved in its session, so the
   session cookie (`JSESSIONID`) must travel through the rewrite. It is set for the frontend's
   domain (the address the browser sees), `Secure`, `HttpOnly`, `SameSite=Lax`, 15-minute timeout.
3. The backend redirects to `FRONTEND_URL/auth/google/callback` with a one-time code (or
   `status=phone_required` / `status=link_required`, or an `error`). The JWT is never in a URL.
4. The Google session is never a login for the API: only the pending Google details are kept in it,
   for sign-up or account linking, and it is deleted when the user finishes.
5. An existing JobForMe account with the same email is linked to Google only after its password
   is entered (5 attempts). A matching email alone never links or signs in.

All four addresses (`FRONTEND_URL`, `GOOGLE_REDIRECT_URI`, the Google Cloud entries and the Static
Site rewrites) must use the same frontend domain. If you later add a custom domain, update all four.

## 5. Google Cloud (OAuth client, type "Web application")

Authorized JavaScript origins:
- `http://localhost:4200`
- `https://<frontend>.onrender.com`

Authorized redirect URIs:
- `http://localhost:4200/login/oauth2/code/google` (local: the Angular dev proxy forwards it to the backend)
- `https://<frontend>.onrender.com/login/oauth2/code/google`

## 6. After the first deployment (must be checked by hand)

1. `https://<backend>.onrender.com/actuator/health` returns `{"status":"UP"}`.
2. Email/password sign-in works through the frontend address.
3. The administrator can sign in and opens `/admin`; a customer is refused.
4. Google sign-in goes to Google and comes back signed in (this depends on Render's rewrite
   proxy passing the session cookie; it has not been tested on Render yet).
5. A sign-up code arrives by SMS (only with SMSPro configured and approved).
6. A test payment: start, submit the operator ID, admin confirmation, credits added.
