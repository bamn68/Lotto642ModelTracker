# Lotto 6/42 Model Tracker 1.1.7

Each ticket card now shows its target draw date below its line number and score, before the six numbers. This applies to both the Tickets and Generate tabs, including generated tickets and Bought & Locked tickets.

The label uses the ticket's stored modelRunId → targetDrawDate relationship. It does not use the Home screen's current next-draw date. Thus the historical lines in the December 24 backup continue to show Draw date: 2026-09-12. If a ticket's model run cannot be found, the date is labeled Unknown.

Existing tickets, purchase flags, timestamps, number colors, matches, jackpot details and baseline calculations are unchanged. No database migration is required. Install over the existing permanent-signed app.
