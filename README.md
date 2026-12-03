# Database migrations

- Use filenames such as V1__create_users.sql.
- Separate the version and description with two underscores.
- Give each versioned migration a unique, increasing version.
- Never edit a migration already applied to a shared database.
- Make subsequent schema changes through new migrations.
- Write SQL compatible with MariaDB 11.8

# API validation and errors

Request and response DTO properties use snake_case JSON names. Unknown JSON
properties are rejected. Future controllers should accept dedicated DTOs using
`@Valid @RequestBody`; apply Jakarta constraints to the DTO fields. Do not expose
JPA entities or include credentials in DTO `toString()` implementations or logs.
Signup uses dedicated request/response DTOs; future endpoints should do the same.

Controller errors use `application/problem+json`, with standard `type`, `title`,
`status`, and `detail` fields plus a stable `code`. Validation failures also include
an `errors` array containing `field`, `code`, and a safe `message`:

```json
{
  "type": "urn:learningq:error:validation-failed",
  "title": "Bad Request",
  "status": 400,
  "detail": "One or more request fields are invalid.",
  "code": "VALIDATION_FAILED",
  "errors": [
    {"field": "email", "code": "INVALID_EMAIL", "message": "Enter a valid email address."}
  ]
}
```

Clients should use codes rather than parsing messages. Main codes are:

| Code | Meaning |
| --- | --- |
| `VALIDATION_FAILED` | Request-body or method-parameter constraints failed (400). |
| `MALFORMED_REQUEST` | Missing body, malformed JSON, invalid JSON types or unknown fields (400). |
| `INVALID_PARAMETER` | Request parameter could not be converted (400). |
| `REQUEST_FAILED` | Other framework request errors; the HTTP status and headers are preserved. |
| `INTERNAL_ERROR` | Server error; exception details are not exposed. |

Field codes are `REQUIRED`, `INVALID_EMAIL`, `INVALID_SIZE`, `INVALID_FORMAT`,
`INVALID_PASSWORD`, and `INVALID_VALUE`. Error messages come from a fixed allowlist rather than validator
messages, exception messages or rejected values. Future custom constraints use
`INVALID_VALUE` until explicitly assigned a safe public code/message.

MVC validation tests disable filters only in their test configuration and register
test-only endpoints; security configuration tests run with the real filters enabled.

# Security baseline

GET `/api/v1/auth/csrf`, POST `/api/v1/auth/signup` and
POST `/api/v1/auth/verify-email` and POST `/api/v1/auth/resend-verification`
are permitted anonymously.
All other routes are denied, including for authenticated callers,
until explicit permissions are added with each feature. Form login, HTTP Basic,
default logout, and saved-request caching are disabled. CSRF stays enabled.

Security failures use the same `application/problem+json` structure as controller
errors, via dedicated filter handlers:

| HTTP status | Code | Meaning |
| --- | --- | --- |
| 401 | `AUTHENTICATION_REQUIRED` | Authentication is required. |
| 403 | `ACCESS_DENIED` | An authenticated caller lacks route permission. |
| 403 | `CSRF_INVALID` | The CSRF token is missing or invalid, even for an anonymous caller. |

Responses have `Cache-Control: no-store`, contain no request values or exception
details, and do not redirect to HTML login/error pages. A valid CSRF token does not
grant authorization; after passing CSRF, an anonymous write to an unlisted route
receives 401, while an authenticated write receives 403.

GET `/api/v1/auth/csrf` returns HTTP 200 with `Cache-Control: no-store`:

```json
{"token": "generated-request-token", "header_name": "X-CSRF-TOKEN"}
```

Retain the session cookie returned by the server and send it with the token in the
named header on POST/PATCH/DELETE requests. Tokens from another session, or sent
without the original session, fail. Fetching a token does not log in the caller or
grant route permission. Re-fetching in an existing session does not invalidate its
previously returned tokens. Spring masks request tokens, so their strings can
differ between fetches even when they correspond to the same stored session token.

Sessions now use shared MariaDB storage through Spring Session JDBC (milestone 13).
An application restart does not discard valid persisted sessions. An expired session
requires a new CSRF token and session. Fetch a fresh token after login/logout once
those features are added. The session cookie is named `SESSION` with path `/`.
For local HTTP clients, set `SESSION_COOKIE_SECURE=false`; retain secure cookies
for production HTTPS. Keep CSRF tokens and cookies out of logs and URLs.

Manual local check (application running on port 8080):

