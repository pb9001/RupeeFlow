# Phase 9.5 — Scheduled notifications and reports testing

**Officially closed on 16 December 2026 for the tested configurations.** The final backend suite passed 41/41 with zero failures, errors or skips. Both frontend download-validator tests passed. Frontend lint, production build and full npm audit passed. Additional spend was INR 0.

## Results

| Scenario | Evidence and outcome |
|---|---|
| Scheduler timing and execution | The rebuilt Spring test context registered two daily 09:00 cron triggers. Tests checked both Asia/Kolkata annotations and evaluated the actual triggers against a UTC clock. From 03:29:59 UTC on December 31, both selected 03:30:00 UTC, then 03:30:00 UTC on January 1. Integration tests invoked the actual job methods against isolated fixture records. |
| Bill and budget alerts | The backend suite exercised upcoming, due-today and overdue stages, an outside-window bill, recurring payments and history, exact budget threshold, below-threshold spending and overspending. Repeated scans preserved deduplication, including after notifications were read. |
| Savings and user isolation | Goal completion produced the expected deduplicated savings notification and link. A second account could neither see nor mark the owner's notifications. Marking one changed only that notification. Marking all affected only the caller. Phase 9.3 supplied browser evidence for the empty Unread filter. |
| Period reports and ownership | The date-filtered fixture produced INR 150 income and INR 100 expenses. CSV totals and extracted PDF summary matched. The other account received a header-only CSV and an empty PDF with zero amounts. Both report routes rejected anonymous requests with 401 and reversed ranges with 400. |
| Larger exports and special characters | The 70-transaction fixture produced 70 distinct CSV descriptions and a multipage PDF with repeated headers, page numbers and the final transaction. The added CSV test round-tripped commas, quotes, accented text and an embedded newline. It checked neutralization in category and description columns, including leading whitespace, control characters and spreadsheet formula prefixes. |
| Download and retry | Retained the verified Phase 9.3 real PDF and CSV downloads. In a fresh Chrome profile, the actual reports page received a deliberately malformed CSV response. It showed an error without downloading. Retry CSV with a valid response produced exactly one download. The failure and retry responses were synthetic. |

## Confirmed defect and fix

The frontend accepted an extended final CSV column name as the expected header and accepted response media types by substring. It now checks the complete first CSV line and the exact media type after removing parameters. It continues to support BOM, LF, CRLF and header-only CSV files. PDF validation checks both the exact media type and file signature. Regression tests cover malformed responses and recovery with a valid response.

## Validation, cleanup and limits

The final Maven run built the current checkout and exercised the Phase 9.4 logout regressions on its own server. Phase 9.5 relied on that tested version. The owner-started 8081 JVM was left running and returned its expected health response. Its loaded bytecode was not used as evidence. The 5174 Vite frontend was restarted to refresh a stale development dependency cache.

Scheduler and report fixtures existed only in the suite's in-memory H2 databases under UUID-based account identities. The test JVM exited, destroying those databases. No scheduler was invoked against MySQL and no persistent Phase 9.5 accounts or financial records were created. The test-only frontend on 5175 was stopped. The exact temporary directory containing the browser harness, profile, synthetic download and Vite cache was removed and verified absent.

The full npm audit reported zero vulnerabilities. The Maven dependency declarations were unchanged from Phase 9.4, whose OSV scan covered 91 resolved runtime coordinates. That backend audit was reused. Timing evidence uses Spring's registered triggers and a fixed clock. The suite did not wait for a wall-clock firing on the owner's machine. The 70-row case verifies export completeness and pagination at that size. Peak-volume performance and spreadsheet-application-specific behavior were outside the measured results.
