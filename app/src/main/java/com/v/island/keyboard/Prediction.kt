package com.v.island.keyboard

import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.InputStream
import java.text.Normalizer
import kotlin.concurrent.thread
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.sqrt

class Tap(val character: Char, val offsetX: Float, val offsetY: Float, val rowPitch: Float, val isHurried: Boolean = false)

object Prediction {
    const val LEARNED_FILE = "learned.json"
    private const val LIMIT = 3
    private const val ALTERNATIVES = 5
    private const val RANKED = 8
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
    // Mirrors NOISE_ACROSS and NOISE_DOWN in tools/typing-bench/Bench.kt: the touch noise the general spreads were tuned against.
    private const val TYPICAL_ACROSS = 0.2f
    private const val TYPICAL_DOWN = 0.17f
    private const val SPREAD_RATE = 0.03f
    private const val SPREAD_TAPS = 50f
    private const val SPREAD_LOWEST = 0.7f
    private const val SPREAD_HIGHEST = 1.5f
    private const val HURRIED_SPREAD = 1.25f

    private const val MISSED_LETTER = 3f
    private const val EXTRA_LETTER = 3.6f
    private const val SWAPPED_LETTERS = 2.5f
    private const val DOUBLED_LETTER = 1f
    private const val SPELLED_OUT = 0.5f
    private val spelledOut = mapOf('ä' to "ae", 'ö' to "oe", 'ü' to "ue", 'ß' to "ss")
    private const val MISSED_APOSTROPHE = 0.4f
    private const val ACCENT = 0.8f
    private const val EDITS_FROM = 3
    private const val CORRECTED_COMPLETION = 0.8f
    private const val CORRECTION_FREE = 0.4f
    private const val CORRECTION_MARGIN = 1.5f
    private const val TYPED_AS_IS = -16f
    private const val FINISHED_WORD = 2f
    private const val VARIANT_MARGIN = 2f
    private const val CORRECTED_FROM = 3
    private const val NOT_CORRECTED_AFTER = "@/.:_#\\"
    private const val KNOWN_COUNT = 1.8f
    private const val FORGOTTEN_USES = 2
    private const val SEARCH_STEPS = 150_000
    private const val INDEXED_FROM = 16
    private const val COST_TABLE = 256
    private const val CANDIDATES = 4096

    private const val MISSED_SPACE = 1.5f
    private const val SPLITS = 2
    private const val SPACE_SLIP = 3f
    private const val SPACE_NEIGHBOURS = "cvbn"
    private const val SPLIT_FROM = 5
    private const val COMPOUND_FROM = 8
    private const val COMPOUND_PART = 3
    private val linkingLetters = listOf("", "s", "es", "n", "en")
    private val inflections = listOf("", "e", "st", "t", "est", "et", "en", "n", "te", "ten", "test")
    private val separablePrefixes = listOf("zurück", "zusammen", "weiter", "heraus", "herein", "hinaus", "hinein", "vorbei", "nach", "fest", "fort", "her", "hin", "los", "mit", "vor", "weg", "auf", "aus", "ein", "ab", "an", "bei", "zu")
    private const val RECONSIDER_MARGIN = 2f
    private const val FORMED = 0.3f
    private const val FORMED_FROM = 2
    private const val FORMED_FROM_INFINITIVE = 5
    private const val COMPOUND = 2f
    private const val COMPOUND_FROM_TYPED = 5
    private const val COMPOUND_TAIL = 2
    private const val COMPOUND_SCAN = 3000
    private const val COMPOUND_FREQUENCY = 90
    private const val RECENT_TEXT = 400
    private const val RECENT_WORDS = 40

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

    class Scored(val word: String, val score: Float)
    class Guess(val words: List<String>, val nextLetters: Map<Char, Float>, val correction: String? = null, val alternatives: List<Scored> = emptyList())
    private class Entry(val key: String, val word: String, val frequency: Int, val unigram: Float, val language: Int)
    private class Learned(var spelling: String, var count: Float, var seen: Long, var language: Int)
    private class WordContext(val pair: String, val triple: String?, val isSentenceStart: Boolean)
    private class Followers(val chances: Map<String, Float>, val rest: Float)
    private class Option(val key: String, val spelling: String, val score: Float, val remaining: Int)

