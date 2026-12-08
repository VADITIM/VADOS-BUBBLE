import com.v.island.keyboard.Key
import com.v.island.keyboard.Layer
import com.v.island.keyboard.Prediction
import com.v.island.keyboard.Tap
import com.v.island.keyboard.layouts
import java.io.File
import java.io.FileInputStream
import java.time.LocalDate
import java.util.Locale
import java.util.Random
import kotlin.math.floor

// Mirrors TYPICAL_ACROSS and TYPICAL_DOWN in Prediction.kt: the spread of a thumb's taps around the key it aims for, in key widths and in rows.
const val NOISE_ACROSS = 0.2
const val NOISE_DOWN = 0.17
const val ROW_PITCH = 1.45f
const val MISSED_LETTER_RATE = 0.01
const val DOUBLED_LETTER_RATE = 0.005
const val SWAPPED_LETTERS_RATE = 0.005
const val SKIPPED_APOSTROPHE_RATE = 0.5
const val MISSED_SPACE_RATE = 0.015
const val SPACE_SLIP_RATE = 0.01
const val SPACE_NEIGHBOURS = "cvbn"
const val SEED = 7L

var isShowing = false

val wordPattern = Regex("\\p{L}+(?:'\\p{L}+)*")

class Box(val letter: Char, val left: Float, val right: Float, val row: Int) {
    val centreX get() = (left + right) / 2
}

class Typed(val target: String, val typed: String, val taps: List<Tap>)

class Tally {
    var words = 0
    var typoErrors = 0
    var errors = 0
    var corrections = 0
    var rightCorrections = 0
    var wrongCorrections = 0
    var brokenWords = 0
    var reconsidered = 0
    var rightReconsidered = 0
    var topThree = 0
    var units = 0
    var keystrokes = 0
    var characters = 0
    val times = ArrayList<Long>()
}

val boxes: List<Box> = layouts.getValue(Layer.Letters).take(3).flatMapIndexed { row, keys ->
    var left = 0f
    keys.mapNotNull { key ->
        val letter = (key as? Key.Character)?.text?.singleOrNull()?.takeIf { it.isLetter() }
        val box = letter?.let { Box(it, left, left + key.weight, row) }
        left += key.weight
        box
    }
}
val boxOf = boxes.associateBy { it.letter }

fun main(arguments: Array<String>) {
    val root = File(arguments.getOrElse(0) { "." })
    val label = arguments.getOrElse(1) { "" }
    val limit = arguments.getOrNull(2)?.toInt() ?: Int.MAX_VALUE
    isShowing = arguments.getOrNull(3) == "show"
    val assets = File(root, "app/src/main/assets")
    val started = System.nanoTime()
    Prediction.attach({ FileInputStream(File(assets, it)) }, File(System.getProperty("java.io.tmpdir"), "typing-bench-learned.json"))
    val attachTime = (System.nanoTime() - started) / 1_000_000
    val random = Random(SEED)
    val tallies = linkedMapOf<String, Tally>()
    for (language in listOf("de", "en")) {
        val tally = Tally()
        tallies[language] = tally
        File(root, "tools/typing-bench/sentences/$language.txt").readLines().filter { it.isNotBlank() }.take(limit).forEach { sentence ->
            typeSentence(sentence, random, tally)
        }
    }
    val all = Tally()
    tallies.values.forEach { tally ->
        all.words += tally.words; all.typoErrors += tally.typoErrors; all.errors += tally.errors
        all.corrections += tally.corrections; all.rightCorrections += tally.rightCorrections; all.wrongCorrections += tally.wrongCorrections
        all.brokenWords += tally.brokenWords; all.reconsidered += tally.reconsidered; all.rightReconsidered += tally.rightReconsidered
        all.topThree += tally.topThree; all.units += tally.units; all.keystrokes += tally.keystrokes; all.characters += tally.characters
        all.times.addAll(tally.times)
    }
    tallies["all"] = all
    val version = Regex("versionName = \"([^\"]+)\"").find(File(root, "app/build.gradle.kts").readText())?.groupValues?.get(1) ?: "?"
    tallies.forEach { (name, tally) -> println("$name: ${summary(tally)}") }
    println("attach ${attachTime} ms")
    val results = File(root, "tools/typing-bench/results.md")
    results.appendText("| ${LocalDate.now()} | $version | $label | ${all.words} | ${summaryCells(all)} | $attachTime |\n")
}

