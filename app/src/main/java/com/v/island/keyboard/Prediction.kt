package com.v.island.keyboard

import android.content.Context
import org.json.JSONObject
import java.io.File
import kotlin.concurrent.thread
import kotlin.math.hypot
import kotlin.math.pow

object Prediction {
    private const val LIMIT = 3
    private const val LEARNED_FILE = "learned.json"
    private const val LEARNED_BASE = 120
    private const val WORD_BONUS = 40
    private const val PAIR_BONUS = 80
    private const val STAY_BONUS = 60
    private const val CORRECTION_PENALTY = 45f
    private const val ROW_PITCH = 1.45f
    private const val NEIGHBOUR_REACH = 1.9f
    private const val ONE_CORRECTION = 1.9f
    private const val TWO_CORRECTIONS = 3.8f
    private const val LONG_WORD = 5
    private const val WEIGHT_OCTAVE = 16.0
    private const val WEIGHT_CEILING = 600
    private const val LANGUAGE_WEIGHT = 36
    private const val LANGUAGE_DECIDED = 0.3f
    private const val CONTEXT_WORDS = 12
    private const val FREQUENCY_FLOOR = 70
    private const val SEQUENCE_WEIGHT = 120
    private const val TRIPLE_SHARE = 0.6f
    private val LANGUAGES = listOf("de", "en")
    private val wordBreak = Regex("[^\\p{L}']+")
    // Mirrors tools/word-sequences/build.py: the word pattern, the sentence ends, the sentence-start token and the "context<TAB>total<TAB>word count ..." lines sorted by context.
    private val wordPattern = Regex("\\p{L}+(?:'\\p{L}+)*")
    private const val SENTENCE_ENDS = ".!?\n"
    private const val SENTENCE_START = "<s>"

    class Guess(val words: List<String>, val nextLetters: Map<Char, Float>)
    private class Entry(val key: String, val word: String, val frequency: Int, val language: Int)
    private class Learned(var spelling: String, var count: Int, var language: Int)
    private class Neighbour(val character: Char, val distance: Float)
    private class WordContext(val pair: String, val triple: String?, val isSentenceStart: Boolean)

    @Volatile private var entries: Array<Entry> = emptyArray()
    private var sequences: List<Array<String>> = emptyList()
    private val learned = HashMap<String, Learned>()
    private val pairs = HashMap<String, HashMap<String, Int>>()
    private val neighbours = neighboursOf(layouts.getValue(Layer.Letters))
    private var context: Context? = null
    private var isChanged = false
    private var lastTyped = ""
    private var lastWords = emptySet<String>()
    private var share = 0f

    fun attach(context: Context) {
        if (this.context != null) return
        val application = context.applicationContext
        this.context = application
        loadLearned(application)
        entries = loadDictionary(application)
        sequences = LANGUAGES.map { name -> application.assets.open("dictionary/$name.next.txt").bufferedReader().readLines().toTypedArray() }
    }

    fun guess(typed: String, before: String): Guess {
        val text = before.dropLast(typed.length)
        share = languageShare(text)
        val context = contextOf(text)
        val pairCounts = HashMap<String, Int>()
        pairs[context.pair]?.forEach { (word, count) -> pairCounts.merge(word, count, Int::plus) }
        context.triple?.let { pairs[it] }?.forEach { (word, count) -> pairCounts.merge(word, count, Int::plus) }
        val chances = sequenceChances(context)
        val key = typed.lowercase()
        val stay = if (key.length == lastTyped.length + 1 && key.startsWith(lastTyped)) lastWords else emptySet()
        lastTyped = key
        val guess = if (key.isEmpty()) following(pairCounts, chances, context.isSentenceStart) else matching(key, typed, pairCounts, chances, stay)
        lastWords = guess.words.map { it.lowercase() }.toSet()
        return guess
    }

