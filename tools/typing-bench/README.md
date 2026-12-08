# Typing bench

Scores `app/src/main/java/com/v/island/keyboard/Prediction.kt` on the PC before it reaches the phone. It types the sentences in `sentences/` as simulated taps with Gaussian noise around each key and missed, doubled and swapped letters, missed spaces and c/v/b/n hit for space (rates in `Bench.kt`, seed 7), feeds every prefix to `Prediction.guess` as the keyboard does, applies the autocorrection on space and the previous-word re-score, and reports:

- typos: target words the taps alone got wrong,
- word errors: target words still wrong after autocorrection,
- wrong corrections per 100 words, and broken words (a word typed right that was corrected away),
- top 3: how often the word is among the suggestions when it is finished,
- keystrokes saved by picking a suggestion as soon as it shows,
- the 50th and 99th percentile time of one guess.

Each run appends a line to `results.md`. The sentences were written for the bench and are not in the corpora `tools/word-sequences` builds the tables from.

```
bash tools/typing-bench/run.sh "what changed"
bash tools/typing-bench/run.sh "what changed" 30 show
```

The second form types 30 sentences per language and prints every word it got wrong or changed. The script compiles with the Kotlin compiler in the Gradle cache (2.1.0) and `JAVA_HOME` or `C:\Users\vn\dependencies\jdk-21`. `Json.kt` stands in for Android's `org.json`, so the bench starts with nothing learned.