fun percent(part: Int, whole: Int) = if (whole == 0) "-" else "%.1f".format(Locale.ROOT, 100.0 * part / whole)

fun percentile(times: List<Long>, share: Double): String {
    if (times.isEmpty()) return "-"
    val sorted = times.sorted()
    return "%.1f".format(Locale.ROOT, sorted[((sorted.size - 1) * share).toInt()] / 1_000_000.0)
}

fun summaryCells(tally: Tally) = listOf(
    percent(tally.typoErrors, tally.words),
    percent(tally.errors, tally.words),
    percent(tally.wrongCorrections, tally.words),
    percent(tally.brokenWords, tally.words),
    percent(tally.topThree, tally.units),
    percent(tally.characters - tally.keystrokes, tally.characters),
    percentile(tally.times, 0.5),
    percentile(tally.times, 0.99),
).joinToString(" | ")

fun summary(tally: Tally) = "words ${tally.words}, typos ${percent(tally.typoErrors, tally.words)} %, word errors ${percent(tally.errors, tally.words)} %, " +
    "corrections ${tally.corrections} (${tally.rightCorrections} right, ${tally.wrongCorrections} wrong = ${percent(tally.wrongCorrections, tally.words)} per 100 words, ${tally.brokenWords} broke a right word), " +
    "reconsidered ${tally.reconsidered} (${tally.rightReconsidered} right), top 3 ${percent(tally.topThree, tally.units)} %, keystrokes saved ${percent(tally.characters - tally.keystrokes, tally.characters)} %, " +
    "guess p50 ${percentile(tally.times, 0.5)} ms p99 ${percentile(tally.times, 0.99)} ms"

fun typeSentence(sentence: String, random: Random, tally: Tally) {
    val words = wordPattern.findAll(sentence).map { it.value }.filter { word -> word.all { it == '\'' || boxOf.containsKey(it.lowercaseChar()) || it.lowercaseChar() == 'ß' } }.toList()
    val units = ArrayList<Typed>()
    var index = 0
    while (index < words.size) {
        var target = words[index]
        val taps = ArrayList<Tap>()
        val typed = StringBuilder()
        typeWord(words[index], random, typed, taps)
        while (index + 1 < words.size) {
            val slip = random.nextDouble()
            if (slip >= MISSED_SPACE_RATE + SPACE_SLIP_RATE) break
            if (slip >= MISSED_SPACE_RATE) {
                val letter = SPACE_NEIGHBOURS[random.nextInt(SPACE_NEIGHBOURS.length)]
                taps.add(Tap(letter, (random.nextGaussian() * NOISE_ACROSS).toFloat(), (0.3 + random.nextGaussian() * NOISE_DOWN).toFloat().coerceAtMost(0.5f), ROW_PITCH))
                typed.append(letter)
            }
            index++
            target += " " + words[index]
            typeWord(words[index], random, typed, taps)
        }
        units.add(Typed(target, typed.toString(), taps))
        index++
    }
    var text = ""
    var previous: Pair<String, Prediction.Guess>? = null
    val outputs = ArrayList<String>()
    units.forEach { unit ->
        var shortest = unit.typed.length + 1
        var last: Prediction.Guess? = null
        for (length in 1..unit.typed.length) {
            val prefix = unit.typed.take(length)
            val start = System.nanoTime()
            val guess = Prediction.guess(prefix, text + prefix, unit.taps.take(length), false)
            tally.times.add(System.nanoTime() - start)
            if (length + 1 < shortest && guess.words.any { it.equals(unit.target, ignoreCase = true) }) shortest = length + 1
            last = guess
        }
        val guess = last!!
        val correction = guess.correction
        val output = correction ?: unit.typed
        val targetWords = unit.target.split(' ')
        tally.units++
        tally.words += targetWords.size
        tally.characters += unit.target.length + 1
        val isCorrectionRight = correction != null && correction.equals(unit.target, ignoreCase = true)
        tally.keystrokes += if (isCorrectionRight) unit.typed.length + 1 else shortest
        tally.typoErrors += wrongWords(unit.typed, unit.target)
        if (guess.words.any { it.equals(unit.target, ignoreCase = true) } || unit.typed.equals(unit.target, ignoreCase = true)) tally.topThree++
        if (correction != null) {
            tally.corrections++
            if (isCorrectionRight) tally.rightCorrections++ else tally.wrongCorrections++
            if (!isCorrectionRight && unit.typed.equals(unit.target, ignoreCase = true)) tally.brokenWords++
        }
        val before = previous
        if (before != null && targetWords.size == 1 && !output.contains(' ')) {
            val better = Prediction.reconsider(before.first, before.second.alternatives, output)
            if (better != null) {
                tally.reconsidered++
                val previousTarget = units[outputs.size - 1].target
                val wasRight = outputs.last().equals(previousTarget, ignoreCase = true)
                val isRight = better.equals(previousTarget, ignoreCase = true)
                if (isRight) tally.rightReconsidered++
                if (wasRight && !isRight) tally.wrongCorrections++
                if (!wasRight && isRight) tally.wrongCorrections--
                outputs[outputs.size - 1] = better
                text = text.dropLast(before.second.correction!!.length + 1) + better + " "
            }
        }
        previous = if (correction != null && !correction.contains(' ')) text to guess else null
        outputs.add(output)
        text += "$output "
    }
    units.forEachIndexed { position, unit ->
        val wrong = wrongWords(outputs[position], unit.target)
        tally.errors += wrong
        if (isShowing && (wrong > 0 || !outputs[position].equals(unit.typed, ignoreCase = true))) println("${if (wrong > 0) "WRONG" else "fixed"}  ${unit.typed} -> ${outputs[position]}  (meant ${unit.target})")
    }
}