    private fun following(pairCounts: Map<String, Int>, chances: Map<String, Float>, isSentenceStart: Boolean): Guess {
        val scores = HashMap<String, Int>()
        for (word in chances.keys + pairCounts.keys) scores[word] = sequenceBonus(chances[word]) + (pairCounts[word] ?: 0) * PAIR_BONUS
        val ranked = scores.entries.sortedByDescending { it.value }
        val letters = HashMap<Char, Double>()
        ranked.forEach { (word, score) -> letters.merge(word.first(), 2.0.pow(score.coerceAtMost(WEIGHT_CEILING) / WEIGHT_OCTAVE), Double::plus) }
        val words = ranked.take(LIMIT).map { (word) ->
            val spelling = learned[word]?.spelling ?: dictionarySpelling(word)
            if (isSentenceStart) spelling.replaceFirstChar { it.uppercase() } else spelling
        }
        return Guess(words, normalised(letters))
    }

    private fun matching(key: String, typed: String, pairCounts: Map<String, Int>, chances: Map<String, Float>, stay: Set<String>): Guess {
        val budget = when {
            key.length < 2 -> 0f
            key.length < LONG_WORD -> ONE_CORRECTION
            else -> TWO_CORRECTIONS
        }
        val scores = HashMap<String, Int>()
        val matched = HashSet<String>()
        val letters = HashMap<Char, Double>()
        fun take(candidate: String, word: String, base: Int, cost: Float, language: Int) {
            val score = base + languageBonus(language) + (learned[candidate]?.count ?: 0) * WORD_BONUS + (pairCounts[candidate] ?: 0) * PAIR_BONUS + sequenceBonus(chances[candidate]) +
                (if (candidate in stay) STAY_BONUS else 0) - (cost * CORRECTION_PENALTY).toInt()
            if (score > (scores[word] ?: Int.MIN_VALUE)) scores[word] = score
            if (candidate.length > key.length) letters.merge(candidate[key.length], 2.0.pow(score.coerceAtMost(WEIGHT_CEILING) / WEIGHT_OCTAVE), Double::plus)
        }
        val all = entries
        search(all, key, 0, 0, all.size, 0f, budget) { low, high, cost ->
            for (index in low until high) {
                val entry = all[index]
                take(entry.key, entry.word, entry.frequency, cost, entry.language)
                matched.add(entry.key)
            }
        }
        for ((learnedKey, word) in learned) {
            if (learnedKey in matched) continue
            val cost = correctionCost(learnedKey, key) ?: continue
            if (cost <= budget) take(learnedKey, word.spelling, LEARNED_BASE, cost, word.language)
        }
        val words = scores.entries.sortedByDescending { it.value }.map { cased(it.key, typed) }.distinct().take(LIMIT)
        return Guess(words, normalised(letters))
    }

    fun learn(text: String, word: String) {
        if (word.length < 2) return
        val context = contextOf(text)
        val key = word.lowercase()
        val entry = learned.getOrPut(key) { Learned(word, 0, -1) }
        entry.count++
        if (share >= LANGUAGE_DECIDED) entry.language = 0 else if (share <= -LANGUAGE_DECIDED) entry.language = 1
        if (!context.isSentenceStart || word.first().isLowerCase()) entry.spelling = word
        pairs.getOrPut(context.pair) { HashMap() }.merge(key, 1, Int::plus)
        context.triple?.let { pairs.getOrPut(it) { HashMap() }.merge(key, 1, Int::plus) }
        isChanged = true
    }

    fun save() {
        val context = context ?: return
        if (!isChanged) return
        isChanged = false
        val words = JSONObject()
        learned.forEach { (key, word) -> words.put(key, JSONObject().put("spelling", word.spelling).put("count", word.count).put("language", word.language)) }
        val following = JSONObject()
        pairs.forEach { (previous, counts) -> following.put(previous, JSONObject(counts as Map<*, *>)) }
        val text = JSONObject().put("words", words).put("pairs", following).toString()
        thread(name = "learned") { File(context.filesDir, LEARNED_FILE).writeText(text) }
    }