    private class Aim {
        var x = 0f
        var y = 0f
        var varianceX = TYPICAL_ACROSS * TYPICAL_ACROSS
        var varianceY = TYPICAL_DOWN * TYPICAL_DOWN
        var count = 0f
    }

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
    private val aims = HashMap<Char, Aim>()
    private val refused = HashSet<String>()
    private val forgotten = HashMap<String, Int>()
    private val centres = centresOf(layouts.getValue(Layer.Letters))
    private val children = HashMap<Int, IntArray>()
    private val baseLetters = HashMap<Char, Char?>()
    private var rowPitch = ROW_PITCH
    private var learnedFile: File? = null
    @Volatile private var isClearAsked = false
    private var isChanged = false
    private var lastTyped = ""
    private var lastWords = emptySet<String>()
    private var share = 0f

    fun attach(open: (String) -> InputStream, learnedFile: File) {
        if (this.learnedFile != null) return
        this.learnedFile = learnedFile
        loadLearned(learnedFile)
        entries = loadDictionary(open)
        firstLetters = LANGUAGES.indices.map { language ->
            val letters = HashMap<Char, Float>()
            entries.forEach { if (it.language == language) letters.merge(it.key.first(), it.unigram, Float::plus) }
            letters
        }
        sequences = LANGUAGES.map { name -> open("dictionary/$name.next.txt").bufferedReader().readLines().toTypedArray() }
    }

