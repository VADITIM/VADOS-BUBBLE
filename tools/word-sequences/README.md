# Word sequences

`build.py` turns example sentences into `app/src/main/assets/dictionary/<language>.next.txt`: for every word, and every pair of words, the words that most often come next, with counts. `Prediction.kt` reads these to suggest the next word and to rank the word being typed.

Sources, downloaded by hand and kept outside the repository:

- Tatoeba per-language sentence exports (`deu_sentences.tsv.bz2`, `eng_sentences.tsv.bz2`), https://tatoeba.org, CC BY 2.0 FR, counted twice.
- Leipzig Corpora Collection (`deu-de_web_2021_1M.tar.gz`, `eng_news_2023_1M.tar.gz`), https://wortschatz.uni-leipzig.de, Universität Leipzig.

Only words in the language's `<language>.txt` word list are counted, and the names Tom and Mary are left out.

```
python -I tools/word-sequences/build.py --language de --dictionary app/src/main/assets/dictionary/de.txt --tatoeba <folder>/deu_sentences.tsv.bz2 --leipzig <folder>/deu-de_web_2021_1M.tar.gz --output app/src/main/assets/dictionary/de.next.txt
python -I tools/word-sequences/build.py --language en --dictionary app/src/main/assets/dictionary/en.txt --tatoeba <folder>/eng_sentences.tsv.bz2 --leipzig <folder>/eng_news_2023_1M.tar.gz --output app/src/main/assets/dictionary/en.next.txt
```