    private fun contextOf(text: String): WordContext {
        val sentence = text.substring(text.indexOfLast { it in SENTENCE_ENDS } + 1).replace('\u2019', '\'').lowercase()
        val words = wordPattern.findAll(sentence).map { it.value }.toList()
        return when (words.size) {
            0 -> WordContext(SENTENCE_START, null, true)
            1 -> WordContext(words[0], "$SENTENCE_START ${words[0]}", false)
            else -> WordContext(words.last(), "${words[words.size - 2]} ${words.last()}", false)
        }
    }

    private fun sequenceChances(context: WordContext): Map<String, Float> {
        val chances = HashMap<String, Float>()
        sequences.forEachIndexed { language, lines ->
            val weight = if (language == 0) (1 + share) / 2 else (1 - share) / 2
            val triple = context.triple?.let { followersOf(lines, it) }
            val pairShare = if (triple == null) 1f else 1 - TRIPLE_SHARE
            followersOf(lines, context.pair)?.forEach { (word, chance) -> chances.merge(word, weight * pairShare * chance, Float::plus) }
            triple?.forEach { (word, chance) -> chances.merge(word, weight * TRIPLE_SHARE * chance, Float::plus) }
        }
        return chances
    }

    private fun followersOf(lines: Array<String>, context: String): List<Pair<String, Float>>? {
        val prefix = context + "\t"
        var start = 0
        var end = lines.size
        while (start < end) {
            val middle = (start + end) ushr 1
            if (lines[middle] < prefix) start = middle + 1 else end = middle
        }
        val line = lines.getOrNull(start)?.takeIf { it.startsWith(prefix) } ?: return null
        val parts = line.split('\t')
        val total = parts[1].toFloat()
        return parts[2].split(' ').chunked(2).map { (word, count) -> word to count.toFloat() / total }
    }

    private fun sequenceBonus(chance: Float?): Int {
        if (chance == null || chance <= 0f) return 0
        return (SEQUENCE_WEIGHT + WEIGHT_OCTAVE * kotlin.math.log2(chance.toDouble())).toInt().coerceAtLeast(0)
    }

    private fun dictionarySpelling(key: String): String {
        val all = entries
        val index = lowerBound(all, key)
        return all.getOrNull(index)?.takeIf { it.key == key }?.word ?: key
    }

    private fun languageBonus(language: Int) = when (language) {
        0 -> (share * LANGUAGE_WEIGHT).toInt()
        1 -> (-share * LANGUAGE_WEIGHT).toInt()
        else -> 0
    }

    private fun languageShare(text: String): Float {
        val all = entries
        var votes = 0f
        var count = 0
        for (word in text.split(wordBreak).filter { it.length > 1 }.takeLast(CONTEXT_WORDS)) {
            val key = word.lowercase()
            val evidence = FloatArray(LANGUAGES.size)
            var index = lowerBound(all, key)
            while (index < all.size && all[index].key == key) {
                val entry = all[index]
                evidence[entry.language] += 2.0.pow((entry.frequency - FREQUENCY_FLOOR) / WEIGHT_OCTAVE).toFloat()
                index++
            }
            learned[key]?.language?.takeIf { it >= 0 }?.let { evidence[it] += 1f }
            val total = evidence[0] + evidence[1]
            if (total == 0f) continue
            votes += (evidence[0] - evidence[1]) / total
            count++
        }
        return votes / (count + 1)
    }

    private fun lowerBound(all: Array<Entry>, key: String): Int {
        var start = 0
        var end = all.size
        while (start < end) {
            val middle = (start + end) ushr 1
            if (all[middle].key < key) start = middle + 1 else end = middle
        }
        return start
    }

    private fun cased(word: String, typed: String) = when {
        typed.length > 1 && typed.all { it.isUpperCase() } -> word.uppercase()
        typed.first().isUpperCase() -> word.replaceFirstChar { it.uppercase() }
        else -> word
    }