    fun guess(typed: String, before: String, taps: List<Tap>, isReplacing: Boolean, isCorrecting: Boolean = true): Guess {
        clearIfAsked()
        val text = before.dropLast(typed.length)
        share = languageShare(text)
        val wordContext = contextOf(text)
        val model = modelOf(text, wordContext)
        val key = typed.lowercase()
        val stay = if (key.length == lastTyped.length + 1 && key.startsWith(lastTyped)) lastWords else emptySet()
        lastTyped = key
        val guess = if (key.isEmpty()) following(model, wordContext.isSentenceStart) else matching(key, typed, taps, text, wordContext, model, grammarOf(text), stay, isReplacing, isCorrecting)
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
        keys.removeAll { it in forgotten || !isWord(it) }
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

    private fun grammarOf(text: String): Grammar {
        val words = wordPattern.findAll(text.takeLast(RECENT_TEXT).replace('’', '\'').lowercase()).map { it.value }.toList()
        val sentence = wordPattern.findAll(text.substring(text.indexOfLast { it in SENTENCE_ENDS } + 1).replace('’', '\'').lowercase()).map { it.value }.toList()
        return Grammar.of(sentence, words.takeLast(RECENT_WORDS))
    }

    private fun matching(key: String, typed: String, taps: List<Tap>, text: String, wordContext: WordContext, model: Model, grammar: Grammar, stay: Set<String>, isReplacing: Boolean, isCorrecting: Boolean): Guess {
        val costs = spatialCosts(key, aligned(key, taps))
        val budget = when {
            key.length < 2 -> 1.5f
            key.length < 4 -> 4.5f
            key.length < 6 -> 7f
            else -> 9.5f
        }
        val candidates = HashMap<String, Candidate>(CANDIDATES)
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
        Search(entries, key, costs, budget, visit, children).walk(0, entries.size, 0, 0, 0f, MATCHED)
        val ownWords = sortedLearned()
        Search(ownWords, key, costs, budget, visit, null).walk(0, ownWords.size, 0, 0, 0f, MATCHED)
        val options = ArrayList<Option>(candidates.size + 1)
        val isForgetting = forgotten.isNotEmpty()
        candidates.forEach { (word, candidate) ->
            if (isForgetting && word in forgotten) return@forEach
            val completion = if (candidate.cost > CORRECTION_FREE) (word.length - candidate.depth) * CORRECTED_COMPLETION else 0f
            val score = ln(model.chance(word, candidate.unigram)) - candidate.cost - completion + (if (word in stay) STAY else 0f) + grammar.bonusOf(word, candidate.spelling)
            options.add(Option(word, candidate.spelling, score, word.length - candidate.depth))
        }
        options.addAll(splitsOf(key, text, model))
        grammar.subject?.let { subject -> options.addAll(formsOf(key, subject, candidates, model, grammar)) }
        if (share > -LANGUAGE_DECIDED) options.addAll(compoundsOf(key, candidates, model))
        if (options.isEmpty()) return Guess(emptyList(), emptyMap())
        val best = options.maxOf { it.score }
        val weights = FloatArray(COST_TABLE)
        options.forEach { option ->
            if (option.remaining == 0) return@forEach
            val next = option.key[option.key.length - option.remaining]
            if (next.code < COST_TABLE) weights[next.code] += exp((option.score - best) / NEXT_LETTER_TEMPERATURE)
        }
        val letters = HashMap<Char, Float>()
        weights.forEachIndexed { code, weight -> if (weight > 0f) letters[code.toChar()] = weight }
        val ranked = bestOf(options, RANKED, if (isReplacing) key else null)
        val words = ranked.map { cased(spellingFor(it), typed) }.distinct().take(LIMIT)
        val correction = if (isCorrecting && !isReplacing) correctionOf(key, typed, options, text, wordContext.isSentenceStart) else null
        val alternatives = ranked.take(ALTERNATIVES).map { Scored(cased(spellingFor(it), typed), it.score) }
        return Guess(words, normalised(letters), correction, alternatives)
    }

    private fun bestOf(options: List<Option>, count: Int, excluded: String?): List<Option> {
        val best = ArrayList<Option>(count + 1)
        for (option in options) {
            if (option.key == excluded || (best.size == count && option.score <= best.last().score)) continue
            var index = best.size
            while (index > 0 && best[index - 1].score < option.score) index--
            best.add(index, option)
            if (best.size > count) best.removeAt(count)
        }
        return best
    }

    private fun correctionOf(key: String, typed: String, options: List<Option>, text: String, isSentenceStart: Boolean): String? {
        if (key.length < 2 || key in refused) return null
        if (typed.length > 1 && typed.all { it.isUpperCase() }) return null
        if (text.takeLastWhile { !it.isWhitespace() }.any { it.isDigit() || it in NOT_CORRECTED_AFTER }) return null
        var top: Option? = null
        var score = Float.NEGATIVE_INFINITY
        var second = Float.NEGATIVE_INFINITY
        for (option in options) {
            if (option.remaining > 1) continue
            val decision = option.score - option.remaining * FINISHED_WORD
            if (decision > score) {
                second = score
                score = decision
                top = option
            } else if (decision > second) second = decision
        }
        if (top == null || top.key == key) return null
        if (typed.first().isUpperCase() && !isSentenceStart && share < LANGUAGE_DECIDED && !hasCapitalSpelling(top.key)) return null
        if (score - second < CORRECTION_MARGIN) return null
        val isVariant = plain(top.key) == plain(key)
        if (isKnown(key)) {
            val own = options.firstOrNull { it.key == key }?.score ?: return null
            if (!isVariant || score - own < VARIANT_MARGIN) return null
        } else if ((key.length < CORRECTED_FROM && !isVariant) || score - TYPED_AS_IS < CORRECTION_MARGIN) return null
        return cased(spellingFor(top), typed)
    }

    private fun spellingFor(option: Option) = learned[option.key]?.spelling ?: option.spelling

    private fun plain(word: String): String {
        val spelled = word.replace("'", "").replace("ß", "ss").replace("ä", "ae").replace("ö", "oe").replace("ü", "ue")
        return Normalizer.normalize(spelled, Normalizer.Form.NFD).filter { it.isLetter() }
    }

    private fun hasCapitalSpelling(key: String): Boolean {
        if (key.contains(' ')) return false
        learned[key]?.let { if (it.spelling.first().isUpperCase()) return true }
        val all = entries
        var index = lowerBound(all, key)
        while (index < all.size && all[index].key == key) {
            if (all[index].word.first().isUpperCase()) return true
            index++
        }
        return false
    }

    private fun splitsOf(key: String, text: String, model: Model): List<Option> {
        if (key.length < SPLIT_FROM || isKnown(key)) return emptyList()
        val splits = HashMap<String, Option>()
        fun consider(left: String, right: String, cost: Float) {
            if (!isWord(left) || !isWord(right) || left in forgotten || right in forgotten || isAcronym(left) || isAcronym(right)) return
            val after = "$text$left "
            val score = ln(model.chance(left, dictionaryUnigram(left))) + ln(modelOf(after, contextOf(after)).chance(right, dictionaryUnigram(right))) - cost
            val split = "$left $right"
            if ((splits[split]?.score ?: Float.NEGATIVE_INFINITY) < score) splits[split] = Option(split, spellingOf(left) + " " + spellingOf(right), score, 0)
        }
        for (index in 2..key.length - 2) {
            val left = key.substring(0, index)
            consider(left, key.substring(index), MISSED_SPACE)
            if (key[index] in SPACE_NEIGHBOURS && index + 3 <= key.length) consider(left, key.substring(index + 1), SPACE_SLIP)
        }
        return splits.values.sortedByDescending { it.score }.take(SPLITS)
    }

    private fun formsOf(key: String, subject: String, candidates: Map<String, Candidate>, model: Model, grammar: Grammar): List<Option> {
        if (key.length < FORMED_FROM) return emptyList()
        val formed = ArrayList<Option>()
        candidates.forEach { (word, candidate) ->
            if (word.length < FORMED_FROM_INFINITIVE || !word.endsWith("en") || word.endsWith("ern") || word.endsWith("eln") || candidate.unigram[0] <= 0f || !candidate.spelling.first().isLowerCase()) return@forEach
            val stem = word.dropLast(2)
            val form = stem + (Grammar.endingFor(subject, stem) ?: return@forEach)
            if (form == word || !form.startsWith(key) || candidates.containsKey(form)) return@forEach
            if (subject != "ich" && subject != "ihr" && !isGermanWord(stem + "te") && !isGermanWord("ge" + stem + "t")) return@forEach
            formed.add(Option(form, form, ln(model.chance(word, candidate.unigram)) - FORMED + grammar.bonusOf(form, form), form.length - key.length))
        }
        return formed
    }

    private fun compoundsOf(key: String, candidates: Map<String, Candidate>, model: Model): List<Option> {
        if (key.length < COMPOUND_FROM_TYPED) return emptyList()
        val built = HashMap<String, Option>()
        val all = entries
        if (candidates.keys.any { it.startsWith(key) }) return emptyList()
        for (index in COMPOUND_PART..key.length - COMPOUND_TAIL) {
            val head = key.substring(0, index)
            val rest = key.substring(index)
            for (link in linkingLetters) {
                val noun = head.dropLast(link.length)
                if (!head.endsWith(link) || noun.length < COMPOUND_PART || !(isNoun(noun) || (noun.length > COMPOUND_PART && isGermanWord(noun))) || frequencyOf(noun) < COMPOUND_FREQUENCY) continue
                val headChance = ln(model.chance(noun, dictionaryUnigram(noun)))
                val tails = ArrayList<Entry>()
                var mass = 0f
                var position = lowerBound(all, rest)
                var scanned = 0
                while (position < all.size && scanned++ < COMPOUND_SCAN && all[position].key.startsWith(rest)) {
                    val tail = all[position++]
                    if (tail.language != 0 || tail.key.length <= COMPOUND_PART || tail.frequency < COMPOUND_FREQUENCY || !tail.word.first().isUpperCase()) continue
                    mass += tail.unigram
                    tails.add(tail)
                }
                tails.maxByOrNull { it.unigram }?.let { tail ->
                    val word = head + tail.key
                    if (candidates.containsKey(word)) return@let
                    val score = headChance + ln(tail.unigram / mass) - COMPOUND
                    if ((built[word]?.score ?: Float.NEGATIVE_INFINITY) < score) built[word] = Option(word, spellingOf(noun) + link + tail.key, score, word.length - key.length)
                }
            }
        }
        return built.values.sortedByDescending { it.score }.take(1)
    }

    fun reconsider(before: String, alternatives: List<Scored>, next: String): String? {
        clearIfAsked()
        if (alternatives.size < 2) return null
        share = languageShare(before)
        val nextKey = next.lowercase()
        val unigram = dictionaryUnigram(nextKey)
        val totals = alternatives.map { alternative ->
            val text = "$before${alternative.word} "
            alternative.score + ln(modelOf(text, contextOf(text)).chance(nextKey, unigram))
        }
        val best = totals.indices.maxBy { totals[it] }
        return if (best != 0 && totals[best] - totals[0] >= RECONSIDER_MARGIN) alternatives[best].word else null
    }

    private class Search(val all: Array<Entry>, val typed: String, val costs: Array<FloatArray>, val budget: Float, val visit: (Entry, Float, Int) -> Unit, val index: HashMap<Int, IntArray>?) {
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
            val bounds = if (index != null && high - low > INDEXED_FROM) index.getOrPut((low shl 8) or depth) { childrenOf(low, high, depth) } else childrenOf(low, high, depth)
            for (child in 0 until bounds.size - 1) step(bounds[child], bounds[child + 1], depth, position, cost, last, edits, all[bounds[child]].key[depth])
        }

        private fun childrenOf(low: Int, high: Int, depth: Int): IntArray {
            var start = low
            while (start < high && all[start].key.length <= depth) start++
            val bounds = ArrayList<Int>()
            while (start < high) {
                bounds.add(start)
                start = if (high - start > INDEXED_FROM) firstFrom(all, depth, all[start].key[depth] + 1, start, high) else nextFrom(start, high, depth)
            }
            bounds.add(high)
            return bounds.toIntArray()
        }

        private fun nextFrom(start: Int, high: Int, depth: Int): Int {
            val character = all[start].key[depth]
            var end = start + 1
            while (end < high && all[end].key[depth] == character) end++
            return end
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
        private val userTripleTotal = userTriple?.values?.sum() ?: 0
        private val userPairTotal = userPair?.values?.sum() ?: 0

        fun chance(key: String, unigram: FloatArray): Float {
            var base = 0f
            for (language in languageWeights.indices) {
                val single = unigram[language].coerceAtLeast(UNSEEN)
                val pair = basePair[language]?.let { (it.chances[key] ?: 0f) + it.rest * single } ?: single
                val triple = baseTriple[language]?.let { (it.chances[key] ?: 0f) + it.rest * pair } ?: pair
                base += languageWeights[language] * triple
            }
            val user = wittenBell(userTriple, userTripleTotal, key, wittenBell(userPair, userPairTotal, key, learnedChance(key)))
            return baseShare * base + userShare * user + cacheShare * (cache[key] ?: 0f) + nearShare * (near[key] ?: 0f)
        }

        private fun wittenBell(counts: Map<String, Int>?, total: Int, key: String, lower: Float): Float {
            if (counts.isNullOrEmpty()) return lower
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
        clearIfAsked()
        if (word.length < 2) return
        val key = word.lowercase()
        forgotten[key]?.let { left ->
            isChanged = true
            if (left > 1) {
                forgotten[key] = left - 1
                return
            }
            forgotten.remove(key)
        }
        clock++
        val wordContext = contextOf(text)
        val entry = learned.getOrPut(key) { Learned(word, 0f, clock, -1) }
        entry.count = decayed(entry) + 1f
        entry.seen = clock
        isLearnedSorted = false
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
        clearIfAsked()
        val key = word.lowercase()
        refused.add(key)
        forgotten.remove(key)
        val entry = learned.getOrPut(key) { Learned(word, 0f, clock, -1) }
        entry.count = maxOf(decayed(entry), KNOWN_COUNT + 1f)
        entry.seen = clock
        isLearnedSorted = false
        learnedTotal = -1f
        isChanged = true
    }

    fun forget(word: String) {
        clearIfAsked()
        val key = word.lowercase()
        learned.remove(key)
        refused.remove(key)
        pairs.keys.removeAll { context -> key in context.split(' ') }
        pairs.values.forEach { it.remove(key) }
        near.remove(key)
        near.values.forEach { it.remove(key) }
        forgotten[key] = FORGOTTEN_USES
        isLearnedSorted = false
        learnedTotal = -1f
        isChanged = true
    }

    fun clear(file: File) {
        isClearAsked = true
        file.delete()
    }

    private fun clearIfAsked() {
        if (!isClearAsked) return
        isClearAsked = false
        learned.clear()
        pairs.clear()
        near.clear()
        aims.clear()
        refused.clear()
        forgotten.clear()
        clock = 0L
        isLearnedSorted = false
        learnedTotal = -1f
        isChanged = false
        learnedFile?.delete()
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
            if (tap.rowPitch <= 0f) return@forEachIndexed
            val touched = centres[tap.character] ?: return@forEachIndexed
            val target = centres[intended] ?: return@forEachIndexed
            val offsetX = touched[0] + tap.offsetX - target[0]
            val offsetY = touched[1] + tap.offsetY - target[1]
            if (offsetX * offsetX + (offsetY * rowPitch).pow(2) > AIM_REACH * AIM_REACH) return@forEachIndexed
            val aim = aims.getOrPut(intended) { Aim() }
            aim.x = (aim.x + AIM_RATE * (offsetX - aim.x)).coerceIn(-AIM_LIMIT, AIM_LIMIT)
            aim.y = (aim.y + AIM_RATE * (offsetY - aim.y)).coerceIn(-AIM_LIMIT, AIM_LIMIT)
            aim.varianceX += SPREAD_RATE * ((offsetX - aim.x).pow(2) - aim.varianceX)
            aim.varianceY += SPREAD_RATE * ((offsetY - aim.y).pow(2) - aim.varianceY)
            aim.count += 1f
        }
    }

    fun save() {
        clearIfAsked()
        val file = learnedFile ?: return
        if (!isChanged) return
        isChanged = false
        val words = JSONObject()
        learned.forEach { (key, word) -> words.put(key, JSONObject().put("spelling", word.spelling).put("count", word.count.toDouble()).put("seen", word.seen).put("language", word.language)) }
        val following = JSONObject()
        pairs.forEach { (previous, counts) -> following.put(previous, JSONObject(counts as Map<*, *>)) }
        val linked = JSONObject()
        near.forEach { (word, links) -> linked.put(word, JSONObject(links as Map<*, *>)) }
        val aimed = JSONObject()
        aims.forEach { (letter, aim) -> aimed.put(letter.toString(), JSONArray().put(aim.x.toDouble()).put(aim.y.toDouble()).put(aim.varianceX.toDouble()).put(aim.varianceY.toDouble()).put(aim.count.toDouble())) }
        val kept = JSONArray()
        refused.forEach { kept.put(it) }
        val text = JSONObject().put("clock", clock).put("words", words).put("pairs", following).put("near", linked).put("aims", aimed)
            .put("kept", kept).put("forgotten", JSONObject(forgotten as Map<*, *>)).toString()
        thread(name = "learned") { file.writeText(text) }
    }

    private fun aligned(typed: String, taps: List<Tap>): Array<Tap?> {
        val offset = taps.size - typed.length
        val isAligned = offset >= 0 && typed.indices.all { taps[offset + it].character == typed[it] }
        return Array(typed.length) { if (isAligned) taps[offset + it] else null }
    }

    private fun spatialCosts(typed: String, taps: Array<Tap?>): Array<FloatArray> = Array(typed.length) { position ->
        val table = FloatArray(COST_TABLE) { Float.NaN }
        val character = typed[position]
        val centre = centres[character]
        if (centre == null) {
            if (character.code < COST_TABLE) table[character.code] = 0f
            return@Array table
        }
        val tap = taps[position]
        if (tap != null && tap.rowPitch > 0f) rowPitch = tap.rowPitch
        val hurry = if (tap?.isHurried == true) HURRIED_SPREAD else 1f
        val x = centre[0] + (tap?.offsetX ?: 0f)
        val y = centre[1] + (tap?.offsetY ?: 0f)
        var nearest = Float.MAX_VALUE
        centres.forEach { (letter, point) ->
            val aim = aims[letter]
            val spreadX = SPREAD_ACROSS * personalSpread(aim?.count, aim?.varianceX, TYPICAL_ACROSS) * hurry
            val spreadY = SPREAD_DOWN * personalSpread(aim?.count, aim?.varianceY, TYPICAL_DOWN) * hurry
            val across = (x - point[0] - (aim?.x ?: 0f)) / spreadX
            val down = (y - point[1] - (aim?.y ?: 0f)) / spreadY
            val distance = (across * across + down * down) / 2 + ln(spreadX * spreadY / (SPREAD_ACROSS * SPREAD_DOWN))
            table[letter.code] = distance
            if (distance < nearest) nearest = distance
        }
        for (code in table.indices) if (!table[code].isNaN()) table[code] = (table[code] - nearest).takeIf { it <= SPATIAL_CEILING } ?: Float.NaN
        table
    }

    private fun personalSpread(count: Float?, variance: Float?, typical: Float): Float {
        if (count == null || variance == null) return 1f
        val share = (count / SPREAD_TAPS).coerceAtMost(1f)
        return (sqrt((1 - share) * typical * typical + share * variance) / typical).coerceIn(SPREAD_LOWEST, SPREAD_HIGHEST)
    }

    private fun spatialCost(costs: FloatArray, character: Char): Float? {
        if (character.code < COST_TABLE && !costs[character.code].isNaN()) return costs[character.code]
        val base = baseLetters.getOrPut(character) {
            if (character == 'ß') 's' else Normalizer.normalize(character.toString(), Normalizer.Form.NFD).first().takeIf { it != character }
        } ?: return null
        return if (base.code < COST_TABLE && !costs[base.code].isNaN()) costs[base.code] + ACCENT else null
    }

    private fun sortedLearned(): Array<Entry> {
        if (!isLearnedSorted) {
            learnedEntries = learned.filter { (key, word) -> key !in forgotten && decayed(word) >= KNOWN_COUNT }
                .map { (key, word) -> Entry(key, word.spelling, 0, 0f, -1) }.sortedBy { it.key }.toTypedArray()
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
        return isWord(key) || isInflected(key) || isSeparable(key) || (key.length >= COMPOUND_FROM && isCompound(key, 1))
    }

    private fun isWord(key: String): Boolean {
        if ((learned[key]?.let(::decayed) ?: 0f) >= KNOWN_COUNT) return true
        val all = entries
        return all.getOrNull(lowerBound(all, key))?.key == key
    }

    private fun isAcronym(key: String) = spellingOf(key).let { spelling -> spelling.length > 1 && spelling.all { it.isUpperCase() } }

    private fun isInflected(key: String) = inflections.any { ending ->
        key.endsWith(ending) && key.length - ending.length >= COMPOUND_PART && inflections.any { other -> other != ending && isGermanWord(key.dropLast(ending.length) + other) }
    }

    private fun isSeparable(key: String): Boolean {
        val prefix = separablePrefixes.firstOrNull { key.startsWith(it) } ?: return false
        val verb = key.removePrefix(prefix).removePrefix("zu")
        return verb.length >= COMPOUND_PART && (isGermanWord(verb) || isInflected(verb))
    }

    private fun isGermanWord(key: String): Boolean {
        val all = entries
        var index = lowerBound(all, key)
        while (index < all.size && all[index].key == key) {
            if (all[index].language == 0 && all[index].word.first().isLowerCase()) return true
            index++
        }
        return false
    }

    private fun isCompound(key: String, parts: Int): Boolean {
        for (index in COMPOUND_PART..key.length - COMPOUND_PART) {
            val tail = key.substring(index)
            if (!isNoun(tail) && !(parts < 2 && tail.length >= 2 * COMPOUND_PART && isCompound(tail, parts + 1))) continue
            val head = key.substring(0, index)
            if (linkingLetters.any { link -> head.endsWith(link) && head.length - link.length >= COMPOUND_PART && isNoun(head.dropLast(link.length)) }) return true
        }
        return false
    }

    private fun frequencyOf(key: String): Int {
        val all = entries
        var index = lowerBound(all, key)
        var highest = 0
        while (index < all.size && all[index].key == key) highest = maxOf(highest, all[index++].frequency)
        return highest
    }

    private fun isNoun(key: String): Boolean {
        val all = entries
        var index = lowerBound(all, key)
        while (index < all.size && all[index].key == key) {
            if (all[index].language == 0 && all[index].word.first().isUpperCase()) return true
            index++
        }
        return false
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

    private fun loadDictionary(open: (String) -> InputStream): Array<Entry> {
        val loaded = ArrayList<Entry>()
        LANGUAGES.forEachIndexed { language, name ->
            val lines = open("dictionary/$name.txt").bufferedReader().useLines { lines ->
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

    private fun loadLearned(file: File) {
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
                val values = aimed.getJSONArray(letter)
                aims[letter.first()] = Aim().apply {
                    x = values.getDouble(0).toFloat()
                    y = values.getDouble(1).toFloat()
                    varianceX = values.optDouble(2, varianceX.toDouble()).toFloat()
                    varianceY = values.optDouble(3, varianceY.toDouble()).toFloat()
                    count = values.optDouble(4, 0.0).toFloat()
                }
            }
        }
        json.optJSONArray("kept")?.let { kept -> for (index in 0 until kept.length()) refused.add(kept.getString(index)) }
        json.optJSONObject("forgotten")?.let { words -> words.keys().forEach { forgotten[it] = words.getInt(it) } }
    }

    private fun readCounts(json: JSONObject?, into: HashMap<String, HashMap<String, Int>>) {
        json ?: return
        json.keys().forEach { from ->
            val counts = json.getJSONObject(from)
            into[from] = HashMap<String, Int>().apply { counts.keys().forEach { put(it, counts.getInt(it)) } }
        }
    }
}
