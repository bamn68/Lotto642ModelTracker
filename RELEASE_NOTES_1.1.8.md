# Lotto 6/42 Model Tracker 1.1.8

The Tickets screen now has a checkbox on each card, Select All, Clear, and Delete Selected with a selected-ticket count. Selection controls stay visible while the ticket list scrolls. Generated tickets and Bought & Locked tickets may be selected. The confirmation shows the count and identifies selected bought tickets before any deletion occurs.

Deletion removes only the selected visible model tickets, their paired random-control lines, and related match records. The dialog explicitly explains that linked records are removed and deletion cannot be undone. A control line is retained if another model ticket for the same run and line still needs it. Hidden control IDs and unknown IDs cannot independently select tickets for deletion.

The database operation rechecks selected IDs in a transaction, deletes in batches below older Android SQLite parameter limits, verifies the affected-row count and rolls back on failure. Foreign keys remove linked matches. Unselected tickets, model-run metadata, draw results, jackpot details and the long-term baseline are retained. Generate displays the number of remaining lines after deletion instead of continuing to imply that all original lines remain.

Tests cover individual/all/empty selections, bought tickets, matching controls across different runs, shared comparison records, match cleanup, preserving unselected tickets and draw/baseline data, and large batched deletions.

Install over the existing permanent-signed app. No schema migration is needed. No existing tickets are deleted merely by installing the update; deletion requires the user's selection and in-app confirmation.
