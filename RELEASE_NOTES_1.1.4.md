# Lotto 6/42 Model Tracker 1.1.4

The user's phone can search PCSO in Chrome while the app's direct HTTP request is denied with 403. This release adds a user-operated PCSO browser importer without changing the direct request method into a claimed successful live feed.

## Use

1. Install over the existing permanent-signed app; retain its data.
2. Open Results → Import from PCSO Browser.
3. On the official page, select Lotto 6/42 and a date range, then search.
4. Tap Add Displayed Results and review the date range before confirming.
5. If PCSO paginates the search, browse the next page and add it too.
6. Tap Done to save selected results, score tickets and update the next-draw display.

The importer reads full table date cells even when they are horizontally off-screen. It validates exact official HTTPS origins, search-page location, six unique numbers from 1–42, strict calendar dates, and future dates. It deduplicates identical dated rows and rejects conflicting rows. Existing verified database rows are never overwritten on disagreement.

The native browser has no JavaScript bridge, file/content access, or TLS-error overrides. Search and import require user interaction. The app retains manual entry and direct online refresh. The WebView route still depends on PCSO permitting the phone's embedded browser; no restriction bypass or guaranteed automatic live updates are claimed.

Validation: automated parser, transport and model tests, Android release build and permanent signing verification. Live embedded-browser search/import must be verified on the user's phone. The working Chrome screenshots establish Chrome access, not WebView access.
