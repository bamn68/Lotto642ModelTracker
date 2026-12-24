# Lotto 6/42 Model Tracker 1.1.3

This release adds a visible Results → Refresh Results action and keeps the outcome of the latest online check on that screen. It checks again when the app returns to the foreground if the last attempt was at least five minutes ago. It retains automatic launch-time checks, result validation, ticket scoring, and the existing saved database.

The PCSO search now preserves session cookies between its initial page request and form submission. Empty or unreadable result pages are reported as failures, and HTTP 403 access denial receives a specific message. Concurrent refreshes are serialized.

Validation covers session-cookie continuity, access denial, unreadable responses, existing result-parser cases, and next-draw calculations. A live request from the build environment returned HTTP 403, so successful live PCSO retrieval could not be verified. This update does not bypass PCSO access restrictions and does not substitute unverified results.

Install over a permanent-release-signed build. Keep existing app data; uninstalling removes local history unless it has been backed up.
