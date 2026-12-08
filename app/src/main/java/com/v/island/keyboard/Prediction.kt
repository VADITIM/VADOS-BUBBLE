package com.v.island.keyboard

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.text.Normalizer
import kotlin.concurrent.thread
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.pow

class Tap(val character: Char, val offsetX: Float, val offsetY: Float, val rowPitch: Float)

object Prediction {
    private const val LIMIT = 3
    private const val LEARNED_FILE = "learned.json"
    private val LANGUAGES = listOf("de", "en")
    private val wordBreak = Regex("[^\\p{L}']+")
    // Mirrors tools/word-sequences/build.py: the word pattern, the sentence ends, the sentence-start token and the "context<TAB>total<TAB>word count ..." lines sorted by context.
    private val wordPattern = Regex("\\p{L}+(?:'\\p{L}+)*")
    private const val SENTENCE_ENDS = ".!?\n"
    private const val SENTENCE_START = "<s>"

    private const val ROW_PITCH = 1.45f
    private const val SPREAD_ACROSS = 0.5f
    private const val SPREAD_DOWN = 0.45f
    private const val SPATIAL_CEILING = 7f
    private const val AIM_RATE = 0.04f
    private const val AIM_LIMIT = 0.35f
    private const val AIM_REACH = 0.75f

    private const val MISSED_LETTER = 3.6f
    private const val EXTRA_LETTER = 3.6f
    private const val SWAPPED_LETTERS = 3f
    private const val DOUBLED_LETTER = 1f
    private const val SPELLED_OUT = 0.5f
    private val spelledOut = mapOf('ä' to "ae", 'ö' to "oe", 'ü' to "ue", 'ß' to "ss")
    private const val MISSED_APOSTROPHE = 0.4f
    private const val ACCENT = 0.8f
    private const val EDITS_FROM = 3
    private const val CORRECTED_COMPLETION = 0.8f
    private const val CORRECTION_FREE = 0.4f
    private const val CORRECTION_MARGIN = 1f
    private const val KNOWN_COUNT = 2f
    private const val SEARCH_STEPS = 150_000

    private const val WEIGHT_OCTAVE = 16.0
    private const val DISCOUNT = 0.75f
    private const val UNSEEN = 1e-8f
    private const val USER_SHARE = 0.45f
    private const val USER_RAMP = 400f
    private const val HALF_LIFE = 20_000.0
    private const val CACHE_SHARE = 0.05f
    private const val CACHE_FADE = 0.97f
    private const val NEAR_SHARE = 0.07f
    private const val NEAR_WINDOW = 12
    private const val NEAR_KEEP = 40
    private const val NEAR_FOLLOWERS = 8
    private const val FUNCTION_WORD = 190
    private const val STAY = 0.6f
    private const val NEXT_LETTER_TEMPERATURE = 2f
    private const val LANGUAGE_DECIDED = 0.3f
    private const val CONTEXT_WORDS = 12

    private const val MATCHED = 0
    private const val MISSED = 1
    private const val EXTRA = 2

    class Guess(val words: List<String>, val nextLetters: Map<Char, Float>, val correction: String? = null)
    private class Entry(val key: String, val word: String, val frequency: Int, val unigram: Float, val language: Int)
    private class Learned(var spelling: String, var count: Float, var seen: Long, var language: Int)
    private class WordContext(val pair: String, val triple: String?, val isSentenceStart: Boolean)
    private class Followers(val chances: Map<String, Float>, val rest: Float)

    private class Candidate {
        var spelling = ""
        var spellingWeight = -1f
        var cost = Float.MAX_VALUE
        var depth = 0
        val unigram = FloatArray(2)
    }