```sh
curl -i -c /tmp/learningq-dev-cookies.txt http://localhost:8080/api/v1/auth/csrf
```

The cookie file contains session credentials; remove it when finished. Signup is
one of the permitted write endpoints and still requires the matching session and CSRF
header. Security tests also submit the returned token to a denied route: 401 after
passing CSRF demonstrates token acceptance without granting route permission.
Missing/wrong-session tokens produce 403 `CSRF_INVALID`.

Run the API and unit tests without database credentials:

```sh
./mvnw -Dtest=SecurityConfigTests,ApiExceptionHandlerTests,UserTests,EmailNormalizerTests test
```

For full verification including MariaDB repository tests, set the development/test
database environment variables (`DB_URL`, `DB_USERNAME`, `DB_PASSWORD`) and run
`./mvnw verify`.

# Password encoding and policy

Use `PasswordService.encodeNewPassword(rawPassword)` for new or changed passwords,
and `PasswordService.matches(rawPassword, storedHash)` for verification. Never pass
raw passwords to the user entity or repository. Signup uses these components;
the login endpoint is deferred to its own milestone.

New passwords must contain 8 to 128 Unicode code points, including at least one
uppercase letter and one special character. Special characters are Unicode
punctuation or symbols, such as `!`, `@`, `#`, currency symbols or emoji. Uppercase
Unicode letters also qualify. Spaces are preserved and count toward length, but
whitespace, control characters and combining marks do not satisfy the special
character rule. Lowercase letters and digits are not mandatory.

This is the user's selected signup policy for lower signup friction; the composition
rules do not guarantee password strength or replace compromised-password checks
and rate limiting. No trimming, case conversion, Unicode normalization or truncation
occurs. Malformed Unicode is rejected to prevent replacement-character collisions.
Hash verification only bounds input and checks the stored hash; it does not reapply
new-password composition rules, so existing accounts remain able to authenticate.
The API returns the fixed `INVALID_PASSWORD` field code with the current policy
description for password validation failures, without echoing submitted values.

`PasswordConfig` registers Spring Security's `Argon2PasswordEncoder` using Argon2id
with a 16-byte random salt, 32-byte hash, 19 MiB memory, two iterations and one lane.
The stored PHC string includes the algorithm, version, parameters and salt. It fits
the existing `password_hash VARCHAR(255)` column; no migration is required. Encoding
the same password twice produces independently salted hashes.

Bouncy Castle `bcprov-jdk18on` 1.86 supplies Argon2's runtime implementation. Its
version is pinned explicitly because this Boot parent does not manage it.