fun wrongWords(output: String, target: String): Int {
    val outputWords = output.split(' ')
    val targetWords = target.split(' ')
    return (0 until maxOf(outputWords.size, targetWords.size)).count { position ->
        !(outputWords.getOrNull(position) ?: "").equals(targetWords.getOrNull(position) ?: "", ignoreCase = true)
    }.coerceAtMost(targetWords.size)
}

fun typeWord(word: String, random: Random, typed: StringBuilder, taps: MutableList<Tap>) {
    val intended = word.replace("ß", "ss")
    var position = 0
    while (position < intended.length) {
        val character = intended[position]
        if (character == '\'') {
            if (random.nextDouble() >= SKIPPED_APOSTROPHE_RATE) {
                typed.append('\'')
                taps.add(Tap('\'', 0f, 0f, 0f))
            }
            position++
            continue
        }
        val slip = random.nextDouble()
        when {
            slip < MISSED_LETTER_RATE -> Unit
            slip < MISSED_LETTER_RATE + SWAPPED_LETTERS_RATE && position + 1 < intended.length && intended[position + 1] != '\'' -> {
                tap(intended[position + 1], random, typed, taps)
                tap(character, random, typed, taps)
                position++
            }
            slip < MISSED_LETTER_RATE + SWAPPED_LETTERS_RATE + DOUBLED_LETTER_RATE -> {
                tap(character, random, typed, taps)
                tap(character, random, typed, taps)
            }
            else -> tap(character, random, typed, taps)
        }
        position++
    }
}

fun tap(character: Char, random: Random, typed: StringBuilder, taps: MutableList<Tap>) {
    val aimed = boxOf.getValue(character.lowercaseChar())
    val x = aimed.centreX + random.nextGaussian() * NOISE_ACROSS
    val y = aimed.row + random.nextGaussian() * NOISE_DOWN
    val row = floor(y + 0.5).toInt().coerceIn(0, 2)
    val inRow = boxes.filter { it.row == row }
    val hit = inRow.firstOrNull { x >= it.left && x < it.right } ?: inRow.minBy { minOf(kotlin.math.abs(x - it.left), kotlin.math.abs(x - it.right)) }
    taps.add(Tap(hit.letter, (x - hit.centreX).toFloat(), (y - hit.row).toFloat(), ROW_PITCH))
    typed.append(if (character.isUpperCase()) hit.letter.uppercaseChar() else hit.letter)
}
