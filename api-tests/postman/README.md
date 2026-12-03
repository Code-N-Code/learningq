# LearningQ Postman requests

These files travel with the repository. After cloning on another machine, import
them into a current version of Postman; you do not need to rebuild the requests.
They cover the implemented CSRF, signup, resend verification, and email
verification endpoints. Login and other future endpoints are not included yet.

## Import and choose a target

1. In Postman, select **Import** and choose `LearningQ.postman_collection.json`.
2. Import one environment template and select it in Postman's environment picker:

   | Template | API address |
   | --- | --- |
   | `Local.example.postman_environment.json` | `http://localhost:8080` |
   | `Deployed.example.postman_environment.json` | `https://api.icodencode.com` |

3. Keep Postman's cookie jar enabled. The CSRF GET stores a session cookie there;
   its response script saves the matching CSRF token automatically.

For a local target, start the backend with its database and mail configuration
first. Set `SESSION_COOKIE_SECURE=false` on that local backend when using HTTP.
Keep secure cookies enabled for the deployed HTTPS service. Postman's desktop
application can reach localhost directly; the web application needs its Desktop
Agent for local requests. Testing the deployed service needs no local Java or
database installation.

`base_url` must contain only the API origin, without `/api/v1`, a trailing slash,
or a query string. After changing it, send a CSRF GET again. `website_origin`
defaults to `https://icodencode.com` and must match the backend's configured CORS
allowlist for the allowed-preflight check to pass.

## Run the initial checks

Run the **01 Validation and CORS checks** folder with Postman's collection runner,
in its numbered order, for one iteration. You can also send its requests one by
one. The folder checks:

- CSRF retrieval and a missing-CSRF rejection.
- Invalid signup, verification-token, and resend-email validation.
- Allowed and disallowed website preflight responses.

Requests contain response assertions, visible under **Test Results**. These
requests should create no accounts or send email with a correct implementation.
Use a designated test target when testing changes. Postman checks the CORS
response headers; it does not reproduce browser enforcement or browser cookie
restrictions.

## Test signup, resend, and verification

Account and email operations default to being skipped. To exercise them, set
these values in your selected Postman environment:

| Variable | Value |
| --- | --- |
| `allow_account_changes` | `true` |
| `test_email` | An inbox you control, preferably a fresh test account |
| `test_password` | A disposable password: 8–128 Unicode code points, including an uppercase letter and a punctuation/symbol character |
| `display_name` | Your test display name |

1. Send the requests in **02 Signup and resend - opt in** individually, in order.
   Signup should return 202 and the generic message. Repeating signup should
   return the same response. Resend should return its generic 202 response.
2. Open the **latest** verification email. Resend replaces the earlier unused
   link, so the original signup link is no longer valid.
3. Copy only the `token` value from the email link into the environment's
   `verification_token` variable. This is the email token, not the CSRF token.
4. Send the requests in **03 Email verification - manual token** in order.
   Successful verification returns 204 with an empty body. The next request
   reuses that successfully consumed token and expects 400 `INVALID_AUTH_TOKEN`.
5. Clear `test_password` and `verification_token`, and set
   `allow_account_changes` back to `false` when finished. To repeat a successful
   signup/verification flow, use another test account. Account deletion is not
   implemented, so this collection does not clean up database records.

Do not run the entire collection as an unattended email-delivery test: it needs
the manual email-token step. Skipped requests are not successful assertions;
check the runner and Postman Console for skipped-request messages. A generic 202
also does not prove mail delivery, account creation, or database uniqueness.
Existing or already verified accounts intentionally receive the same response.

## Keep personal values out of Git

The checked-in templates contain no credentials or real tokens. Enter personal
values only in your own Postman environment, and keep them local/unshared. Mark
password and token variables as sensitive in Postman. No SMTP or database
credentials are needed in these requests.

If you export a filled environment or working collection into this folder, use
names such as `MyMachine.local.postman_environment.json` or
`MyMachine.local.postman_collection.json`; those names are ignored by Git.
Do not overwrite the tracked templates or collection with exports containing
personal values, cookies, or the temporary `_csrf_*` / `_last_verified_*`
collection variables created by the scripts. After verification, the replay
request clears its temporary token copy; the CSRF value remains for later calls.

These manual API checks complement the Maven tests. They do not verify session
persistence across restarts/instances, database races, or every policy boundary.

Postman scripting references: [request execution control](https://learning.postman.com/docs/tests-and-scripts/write-scripts/postman-sandbox-reference/pm-execution)
and [response assertions](https://learning.postman.com/docs/tests-and-scripts/write-scripts/test-scripts).
