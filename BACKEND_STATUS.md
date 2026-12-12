# RupeeFlow Backend Status

| Feature | Status |
|---|---|
| Project and schema inspection | Implemented and verified |
| Configuration and enums | Implemented |
| JPA entities and repositories | Implemented for all 18 tables |
| Authentication and security | Implemented |
| User, profile and income sources | Implemented |
| Categories, transactions and dashboard | Implemented |
| Budgets, savings and allowance | Implemented |
| Bills, splits and notifications | Implemented |
| Analytics, reports and admin | Implemented |
| Validation and tests | Implemented; test suite passed |
| API and setup documentation | Implemented |

## Test result

On December 12, 2026, `.\mvnw.cmd clean test` completed successfully from `backend` using Java 21.0.13.1. All 14 tests passed, with zero failures, errors or skips. This includes the nine existing tests and five new tests. Integration tests used isolated H2 databases.

The team reports 410/410 passing Postman assertions combined across the latest successful folder runs against MySQL. The total aggregates multiple runs. The authentication sanity check occasionally fails on the first run and passes on rerun. Its cause remains unconfirmed.

Category creation and rename now share a trimmed, case-insensitive check for conflicts in the requested transaction type. Rename excludes its own row after verifying ownership. A duplicate returns HTTP 409 with `Category already exists`. The write also flushes inside the transaction so a database duplicate-key error can produce the same response. HTTP tests cover duplicate and valid renames, unchanged names, system-name conflicts, type changes and cross-user access.

The integration suite invoked both scheduler methods directly. It checked spending below and exactly at the budget threshold, bills on and outside the reminder-window boundary, user isolation, repeat runs before and after marking notifications read, individual reads and read-all. A separate test verified the daily 09:00 Asia/Kolkata schedule on both jobs.

## Remaining limitations

- Email delivery is not configured, so password-reset emails cannot be sent. Raw reset tokens are intentionally never returned.
- A real MySQL startup and schema-validation run requires `DB_PASSWORD`, `JWT_SECRET`, and a running MySQL instance.
- Live scheduler notification generation remains pending. Individual notification reads were verified with H2 only. Live MySQL verification of that operation is pending.
- Concurrent database operations, including competing category writes, and detailed CSV/PDF report contents require further testing.
- Change the previously exposed example account password before deployment wherever the credential was used.
- Bill reminder processing looks ahead at most 60 days, including when a bill has a longer configured reminder window.
- The Postman collection covers endpoint groups and primary create/list examples; payloads for some PUT/PATCH operations may need field values matching the SQL constraints.