References: [Spring password storage](https://docs.spring.io/spring-security/reference/7.0/features/authentication/password-storage.html),
[OWASP Argon2id guidance](https://cheatsheetseries.owasp.org/cheatsheets/Password_Storage_Cheat_Sheet.html),
[Bouncy Castle releases](https://www.bouncycastle.org/download/bouncy-castle-java/).
Benchmark hashing on the intended deployment hardware before public release.

Deferred to milestone 23: choose and implement a compromised-password checker
before exposing account registration publicly. Length acceptance alone does not
establish password strength or detect common/compromised passwords.

Password tests run without database variables:

```sh
./mvnw -Dtest=PasswordPolicyTests,PasswordServiceTests test
```

# Account registration (milestone 8)

`SignupRequest` accepts `email`, `password`, and optional `display_name`. Its record
constructor trims the delivery email and supplied display name, but leaves the
password untouched. Validation requires a nonblank, valid printable-ASCII email
of at most 254 characters, the shared 8-128-code-point password policy (one uppercase
letter and one special character required), and an
optional nonblank display name of at most 80 Unicode code points. Its `toString()`
redacts all request fields. Password failures use `INVALID_PASSWORD`; the custom
display-name constraint uses the safe `INVALID_VALUE` fallback.

`RegistrationService.register` validates again at the service boundary, normalizes
the account identifier with `EmailNormalizer`, and hashes the password for both new
and duplicate submissions. It then invokes a separate `UserRegistrationWriter`
bean, whose `@Transactional` method creates and flushes an unverified user with time
from the injectable UTC `Clock`. No password or profile of an existing account is
updated. No authentication is established. Milestone 10 now adds token issuance
and an email delivery attempt after the account transaction commits.

The coordinator uses `Propagation.NEVER` to reject ambient transactions. An email
unique-constraint failure can therefore be handled only after the writer's own
transaction has rolled back. Only MariaDB duplicate-key errors naming
`uq_users_email_normalized` are treated as duplicates; other integrity/database
failures propagate. The returned `SignupResponse` is always the same generic
message for successful new/duplicate requests. Equal hash work reduces a timing
discrepancy; it does not guarantee identical response times or replace rate limits.

`AuthController` exposes POST `/api/v1/auth/signup` with `@Valid @RequestBody`.
Only this exact POST route is permitted by the signup-specific security rule; CSRF remains
enabled. No new migration is required.

After fetching GET `/api/v1/auth/csrf`, keep its session cookie and send the returned
token using its `header_name` when posting JSON:

```json
{
  "email": "learner@example.com",
  "password": "Example passphrase!",
  "display_name": "Learner"
}
```

`display_name` may be omitted or null. A valid new or duplicate signup returns HTTP
202 with `Cache-Control: no-store` and exactly this response:

```json
{"message":"Your signup request has been processed."}
```

The response does not confirm account existence, return account data, or claim an
email was sent. Signup leaves the account unverified and does not log in the
caller. Verification email delivery is described under milestone 10 below. Invalid fields
return 400 `VALIDATION_FAILED`; missing/malformed JSON and unknown fields return
400 `MALFORMED_REQUEST`. Missing, invalid, or mismatched-session CSRF tokens return
403 `CSRF_INVALID` before registration runs. Unexpected database failures remain
server errors rather than being reported as successful registration.

Run DTO, coordinator, and HTTP/security tests without a database:

```sh
./mvnw -Dtest=SignupRequestTests,RegistrationServiceTests,AuthControllerTests test
```

With the development/test MariaDB variables set, test actual transaction rollback,
concurrent case-variant signups, and persisted hashes/timestamps:

```sh
./mvnw -Dtest=RegistrationPersistenceTests,AuthControllerPersistenceTests test
```

These persistence tests exercise real commits rather than enclosing each test in
a rollback transaction. They generate unique test email addresses and delete only
their own accounts afterward. Run them against the designated development/test
database. HTTP persistence tests run the actual MVC handlers, security filters,
registration service, and database together, including simultaneous signups from
different sessions. Full checks remain `./mvnw verify`.

# Authentication tokens (milestone 9)

`V2__create_auth_tokens.sql` adds token UUIDs, a cascading user foreign key,
purpose constraint, unique 32-byte SHA-256 hashes, UTC microsecond timestamps,
and indexes for account/purpose and expiry. The existing V1 migration is unchanged.
Flyway applies V2 on the next application startup against the configured database.

`AuthTokenService.issue(userId, TokenPurpose)` locks the user row, expires earlier
unused tokens for the same purpose, and inserts a fresh token within one
transaction. It joins an existing transaction so later signup integration can
commit the account and token together. Database errors roll back replacement too.
Token consumption acquires the same user lock. Future credential operations must
also acquire this lock before rechecking or modifying token state.

`AuthTokenGenerator` generates 32 cryptographically random bytes and encodes them
as unpadded URL-safe Base64. Only the SHA-256 digest is persisted. Issuance returns
an internal `IssuedToken(rawToken, expiresAt)` with a redacted `toString()`; never
log its raw value or deliver it before the transaction commits. Replaced tokens
are expired, while `used_at` stays null because they were not consumed.

Token lifetimes default to 24 hours for verification and 30 minutes for reset.
Override `AUTH_VERIFICATION_TTL` / `AUTH_RESET_TTL`, or the corresponding
`app.auth.verification-ttl` / `app.auth.reset-ttl` properties, using values such as
`24h` and `30m`. Both must be at least 1ms; invalid settings fail at startup.

`AuthTokenService.consume(rawToken, expectedPurpose)` returns the owning user UUID
only after atomically marking a valid token used. It rejects malformed, unknown,
wrong-purpose, expired (including exact expiry), replaced, or already-used tokens
with the same `InvalidAuthTokenException`, without including the token in the
message. It does not trim inputs. After locating the account by hash, it locks the
user and reads the clock, then performs a conditional database UPDATE checking
purpose, expiry and unused status. Exactly one updated row is required. This
uses current database state rather than trusting an earlier transaction snapshot
or a cached token entity, so concurrent submissions cannot both consume a token.

Consumption uses `Propagation.MANDATORY`: call it from a different Spring-managed
service's writable `@Transactional` method, and make the account change in that
same transaction. Calling without a transaction fails. If the account change
fails or the caller rolls back, consumption rolls back and the token remains
usable. Do not catch and suppress token failures inside that transaction. Bulk
token updates flush pending changes but keep the user's managed entity attached;
previously loaded token entities may be stale and must not authorize operations.

Milestone 10 below connects issuance to signup and email delivery. Milestone 11
adds public email verification and maps `InvalidAuthTokenException` to a generic
400 `INVALID_AUTH_TOKEN`. Password-reset endpoints remain pending. CSRF handling
is unchanged. No login is established by issuance or consumption.

Run generation, issuance, and configuration tests without database credentials:

```sh
./mvnw -Dtest=AuthTokenGeneratorTests,AuthTokenServiceTests,AuthTokenPropertiesTests test
```

With the designated development/test MariaDB environment configured, run:

```sh
./mvnw -Dtest=AuthTokenPersistenceTests test
```

The persistence tests cover mappings, same-purpose replacement, purpose isolation,
outer-transaction rollback, concurrent issuance, and cascading deletion. They
create random test accounts and remove only those accounts. These tests require
real MariaDB; unit tests alone do not verify the migration or database locks.

Consumption was implemented after the issuance tests above. At the user's request,
no additional tests were added or run for this change. Before marking milestone 9
verified, check successful consumption, replay, malformed/unknown inputs, wrong
purpose, expiry at the exact boundary, replacement, concurrent consumption,
issuance racing with consumption, and rollback together with an account change.
Run the full `./mvnw verify` against the designated development/test MariaDB.

# Registration verification email (milestone 10)

Signup now persists an `email_verification` token with the new account in the
same transaction. `UserRegistrationWriter` publishes a redacted in-memory
`VerificationEmailRequested` event. `VerificationEmailSender` handles it only
AFTER_COMMIT using Spring's transaction-bound events:
https://docs.spring.io/spring-framework/reference/7.0/data-access/transaction/event.html
Rollback, validation failure and duplicate-account signup send no email.

Messages contain UTF-8 plain-text and HTML alternatives, an HTTPS verification
link and the UTC expiry. Sender defaults to `LearningQ <support@icodencode.com>`.
`app.links-base-url` defaults to `https://icodencode.com`; its value is validated
as an HTTPS origin, without credentials, path, query or fragment. Links always use
`/verify-email?token=...`, never the incoming request's Host header. Configure
`LINKS_BASE_URL`, `MAIL_FROM` and `MAIL_SENDER_NAME` to override those defaults.

Delivery is synchronous after commit, bounded by the SMTP timeouts. A delivery
error logs a fixed failure category, without the recipient, exception messages, message
body, credentials, token or link. Signup still returns its generic 202, leaving
the account and token intact. There is no automatic retry or durable outbox:
process failure after commit can lose delivery. Resend/recovery is available
through milestone 12's endpoint below; duplicate signup deliberately does not resend.

Email verification itself is described under milestone 11 below. Clicking a link
must never consume it on GET; the website must submit an explicit POST. Website
hosting and Android App Links are separate from this backend implementation.

## Local capture (default)

The default application settings send to localhost port 1025 without SMTP
authentication, SSL or STARTTLS. Start the pinned, localhost-only Mailpit service:

```sh
docker compose -f compose.mail.yaml up -d
```

Start the app with the existing development/test DB variables and, for local HTTP,
`SESSION_COOKIE_SECURE=false`. Do not activate the `hostinger` profile. Fetch CSRF
and submit a signup using a fresh email address; inspect the message at
http://localhost:8025. Mailpit captures messages without delivering to recipients.
Stop capture with `docker compose -f compose.mail.yaml down`.
Image/reference: https://github.com/axllent/mailpit/releases/tag/v1.34.0

## Hostinger delivery

The `hostinger` profile uses `smtp.hostinger.com:465` with implicit SSL, SMTP
authentication and hostname verification. STARTTLS is disabled on that port.
These match Hostinger's published settings:
https://www.hostinger.com/support/1575756-how-to-get-email-account-configuration-details-for-hostinger-email/

For zsh, in the same terminal as the DB settings, enter the mailbox password
without placing it in shell history:

```sh
export MAIL_USERNAME='support@icodencode.com'
export MAIL_FROM='support@icodencode.com'
export MAIL_SENDER_NAME='LearningQ'
export LINKS_BASE_URL='https://icodencode.com'
read -rs 'MAIL_PASSWORD?Hostinger mailbox password: '; echo
export MAIL_PASSWORD
export SESSION_COOKIE_SECURE=false
./mvnw spring-boot:run -Dspring-boot.run.profiles=hostinger
```

Use `SESSION_COOKIE_SECURE=false` only for local HTTP; keep secure cookies for
HTTPS. Supply the mailbox credential locally rather than committing it. SMTP
host, port and username can be overridden using `MAIL_HOST`, `MAIL_PORT` and
`MAIL_USERNAME`. Restart the app to switch profiles/settings. Missing password
configuration fails Hostinger profile startup; SMTP connectivity is checked when
sending, not at startup. Unset `MAIL_PASSWORD` when finished.

Do not activate Hostinger in automated tests or export it through a global
`SPRING_PROFILES_ACTIVE`: registration tests create multiple accounts and would
attempt real sends. Keep the default local capture settings for those tests.
Per the user's preference, automated tests and live SMTP delivery were not run
for milestone 10. Build compilation alone does not prove provider acceptance,
inbox delivery, rollback suppression or delivery-failure behavior.

# Cloud Run container preparation

`Dockerfile` builds the application with the Maven wrapper and Java 25, then copies
only the executable JAR into a Java 25 JRE image running as a non-root user.
Tests are deliberately not run during image creation; run your checks separately.
No database or SMTP connection is needed to build. `.dockerignore` allows only
the required build inputs and excludes local credential files and build output.

From this directory, with Docker available, build an image for Cloud Run's
Linux x86-64 platform (including when building on an Apple Silicon Mac):

```sh
docker build --platform linux/amd64 -t learningq:local .
```

The container listens on all interfaces and uses Cloud Run's injected `PORT`
through the existing `server.port=${PORT:8080}` setting. Base images use the
Java-25 `noble` tags; pin image digests when reproducible release builds are needed.
Runtime contract: https://docs.cloud.google.com/run/docs/container-contract

At deployment, select your runtime service account and inject `DB_URL`,
`DB_USERNAME`, `DB_PASSWORD` and `MAIL_PASSWORD` from their Secret Manager versions.
Set `SPRING_PROFILES_ACTIVE=hostinger` and `SESSION_COOKIE_SECURE=true` as ordinary
Cloud Run environment variables. The Hostinger profile supplies the SMTP defaults;
sender and links default to `support@icodencode.com` and `https://icodencode.com`.
Do not pass credentials as Docker build arguments or bake them into the image.

Container preparation does not configure database networking. Milestone 13 adds
shared JDBC sessions; all instances must use the same database and cookie settings.
An image build alone does not establish
that the service is ready for public use. No container build, automated tests,
cloud deployment or commit was performed while adding these files.

# Email verification (milestone 11)

POST `/api/v1/auth/verify-email` accepts only this JSON body:

```json
{"token":"<raw verification token from the email link>"}
```

Fetch GET `/api/v1/auth/csrf` first. Keep its session cookie and send its token in
the returned header (`X-CSRF-TOKEN`) on the POST. The email token in the JSON body
and the CSRF token in the header are different credentials. Neither belongs in
logs. `VerifyEmailRequest.toString()` redacts the submitted value, and validation
does not trim or normalize it. Unknown fields remain rejected globally.

`EmailVerificationController` delegates to `EmailVerificationService.verify()`.
Its transaction calls the existing token service with `EMAIL_VERIFICATION`, which
locks the account and conditionally consumes a currently unused, unexpired token.
The verification service loads that same managed account, rejects an already
verified account, sets `email_verified_at` and `updated_at` using the UTC `Clock`,
then flushes. The user lock is held until commit. A failure rolls back both the
token's `used_at` and the account update. No migration is needed: these columns
already exist. No authentication is established and no login cookie is created.

Responses:

| Status | Meaning |
| --- | --- |
| 204, no body | Email verified; response has `Cache-Control: no-store`. |
| 400 `VALIDATION_FAILED` | Missing/blank token or incorrect token length/format. |
| 400 `MALFORMED_REQUEST` | Missing/malformed JSON, invalid JSON types or unknown fields. |
| 400 `INVALID_AUTH_TOKEN` | Unknown, expired, used, replaced or wrong-purpose token; also already-verified account. |
| 403 `CSRF_INVALID` | Missing or invalid session-bound CSRF token. |
| 500 `INTERNAL_ERROR` | Unexpected failure; verification must not be reported successful. |

The token error is deliberately generic and uses `application/problem+json` with
`Cache-Control: no-store`; it never returns the token or account details. A
verification replay does not change the original verification timestamp. There
is no GET verification handler: opening/scanning the email link must not mutate
the account. The website already accepts a 204 response as success.

For Postman after deploying the new backend, submit a fresh signup, copy the
token from its email link, fetch CSRF, and POST the body above to
`https://api.icodencode.com/api/v1/auth/verify-email`. Check that `users.email_verified_at`
and `auth_tokens.used_at` were populated; a replay should return 400. Do not use
an old expired link as the successful-verification check. Signup does not resend
for existing accounts; use milestone 12's resend endpoint instead.

At the user's request, automated tests were not added or run. Maven packaging
with tests skipped passed; database rollback and concurrency behavior still need
verification. Website CORS and JDBC sessions are described below.
The backend must be redeployed before new endpoints/configuration are available.
No deployment or commit was made.

# Website access to the API

The website is hosted at `https://icodencode.com` and calls the backend at
`https://api.icodencode.com`. `SecurityConfig` now explicitly integrates Spring
Security's CORS filter ahead of CSRF and authorization:
https://docs.spring.io/spring-security/reference/servlet/integrations/cors.html

Allowed origins come from `app.cors.allowed-origins`, backed by the
`CORS_ALLOWED_ORIGINS` environment variable. The default is the exact website
origin `https://icodencode.com`; there are no website domains embedded in Java.
`CorsProperties` validates the list at startup and rejects empty lists, invalid
origins, wildcard values, credentials, paths (including trailing slashes), queries
and fragments. Each value must be an HTTP(S) origin. To change the list in Cloud
Run, set its ordinary environment variable and create a new revision, for example:

```text
CORS_ALLOWED_ORIGINS=https://icodencode.com
```

Multiple explicitly trusted website origins can be supplied comma-separated.
Use HTTPS for the hosted website; HTTP origins are supported for explicitly
configured local development. No Secret Manager entry is needed for this setting.

CORS is limited
to GET `/api/v1/auth/csrf`, POST `/api/v1/auth/signup` and POST
`/api/v1/auth/verify-email`, plus POST `/api/v1/auth/resend-verification`.
Allowed request headers are `Content-Type`, `Accept`
and `X-CSRF-TOKEN`; credentials are enabled so the browser can retain and send the
API's session cookie. Preflight results can be cached for 600 seconds. There are
no wildcard origins/headers, origin patterns, or globally permitted OPTIONS routes.
Spring handles valid preflights before session/CSRF/authentication checks; invalid
origins, methods and headers are rejected. Real POSTs still need valid CSRF.

The origin allowlist contains the website hostname, not the API hostname. Requests
from local HTML files (`Origin: null`), localhost and `https://www.icodencode.com`
are not allowed by this configuration. If the website uses `www`, redirect it to
the selected apex origin or explicitly review/add that exact origin. Postman and
other clients without an Origin header keep the existing API behavior; CORS is
browser access control, not authentication or abuse prevention.

The website JavaScript already uses `credentials: "include"` for both CSRF and
verification requests and reads the token/header name from the CSRF response JSON.
It does not need to read Set-Cookie (browsers manage that header themselves).
The API must be called through `https://api.icodencode.com`, and Cloud Run should
retain `SESSION_COOKIE_SECURE=true`. The existing host-only cookie is sufficient:
both API calls target the API host. No shared `.icodencode.com` cookie Domain or
SameSite change is needed for these two HTTPS same-site origins.

After rebuilding and redeploying the backend, inspect a preflight without sending
an email or consuming a token:

```sh
curl -i -X OPTIONS 'https://api.icodencode.com/api/v1/auth/verify-email' \
  -H 'Origin: https://icodencode.com' \
  -H 'Access-Control-Request-Method: POST' \
  -H 'Access-Control-Request-Headers: content-type,x-csrf-token'
```

Expect a successful response with `Access-Control-Allow-Origin:
https://icodencode.com`, `Access-Control-Allow-Credentials: true`, POST in allowed
methods, and the requested headers allowed. Repeat with an unrelated Origin to
check rejection. In the hosted website, reopen a fresh email link and inspect the
GET CSRF, OPTIONS preflight and POST verification in browser network tools. CORS
headers should also be present on API errors for allowed website requests.

This enables browser communication; resend and shared JDBC sessions are described
below, while rate limits remain pending. No automated tests, live endpoint checks, deployment or commits
were performed for this change. Maven packaging with tests skipped is the build
check; preflight and browser behavior still need validation after redeployment.

# Resend verification email (milestone 12)

POST `/api/v1/auth/resend-verification` accepts a required ASCII email address,
trimmed and validated with the same rules as signup (maximum 254 characters):

```json
{"email":"learner@example.com"}
```

Fetch GET `/api/v1/auth/csrf` first, retain its session cookie and supply the
returned token in `X-CSRF-TOKEN`. The new POST is anonymously permitted, but CSRF
remains required. It is also included in the existing configured website CORS
allowlist; no wildcard origin or globally allowed OPTIONS route was added.

Valid requests return HTTP 202, `Cache-Control: no-store`, and exactly:

```json
{"message":"Your verification email request has been processed."}
```

The response is the same for an unknown email, an already-verified account and an
unverified account. It neither discloses account state nor claims that mail was
delivered. Invalid email fields return 400 `VALIDATION_FAILED`; malformed JSON,
missing bodies and unknown fields use the existing 400 `MALFORMED_REQUEST` response.
Missing/invalid CSRF is rejected with 403 before the resend service runs.

`ResendVerificationService` revalidates at its service boundary, normalizes the
email and uses `UserRepository.findByEmailNormalizedForUpdate()` to lock the
matching account before checking its verification state. This is the same user
row locked by token issuance and email verification, so concurrent operations
serialize. Unknown accounts are not created. Verified accounts get no token or
mail. Unverified accounts get a new `EMAIL_VERIFICATION` token using the existing
token service; earlier unused verification tokens are expired in the same
transaction. Password-reset tokens and the account's password/profile are untouched.

The email event uses the stored delivery email, not the submitted address. The
existing listener attempts delivery only after a successful commit, using the
configured trusted HTTPS link origin and verification path. The raw token is
never stored or returned by the API. Request/event `toString()` values are redacted.
Database failures roll back token replacement and do not send mail. Unexpected
database errors remain server failures, rather than being presented as success.

If SMTP delivery fails, the transaction stays committed, the account remains
unverified and the generic 202 response is preserved. Another resend request can
recover from that failure by issuing a fresh token. Only the latest issued token
is valid; email arrival order is not guaranteed. Delivery is still synchronous,
best-effort and not crash-durable. Generic responses do not guarantee equal timing
for all account states. Authentication rate limiting remains milestone 23.

After rebuilding/redeploying, test from Postman at
`https://api.icodencode.com/api/v1/auth/resend-verification`, with the JSON body,
session cookie and CSRF header above. Check that an unverified account receives
a new link, the previous link is rejected, and the latest link verifies via the
milestone 11 endpoint. Check matching 202 bodies for unknown and verified accounts,
rollback, SMTP-failure recovery, and concurrent resend/verification behavior.

The website has not gained a resend form/button in this backend milestone. No
database migration is required. Compilation/packaging with test execution skipped
is the build check; automated tests and live email/database operations were not
run. No deployment or commit was made. Shared database sessions are described below.

# Persist HTTP sessions with JDBC (milestone 13)

Spring Session JDBC is now enabled by removing the exclusion of Boot's
`JdbcSessionAutoConfiguration`. The existing `spring-boot-starter-session-jdbc`
dependency supplies the repository and request filter; no hand-written session
entity, repository or `@EnableJdbcHttpSession` is needed. The filter replaces
servlet-memory `HttpSession` storage with the shared MariaDB datasource.

Flyway `V3__create_spring_session_tables.sql` copies the MySQL schema from the
exact resolved `spring-session-jdbc` 4.1.1 JAR:
`org/springframework/session/jdbc/schema-mysql.sql`. It creates:

| Table | Purpose |
| --- | --- |
| `SPRING_SESSION` | Session IDs, creation/access/expiry times, idle timeout and optional principal name. |
| `SPRING_SESSION_ATTRIBUTES` | Serialized session attributes, including the anonymous session's CSRF token. |

The framework's CHAR(36) IDs, BLOB attributes, indexes and cascading attribute
deletion are preserved exactly. These tables are separate from `users` and
`auth_tokens`; no raw account password or email/reset token is put in them.
Session IDs and CSRF attributes are credentials: do not expose/log the table data.
`spring.session.jdbc.initialize-schema=never` keeps Flyway as the only schema
owner. Boot's JDBC-session initialization dependency detector ensures the
repository is created after database initialization, including Flyway migrations.
Do not edit V3 after it has been applied to a shared database.

Settings:

| Setting | Default | Meaning |
| --- | --- | --- |
| `SESSION_IDLE_TIMEOUT` | `7d` | Server-side inactivity expiry for newly created sessions. |
| `SESSION_COOKIE_MAX_AGE` | `30d` | Browser/client cookie lifetime, not an absolute server-side lifetime. |
| `SESSION_COOKIE_SECURE` | `true` | Cookie is sent only over HTTPS; set false only for local HTTP. |
| `SESSION_CLEANUP_CRON` | `0 * * * * *` | Delete expired sessions every minute while an instance's scheduler runs. |

The cookie is explicitly named `SESSION`, path `/`, HttpOnly, SameSite=Lax and
host-only. Boot applies these servlet-cookie settings to Spring Session's cookie
serializer. The wire cookie is Base64-encoded by default, so it is not necessarily
the literal `SESSION_ID` value stored in SQL. Clients must preserve it unchanged.
CSRF response JSON/header handling is unchanged. The repository uses ON_SAVE
flushing and ON_SET_ATTRIBUTE attribute tracking; connection pooling remains shared
with application queries. There is no cross-request instance-local session cache.

A cookie plus its persisted CSRF attribute can now be used after application
restart or on another instance using the same database and cookie configuration,
provided the session is still valid. Expired sessions are rejected when loaded;
that does not depend on the cleanup scheduler having deleted their rows yet.
Cloud Run can pause CPU or scale to zero, so scheduled cleanup is best-effort
while running, not a guaranteed wall-clock retention job. More robust maintenance
remains part of the later cleanup milestone.

This milestone persists anonymous CSRF sessions; it does not log in users.
The future login principal must carry `authenticated_at` as the UTC time of
successful authentication. Milestone 14 must enforce the proposed 30-day absolute
TTL from that time on authenticated requests, without extending it during ordinary
activity. Cookie Max-Age alone does not enforce this. The absolute-TTL setting is
intentionally still inactive until that consuming authentication code exists.

Existing pre-migration servlet-memory sessions cannot be imported. After deploying
this revision, obtain a fresh CSRF token and `SESSION` cookie; the old `JSESSIONID`
cookie is not a JDBC session. Subsequent restarts should preserve the new session.
Deploy the new revision consistently and make sure every instance uses the same
MariaDB. Session storage does not require a new Secret Manager secret.

Manual development checks (no email delivery needed):

1. Start against the development/test MariaDB and check that Flyway V3 succeeds.
2. GET `/api/v1/auth/csrf` and retain its cookie and token in Postman.
3. Restart the application with the same database and cookie settings. Without
   fetching another token, POST `{}` to `/api/v1/auth/signup` with the original
   cookie and CSRF header. Expect 400 `VALIDATION_FAILED`, meaning CSRF passed;
   403 `CSRF_INVALID` would indicate the session/token was not accepted. The empty
   body object creates no account and sends no mail.
4. Repeat with the GET on one local instance and the POST on another (different
   ports, same hostname/database). Send the same cookie/token to both instances.
5. In a separate test run, set `SESSION_IDLE_TIMEOUT=5s`, create a fresh session,
   wait beyond its idle expiry, then try the same POST. Expect 403 `CSRF_INVALID`.
   Restore the normal timeout afterward. Existing rows retain their recorded
   per-session idle timeout; create a new session when changing this setting.

The existing `AuthControllerPersistenceTests` fixture now uses actual session
cookies instead of injecting `MockHttpSession`, checks that sessions were persisted,
and removes only its own session IDs during cleanup. MVC slice tests still use
mock sessions because they do not run the database-backed session filter.
Application and test compilation are checked with `./mvnw -DskipTests package`.
No automated tests, database migration execution, restart/multi-instance checks,
deployment or commits were performed here; run the full suite and manual checks
against your development/test environment before deploying.

References: https://docs.spring.io/spring-boot/reference/web/spring-session.html
and https://docs.spring.io/spring-session/reference/configuration/jdbc.html

# Project roadmaps

See [docs/roadmaps](docs/roadmaps/README.md) for the unchanged original
user-management PDF and the new course/learning roadmap (PDF and editable
Markdown). The course track includes C1-C11, enrolment, progress tracking and the
learning queue, plus Android learning milestones and release-readiness gates.

# Manual API checks with Postman

See [api-tests/postman](api-tests/postman/README.md) for an importable collection,
local/deployed environment templates, and instructions for testing the
implemented registration and email verification APIs on another machine.