    @Volatile private var entries: Array<Entry> = emptyArray()
    private var sequences: List<Array<String>> = emptyList()
    private var firstLetters: List<Map<Char, Float>> = emptyList()
    private val learned = HashMap<String, Learned>()
    private var learnedEntries: Array<Entry> = emptyArray()
    private var isLearnedSorted = true
    private var learnedTotal = -1f
    private var clock = 0L
    private val pairs = HashMap<String, HashMap<String, Int>>()
    private val near = HashMap<String, HashMap<String, Int>>()
    private val aims = HashMap<Char, FloatArray>()
    private val centres = centresOf(layouts.getValue(Layer.Letters))
    private val baseLetters = HashMap<Char, Char?>()
    private var rowPitch = ROW_PITCH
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
        firstLetters = LANGUAGES.indices.map { language ->
            val letters = HashMap<Char, Float>()
            entries.forEach { if (it.language == language) letters.merge(it.key.first(), it.unigram, Float::plus) }
            letters
        }
        sequences = LANGUAGES.map { name -> application.assets.open("dictionary/$name.next.txt").bufferedReader().readLines().toTypedArray() }
    }

    fun guess(typed: String, before: String, taps: List<Tap>, isReplacing: Boolean): Guess {
        val text = before.dropLast(typed.length)
        share = languageShare(text)
        val wordContext = contextOf(text)
        val model = modelOf(text, wordContext)
        val key = typed.lowercase()
        val stay = if (key.length == lastTyped.length + 1 && key.startsWith(lastTyped)) lastWords else emptySet()
        lastTyped = key
        val guess = if (key.isEmpty()) following(model, wordContext.isSentenceStart) else matching(key, typed, taps, model, stay, isReplacing)
        lastWords = guess.words.map { it.lowercase() }.toSet()
        return guess
    }

    private fun following(model: Model, isSentenceStart: Boolean): Guess {
        val keys = HashSet<String>()
        model.baseTriple.forEach { it?.chances?.keys?.let(keys::addAll) }
        model.basePair.forEach { it?.chances?.keys?.let(keys::addAll) }
        model.userTriple?.keys?.let(keys::addAll)
        model.userPair?.keys?.let(keys::addAll)
        model.near.entries.sortedByDescending { it.value }.take(NEAR_FOLLOWERS).forEach { keys.add(it.key) }
        val chances = keys.associateWith { model.chance(it, dictionaryUnigram(it)) }
        val letters = HashMap<Char, Float>()
        chances.forEach { (word, chance) -> letters.merge(word.first(), chance, Float::plus) }
        val rest = (1f - chances.values.sum()).coerceAtLeast(0f)
        firstLetters.forEachIndexed { language, distribution -> distribution.forEach { (letter, chance) -> letters.merge(letter, rest * model.languageWeights[language] * chance, Float::plus) } }
        val words = chances.entries.sortedByDescending { it.value }.take(LIMIT).map { (word) ->
            val spelling = spellingOf(word)
            if (isSentenceStart) spelling.replaceFirstChar { it.uppercase() } else spelling
        }
        return Guess(words, normalised(letters))
    }

    private fun matching(key: String, typed: String, taps: List<Tap>, model: Model, stay: Set<String>, isReplacing: Boolean): Guess {
        val costs = spatialCosts(key, aligned(key, taps))
        val budget = when {
            key.length < 2 -> 1.5f
            key.length < 4 -> 4.5f
            key.length < 6 -> 7f
            else -> 9.5f
        }
        val candidates = HashMap<String, Candidate>()
        val visit = { entry: Entry, cost: Float, depth: Int ->
            val candidate = candidates.getOrPut(entry.key) { Candidate() }
            if (cost < candidate.cost) {
                candidate.cost = cost
                candidate.depth = depth
            }
            if (entry.language >= 0) candidate.unigram[entry.language] = entry.unigram
            if (entry.unigram > candidate.spellingWeight) {
                candidate.spelling = entry.word
                candidate.spellingWeight = entry.unigram
            }
        }
        Search(entries, key, costs, budget, visit).walk(0, entries.size, 0, 0, 0f, MATCHED)
        val ownWords = sortedLearned()
        Search(ownWords, key, costs, budget, visit).walk(0, ownWords.size, 0, 0, 0f, MATCHED)
        val scores = HashMap<String, Float>(candidates.size)
        candidates.forEach { (word, candidate) ->
            val completion = if (candidate.cost > CORRECTION_FREE) (word.length - candidate.depth) * CORRECTED_COMPLETION else 0f
            scores[word] = ln(model.chance(word, candidate.unigram)) - candidate.cost - completion + (if (word in stay) STAY else 0f)
        }
        val best = scores.values.maxOrNull() ?: return Guess(emptyList(), emptyMap())
        val letters = HashMap<Char, Float>()
        candidates.forEach { (word, candidate) ->
            if (word.length > candidate.depth) letters.merge(word[candidate.depth], exp((scores.getValue(word) - best) / NEXT_LETTER_TEMPERATURE), Float::plus)
        }
        if (isReplacing) scores.remove(key)
        val ranked = scores.entries.sortedByDescending { it.value }
        val words = ranked.map { (word) -> cased(learned[word]?.spelling ?: candidates.getValue(word).spelling, typed) }.distinct().take(LIMIT)
        val top = ranked.firstOrNull()
        val isSure = top != null && (ranked.size < 2 || top.value - ranked[1].value >= CORRECTION_MARGIN) && top.key.length - candidates.getValue(top.key).depth <= 1
        val correction = if (!isReplacing && isSure && key.length >= 2 && !isKnown(key)) words.first() else null
        return Guess(words, normalised(letters), correction)
    }

    private class Search(val all: Array<Entry>, val typed: String, val costs: Array<Map<Char, Float>>, val budget: Float, val visit: (Entry, Float, Int) -> Unit) {
        private val isEditing = typed.length >= EDITS_FROM
        private val editLimit = if (typed.length < 5) 1 else 2
        private var steps = 0

        fun walk(low: Int, high: Int, depth: Int, position: Int, cost: Float, last: Int, edits: Int = 0) {
            if (low >= high || steps > SEARCH_STEPS) return
            steps++
            if (position == typed.length) {
                if (last == EXTRA) {
                    var index = low
                    while (index < high && all[index].key.length == depth) visit(all[index++], cost, depth)
                    return
                }
                steps += high - low
                for (index in low until high) visit(all[index], cost, depth)
                return
            }
            val canEdit = isEditing && edits < editLimit
            if (canEdit && last != MISSED) {
                val extra = if (position > 0 && typed[position] == typed[position - 1]) DOUBLED_LETTER else EXTRA_LETTER
                if (cost + extra <= budget) walk(low, high, depth, position + 1, cost + extra, EXTRA, edits + 1)
            }
            var start = low
            while (start < high && all[start].key.length <= depth) start++
            while (start < high) {
                val character = all[start].key[depth]
                val end = firstFrom(all, depth, character + 1, start, high)
                step(start, end, depth, position, cost, last, edits, character)
                start = end
            }
        }

        private fun step(low: Int, high: Int, depth: Int, position: Int, cost: Float, last: Int, edits: Int, character: Char) {
            val canEdit = isEditing && edits < editLimit
            spatialCost(costs[position], character)?.let { if (cost + it <= budget) walk(low, high, depth + 1, position + 1, cost + it, MATCHED, edits) }
            val missed = when {
                character == '\'' && position > 0 -> MISSED_APOSTROPHE
                !canEdit || last == EXTRA -> null
                depth > 0 && all[low].key[depth - 1] == character -> DOUBLED_LETTER
                else -> MISSED_LETTER
            }
            if (missed != null && cost + missed <= budget) walk(low, high, depth + 1, position, cost + missed, MISSED, if (character == '\'') edits else edits + 1)
            if (spelledOut[character]?.let { typed.startsWith(it, position) } == true && cost + SPELLED_OUT <= budget) walk(low, high, depth + 1, position + 2, cost + SPELLED_OUT, MATCHED, edits)
            if (canEdit && position + 1 < typed.length && character == typed[position + 1] && character != typed[position] && cost + SWAPPED_LETTERS <= budget) {
                val from = firstFrom(all, depth + 1, typed[position], low, high)
                walk(from, firstFrom(all, depth + 1, typed[position] + 1, from, high), depth + 2, position + 2, cost + SWAPPED_LETTERS, MATCHED, edits + 1)
            }
        }
    }

    private class Model(
        val languageWeights: FloatArray,
        val baseTriple: Array<Followers?>,
        val basePair: Array<Followers?>,
        val userTriple: Map<String, Int>?,
        val userPair: Map<String, Int>?,
        val cache: Map<String, Float>,
        val near: Map<String, Float>,
        val userShare: Float,
    ) {
        private val cacheShare = if (cache.isEmpty()) 0f else CACHE_SHARE
        private val nearShare = if (near.isEmpty()) 0f else NEAR_SHARE
        private val baseShare = 1f - userShare - cacheShare - nearShare

        fun chance(key: String, unigram: FloatArray): Float {
            var base = 0f
            for (language in languageWeights.indices) {
                val single = unigram[language].coerceAtLeast(UNSEEN)
                val pair = basePair[language]?.let { (it.chances[key] ?: 0f) + it.rest * single } ?: single
                val triple = baseTriple[language]?.let { (it.chances[key] ?: 0f) + it.rest * pair } ?: pair
                base += languageWeights[language] * triple
            }
            val user = wittenBell(userTriple, key, wittenBell(userPair, key, learnedChance(key)))
            return baseShare * base + userShare * user + cacheShare * (cache[key] ?: 0f) + nearShare * (near[key] ?: 0f)
        }

        private fun wittenBell(counts: Map<String, Int>?, key: String, lower: Float): Float {
            if (counts.isNullOrEmpty()) return lower
            val total = counts.values.sum()
            return ((counts[key] ?: 0) + counts.size * lower) / (total + counts.size)
        }
    }

    private fun modelOf(text: String, wordContext: WordContext): Model {
        val languageWeights = floatArrayOf((1 + share) / 2, (1 - share) / 2)
        val baseTriple = Array(LANGUAGES.size) { language -> wordContext.triple?.let { followersOf(sequences[language], it) } }
        val basePair = Array(LANGUAGES.size) { language -> followersOf(sequences[language], wordContext.pair) }
        val words = wordPattern.findAll(text.replace('’', '\'').lowercase()).map { it.value }.toList()
        val cache = HashMap<String, Float>()
        var weight = 1f
        for (word in words.asReversed()) {
            if (word.length >= 3) cache.merge(word, weight, Float::plus)
            weight *= CACHE_FADE
        }
        val cacheTotal = cache.values.sum()
        cache.replaceAll { _, value -> value / cacheTotal }
        val nearChances = HashMap<String, Float>()
        val linked = words.filter(::isContent).takeLast(NEAR_WINDOW).distinct().mapNotNull { near[it] }
        linked.forEach { links ->
            val total = links.values.sum().toFloat()
            links.forEach { (word, count) -> nearChances.merge(word, count / total / linked.size, Float::plus) }
        }
        val total = learnedTotal()
        return Model(languageWeights, baseTriple, basePair, wordContext.triple?.let { pairs[it] }, pairs[wordContext.pair], cache, nearChances, USER_SHARE * total / (total + USER_RAMP))
    }

    fun learn(text: String, word: String, typed: String, taps: List<Tap>) {
        if (word.length < 2) return
        clock++
        val wordContext = contextOf(text)
        val key = word.lowercase()
        val entry = learned.getOrPut(key) {
            isLearnedSorted = false
            Learned(word, 0f, clock, -1)
        }
        entry.count = decayed(entry) + 1f
        entry.seen = clock
        learnedTotal = -1f
        if (share >= LANGUAGE_DECIDED) entry.language = 0 else if (share <= -LANGUAGE_DECIDED) entry.language = 1
        if (!wordContext.isSentenceStart || word.first().isLowerCase()) entry.spelling = word
        pairs.getOrPut(wordContext.pair) { HashMap() }.merge(key, 1, Int::plus)
        wordContext.triple?.let { pairs.getOrPut(it) { HashMap() }.merge(key, 1, Int::plus) }
        learnNear(text, key)
        learnAim(key, typed.lowercase(), taps)
        isChanged = true
    }

    fun keep(word: String) {
        val key = word.lowercase()
        val entry = learned.getOrPut(key) {
            isLearnedSorted = false
            Learned(word, 0f, clock, -1)
        }
        entry.count = maxOf(decayed(entry), KNOWN_COUNT)
        entry.seen = clock
        learnedTotal = -1f
        isChanged = true
    }

    private fun learnNear(text: String, key: String) {
        if (!isContent(key)) return
        val around = wordPattern.findAll(text.replace('’', '\'').lowercase()).map { it.value }.filter(::isContent).toList().takeLast(NEAR_WINDOW).distinct()
        for (other in around) {
            if (other == key) continue
            link(other, key)
            link(key, other)
        }
    }

    private fun link(from: String, to: String) {
        val links = near.getOrPut(from) { HashMap() }
        links.merge(to, 1, Int::plus)
        if (links.size > NEAR_KEEP) links.remove(links.minBy { it.value }.key)
    }

    private fun learnAim(key: String, typed: String, taps: List<Tap>) {
        if (typed.length != key.length) return
        val aligned = aligned(typed, taps)
        key.forEachIndexed { index, intended ->
            val tap = aligned[index] ?: return@forEachIndexed
            val touched = centres[tap.character] ?: return@forEachIndexed
            val target = centres[intended] ?: return@forEachIndexed
            val offsetX = touched[0] + tap.offsetX - target[0]
            val offsetY = touched[1] + tap.offsetY - target[1]
            if (offsetX * offsetX + (offsetY * rowPitch).pow(2) > AIM_REACH * AIM_REACH) return@forEachIndexed
            val aim = aims.getOrPut(intended) { FloatArray(2) }
            aim[0] = (aim[0] + AIM_RATE * (offsetX - aim[0])).coerceIn(-AIM_LIMIT, AIM_LIMIT)
            aim[1] = (aim[1] + AIM_RATE * (offsetY - aim[1])).coerceIn(-AIM_LIMIT, AIM_LIMIT)
        }
    }

    fun save() {
        val context = context ?: return
        if (!isChanged) return
        isChanged = false
        val words = JSONObject()
        learned.forEach { (key, word) -> words.put(key, JSONObject().put("spelling", word.spelling).put("count", word.count.toDouble()).put("seen", word.seen).put("language", word.language)) }
        val following = JSONObject()
        pairs.forEach { (previous, counts) -> following.put(previous, JSONObject(counts as Map<*, *>)) }
        val linked = JSONObject()
        near.forEach { (word, links) -> linked.put(word, JSONObject(links as Map<*, *>)) }
        val aimed = JSONObject()
        aims.forEach { (letter, aim) -> aimed.put(letter.toString(), JSONArray().put(aim[0].toDouble()).put(aim[1].toDouble())) }
        val text = JSONObject().put("clock", clock).put("words", words).put("pairs", following).put("near", linked).put("aims", aimed).toString()
        thread(name = "learned") { File(context.filesDir, LEARNED_FILE).writeText(text) }
    }

    private fun aligned(typed: String, taps: List<Tap>): Array<Tap?> {
        val offset = taps.size - typed.length
        val isAligned = offset >= 0 && typed.indices.all { taps[offset + it].character == typed[it] }
        return Array(typed.length) { if (isAligned) taps[offset + it] else null }
    }

    private fun spatialCosts(typed: String, taps: Array<Tap?>): Array<Map<Char, Float>> = Array(typed.length) { position ->
        val character = typed[position]
        val centre = centres[character] ?: return@Array mapOf(character to 0f)
        val tap = taps[position]
        if (tap != null && tap.rowPitch > 0f) rowPitch = tap.rowPitch
        val x = centre[0] + (tap?.offsetX ?: 0f)
        val y = centre[1] + (tap?.offsetY ?: 0f)
        val distances = centres.mapValues { (letter, point) ->
            val aim = aims[letter]
            val across = (x - point[0] - (aim?.get(0) ?: 0f)) / SPREAD_ACROSS
            val down = (y - point[1] - (aim?.get(1) ?: 0f)) / SPREAD_DOWN
            (across * across + down * down) / 2
        }
        val nearest = distances.values.min()
        distances.mapValues { it.value - nearest }.filterValues { it <= SPATIAL_CEILING }
    }

    private fun spatialCost(costs: Map<Char, Float>, character: Char): Float? {
        costs[character]?.let { return it }
        val base = baseLetters.getOrPut(character) {
            if (character == 'ß') 's' else Normalizer.normalize(character.toString(), Normalizer.Form.NFD).first().takeIf { it != character }
        } ?: return null
        return costs[base]?.plus(ACCENT)
    }

    private fun sortedLearned(): Array<Entry> {
        if (!isLearnedSorted) {
            learnedEntries = learned.map { (key, word) -> Entry(key, word.spelling, 0, 0f, -1) }.sortedBy { it.key }.toTypedArray()
            isLearnedSorted = true
        }
        return learnedEntries
    }

    private fun decayed(word: Learned) = (word.count * 0.5.pow((clock - word.seen) / HALF_LIFE)).toFloat()

    private fun learnedTotal(): Float {
        if (learnedTotal < 0f) learnedTotal = learned.values.sumOf { decayed(it).toDouble() }.toFloat()
        return learnedTotal
    }

    private fun learnedChance(key: String): Float {
        val word = learned[key] ?: return 0f
        val total = learnedTotal()
        return if (total > 0f) decayed(word) / total else 0f
    }

    fun isKnown(word: String): Boolean {
        val key = word.lowercase()
        if ((learned[key]?.let(::decayed) ?: 0f) >= KNOWN_COUNT) return true
        val index = lowerBound(entries, key)
        return entries.getOrNull(index)?.key == key
    }

    private fun isContent(key: String): Boolean {
        if (key.length < 3) return false
        val all = entries
        var index = lowerBound(all, key)
        while (index < all.size && all[index].key == key) {
            if (all[index].frequency >= FUNCTION_WORD) return false
            index++
        }
        return true
    }

    private fun dictionaryUnigram(key: String): FloatArray {
        val unigram = FloatArray(LANGUAGES.size)
        val all = entries
        var index = lowerBound(all, key)
        while (index < all.size && all[index].key == key) {
            unigram[all[index].language] = all[index].unigram
            index++
        }
        return unigram
    }

    private fun spellingOf(key: String): String {
        learned[key]?.let { return it.spelling }
        val all = entries
        var index = lowerBound(all, key)
        var best: Entry? = null
        while (index < all.size && all[index].key == key) {
            if (best == null || all[index].unigram > best.unigram) best = all[index]
            index++
        }
        return best?.word ?: key
    }

    private fun contextOf(text: String): WordContext {
        val sentence = text.substring(text.indexOfLast { it in SENTENCE_ENDS } + 1).replace('’', '\'').lowercase()
        val words = wordPattern.findAll(sentence).map { it.value }.toList()
        return when (words.size) {
            0 -> WordContext(SENTENCE_START, null, true)
            1 -> WordContext(words[0], "$SENTENCE_START ${words[0]}", false)
            else -> WordContext(words.last(), "${words[words.size - 2]} ${words.last()}", false)
        }
    }

    private fun followersOf(lines: Array<String>, context: String): Followers? {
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
        val chances = parts[2].split(' ').chunked(2).associate { (word, count) -> word to (count.toFloat() - DISCOUNT) / total }
        return Followers(chances, (1f - chances.values.sum()).coerceIn(0f, 1f))
    }

    private fun languageShare(text: String): Float {
        var votes = 0f
        var count = 0
        for (word in text.split(wordBreak).filter { it.length > 1 }.takeLast(CONTEXT_WORDS)) {
            val key = word.lowercase()
            val evidence = dictionaryUnigram(key)
            val total = evidence[0] + evidence[1]
            if (total > 0f) votes += (evidence[0] - evidence[1]) / total
            else when (learned[key]?.language) {
                0 -> votes += 1f
                1 -> votes -= 1f
                else -> continue
            }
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

    private fun cased(spelling: String, typed: String) = when {
        typed.length > 1 && typed.all { it.isUpperCase() } -> spelling.uppercase()
        typed.first().isUpperCase() -> spelling.replaceFirstChar { it.uppercase() }
        else -> spelling
    }

    private fun normalised(letters: Map<Char, Float>): Map<Char, Float> {
        val top = letters.filterKeys { it.isLetter() }.values.maxOrNull()?.takeIf { it > 0f } ?: return emptyMap()
        return letters.filterKeys { it.isLetter() }.mapValues { it.value / top }
    }

    private fun centresOf(rows: List<List<Key>>): Map<Char, FloatArray> {
        val centres = HashMap<Char, FloatArray>()
        rows.forEachIndexed { rowIndex, row ->
            var left = 0f
            row.forEach { key ->
                val letter = (key as? Key.Character)?.text?.singleOrNull()?.takeIf { it.isLetter() }
                if (letter != null) centres[letter] = floatArrayOf(left + key.weight / 2, rowIndex.toFloat())
                left += key.weight
            }
        }
        return centres
    }

    private fun loadDictionary(context: Context): Array<Entry> {
        val loaded = ArrayList<Entry>()
        LANGUAGES.forEachIndexed { language, name ->
            val lines = context.assets.open("dictionary/$name.txt").bufferedReader().useLines { lines ->
                lines.mapNotNull { line ->
                    val tab = line.indexOf('\t')
                    if (tab > 0) line.substring(0, tab) to line.substring(tab + 1).trim().toInt() else null
                }.toList()
            }
            val total = lines.sumOf { 2.0.pow(it.second / WEIGHT_OCTAVE) }
            lines.forEach { (word, frequency) -> loaded.add(Entry(word.lowercase(), word, frequency, (2.0.pow(frequency / WEIGHT_OCTAVE) / total).toFloat(), language)) }
        }
        loaded.sortBy { it.key }
        return loaded.toTypedArray()
    }

    private fun loadLearned(context: Context) {
        val file = File(context.filesDir, LEARNED_FILE)
        if (!file.exists()) return
        val json = runCatching { JSONObject(file.readText()) }.getOrNull() ?: return
        clock = json.optLong("clock", 0L)
        json.optJSONObject("words")?.let { words ->
            words.keys().forEach { key ->
                val word = words.getJSONObject(key)
                learned[key] = Learned(word.getString("spelling"), word.getDouble("count").toFloat(), word.optLong("seen", clock), word.optInt("language", -1))
            }
        }
        isLearnedSorted = false
        readCounts(json.optJSONObject("pairs"), pairs)
        readCounts(json.optJSONObject("near"), near)
        json.optJSONObject("aims")?.let { aimed ->
            aimed.keys().forEach { letter ->
                val aim = aimed.getJSONArray(letter)
                aims[letter.first()] = floatArrayOf(aim.getDouble(0).toFloat(), aim.getDouble(1).toFloat())
            }
        }
    }

    private fun readCounts(json: JSONObject?, into: HashMap<String, HashMap<String, Int>>) {
        json ?: return
        json.keys().forEach { from ->
            val counts = json.getJSONObject(from)
            into[from] = HashMap<String, Int>().apply { counts.keys().forEach { put(it, counts.getInt(it)) } }
        }
    }
}