    private fun normalised(letters: Map<Char, Double>): Map<Char, Float> {
        val top = letters.filterKeys { it.isLetter() }.values.maxOrNull() ?: return emptyMap()
        return letters.filterKeys { it.isLetter() }.mapValues { (it.value / top).toFloat() }
    }

    private fun search(all: Array<Entry>, key: String, position: Int, low: Int, high: Int, cost: Float, budget: Float, visit: (Int, Int, Float) -> Unit) {
        if (low >= high) return
        if (position == key.length) {
            visit(low, high, cost)
            return
        }
        val typed = key[position]
        descend(all, key, position, low, high, typed, cost, budget, visit)
        neighbours[typed]?.forEach {
            if (cost + it.distance <= budget) descend(all, key, position, low, high, it.character, cost + it.distance, budget, visit)
        }
    }

    private fun descend(all: Array<Entry>, key: String, position: Int, low: Int, high: Int, character: Char, cost: Float, budget: Float, visit: (Int, Int, Float) -> Unit) {
        val from = firstFrom(all, position, character, low, high)
        search(all, key, position + 1, from, firstFrom(all, position, character + 1, from, high), cost, budget, visit)
    }

    private fun firstFrom(all: Array<Entry>, position: Int, character: Char, low: Int, high: Int): Int {
        var start = low
        var end = high
        while (start < end) {
            val middle = (start + end) ushr 1
            val key = all[middle].key
            if (key.length <= position || key[position] < character) start = middle + 1 else end = middle
        }
        return start
    }

    private fun correctionCost(candidate: String, typed: String): Float? {
        if (candidate.length < typed.length) return null
        var cost = 0f
        for (index in typed.indices) {
            val wanted = typed[index]
            val actual = candidate[index]
            if (wanted != actual) cost += neighbours[wanted]?.firstOrNull { it.character == actual }?.distance ?: return null
        }
        return cost
    }

    private fun neighboursOf(rows: List<List<Key>>): Map<Char, List<Neighbour>> {
        val centres = HashMap<Char, FloatArray>()
        rows.forEachIndexed { rowIndex, row ->
            var left = 0f
            row.forEach { key ->
                val letter = (key as? Key.Character)?.text?.singleOrNull()?.takeIf { it.isLetter() }
                if (letter != null) centres[letter] = floatArrayOf(left + key.weight / 2, rowIndex * ROW_PITCH)
                left += key.weight
            }
        }
        return centres.mapValues { (letter, centre) ->
            centres.mapNotNull { (other, point) ->
                val distance = hypot(centre[0] - point[0], centre[1] - point[1])
                if (other == letter || distance > NEIGHBOUR_REACH) null else Neighbour(other, distance)
            }
        }
    }

    private fun loadDictionary(context: Context): Array<Entry> {
        val loaded = ArrayList<Entry>()
        LANGUAGES.forEachIndexed { language, name ->
            context.assets.open("dictionary/$name.txt").bufferedReader().useLines { lines ->
                lines.forEach { line ->
                    val tab = line.indexOf('\t')
                    if (tab > 0) loaded.add(Entry(line.substring(0, tab).lowercase(), line.substring(0, tab), line.substring(tab + 1).trim().toInt(), language))
                }
            }
        }
        loaded.sortBy { it.key }
        return loaded.toTypedArray()
    }

    private fun loadLearned(context: Context) {
        val file = File(context.filesDir, LEARNED_FILE)
        if (!file.exists()) return
        val json = runCatching { JSONObject(file.readText()) }.getOrNull() ?: return
        val words = json.optJSONObject("words") ?: return
        words.keys().forEach { key ->
            val word = words.getJSONObject(key)
            learned[key] = Learned(word.getString("spelling"), word.getInt("count"), word.optInt("language", -1))
        }
        val following = json.optJSONObject("pairs") ?: return
        following.keys().forEach { previous ->
            val counts = following.getJSONObject(previous)
            pairs[previous] = HashMap<String, Int>().apply { counts.keys().forEach { put(it, counts.getInt(it)) } }
        }
    }
}
