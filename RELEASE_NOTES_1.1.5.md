# Lotto 6/42 Model Tracker 1.1.5

New verified results now update the long-term frequency baseline automatically. The first launch also catches up results already stored by earlier versions. The Results screen shows the baseline's draw count and latest included date.

The calculator always starts from the immutable September 10, 2026 anchor (2,678 draws), then adds each unique verified draw after that anchor once. It never increments an already-incremented baseline. Repeated imports, retries, restarts and backups therefore do not inflate totals. Late backfills are included even when they precede the latest included date. Correcting an included result adjusts frequencies without adding another draw.

Browser imports, direct online updates and manual result saves commit result rows and the updated baseline in one Room transaction. Existing verified-result conflicts remain protected. Recommendation generation reads a fresh baseline with its matching draw snapshot. Existing model runs and tickets are retained.

Room database version 2 adds only a cutoffDate column to baseline_frequency. The explicit non-destructive 1→2 migration preserves stored rows and tickets. Backups include this cutoff and the fixed baseline anchor identity; they also record the actual app version. Legacy backups with the original anchor remain supported and are caught up during restore. Restores validate the baseline before changing existing data, create a safety backup, and restore all database records atomically.

Regression data uses only dated winning combinations, without purchased-ticket data or personal identifiers. The 76-row history through December 24 has 45 draws after the anchor; the expected rebuilt baseline is 2,723 draws and 16,338 total number appearances. Tests compare all 42 frequencies, exercise replay, out-of-order backfills, corrections, verification status, malformed/conflicting results, old/new backup compatibility and SQLite migration preservation.

Install over the existing permanent-signed app and open it. No new result import or backup restore is needed to catch up already saved results. This baseline update does not change PCSO access restrictions; the browser-import workflow remains available.
