# Typing bench results

One line per run of `run.sh`: 200 held-out sentences (100 German, 100 English) typed as simulated taps with the slip rates in `Bench.kt`, seed 7. Percentages are of target words; corrections and broken words are per 100 words. "Broken" counts autocorrections of a word that was typed right. Times are milliseconds per `Prediction.guess` on this PC.

| Date | Version | Change | Words | Typos % | Word errors % | Wrong corrections | Broken | Top 3 % | Keystrokes saved % | p50 ms | p99 ms | Attach ms |
|---|---|---|---|---|---|---|---|---|---|---|---|---|
| 2026-12-08 | 0.16.5 | 0.16.2 engine, before Phase T | 1764 | 18.4 | 11.0 | 1.6 | 0.2 | 95.4 | 32.7 | 4.0 | 26.3 | 703 |
| 2026-12-08 | 0.17.0 | Phase T: sure, visible corrections, space slips, previous word, personal spreads, speed | 1764 | 18.4 | 9.0 | 0.5 | 0.0 | 96.6 | 32.9 | 1.8 | 9.6 | 587 |
| 2026-12-08 | 0.17.2 | Grammar: tense and agreement bonuses, built verb forms and compounds | 1764 | 18.4 | 9.1 | 0.5 | 0.0 | 96.5 | 32.9 | 2.0 | 10.2 | 558 |
