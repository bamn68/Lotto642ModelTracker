# Lotto 6/42 Model Tracker 1.1.6

Home now shows a Last Draw Jackpot card directly below Next Draw with:

1. The jackpot amount of the latest saved verified draw, formatted in Philippine pesos.
2. The number of jackpot winners for that draw, including a reported zero.
3. The date of that completed draw.

PCSO browser imports and direct result updates now capture the jackpot-prize and winners columns from the same dated Lotto 6/42 result row. They are not treated as estimates for the upcoming draw. Column headers identify the prize and winners when present. Missing or malformed optional details remain unknown rather than showing an invented amount or zero winners.

Re-importing an existing verified result with matching winning numbers enriches its jackpot details in place. It preserves the draw ID and existing ticket matches, does not rescore or repeat major-win alerts, and does not increase baseline counts. Existing verified results with disagreeing winning numbers still require review.

Room database version 3 adds two nullable integer fields to draws: jackpotCentavos and jackpotWinners. Explicit 1→2→3 migrations preserve existing data. New backups include the optional fields; older backups without them remain supported.

After installing over the existing permanent-signed app, re-import the latest PCSO result to populate the new fields. Existing saved results did not contain those columns, so the card initially says Not yet imported. Baseline auto-updates and the browser import workflow are retained.
