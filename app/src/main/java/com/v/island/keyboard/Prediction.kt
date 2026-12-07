package com.v.island.keyboard

import android.content.Context
import org.json.JSONObject
import java.io.File
import kotlin.concurrent.thread

object Prediction {
    private const val LIMIT = 3
    private const val LEARNED_FILE = "learned.json"
    private const val LEARNED_BASE = 120
    private const val WORD_BONUS = 40
    private const val PAIR_BONUS = 80
    private val LANGUAGES = listOf("de", "en")

    private class Entry(val key: String, val word: String, val frequency: Int)
    private class Learned(var spelling: String, var count: Int)

    @Volatile private var entries: Array<Entry> = emptyArray()
    private val learned = HashMap<String, Learned>()
    private val pairs = HashMap<String, HashMap<String, Int>>()
    private var context: Context? = null
    private var isChanged = false

    fun attach(context: Context) {
        if (this.context != null) return
        val application = context.applicationContext
        this.context = application
        loadLearned(application)
        thread(name = "dictionary") { entries = loadDictionary(application) }
    }

    fun suggest(previous: String?, typed: String): List<String> {
        if (typed.isEmpty()) {
            val following = previous?.let { pairs[it.lowercase()] } ?: return emptyList()
            return following.entries.sortedByDescending { it.value }.take(LIMIT).mapNotNull { learned[it.key]?.spelling }
        }
        val key = typed.lowercase()
        val pairCounts = previous?.let { pairs[it.lowercase()] }
        val scores = HashMap<String, Int>()
        val matched = HashSet<String>()
        val all = entries
        var index = lowerBound(all, key)
        while (index < all.size && all[index].key.startsWith(key)) {
            val entry = all[index]
            val score = entry.frequency + (learned[entry.key]?.count ?: 0) * WORD_BONUS + (pairCounts?.get(entry.key) ?: 0) * PAIR_BONUS
            if (score > (scores[entry.word] ?: -1)) scores[entry.word] = score
            matched.add(entry.key)
            index++
        }
        for ((learnedKey, word) in learned) {
            if (!learnedKey.startsWith(key) || learnedKey in matched) continue
            scores[word.spelling] = LEARNED_BASE + word.count * WORD_BONUS + (pairCounts?.get(learnedKey) ?: 0) * PAIR_BONUS
        }
        return scores.entries.sortedByDescending { it.value }.take(LIMIT).map { cased(it.key, typed) }
    }

    fun learn(previous: String?, word: String) {
        if (word.length < 2) return
        val key = word.lowercase()
        val entry = learned.getOrPut(key) { Learned(word, 0) }
        entry.count++
        if (previous != null || word.first().isLowerCase()) entry.spelling = word
        if (previous != null) pairs.getOrPut(previous.lowercase()) { HashMap() }.merge(key, 1, Int::plus)
        isChanged = true
    }

    fun save() {
        val context = context ?: return
        if (!isChanged) return
        isChanged = false
        val words = JSONObject()
        learned.forEach { (key, word) -> words.put(key, JSONObject().put("spelling", word.spelling).put("count", word.count)) }
        val following = JSONObject()
        pairs.forEach { (previous, counts) -> following.put(previous, JSONObject(counts as Map<*, *>)) }
        val text = JSONObject().put("words", words).put("pairs", following).toString()
        thread(name = "learned") { File(context.filesDir, LEARNED_FILE).writeText(text) }
    }

    private fun cased(word: String, typed: String) = when {
        typed.length > 1 && typed.all { it.isUpperCase() } -> word.uppercase()
        typed.first().isUpperCase() -> word.replaceFirstChar { it.uppercase() }
        else -> word
    }

    private fun lowerBound(all: Array<Entry>, key: String): Int {
        var low = 0
        var high = all.size
        while (low < high) {
            val middle = (low + high) ushr 1
            if (all[middle].key < key) low = middle + 1 else high = middle
        }
        return low
    }

    private fun loadDictionary(context: Context): Array<Entry> {
        val loaded = ArrayList<Entry>()
        LANGUAGES.forEach { language ->
            context.assets.open("dictionary/$language.txt").bufferedReader().useLines { lines ->
                lines.forEach { line ->
                    val tab = line.indexOf('\t')
                    if (tab > 0) loaded.add(Entry(line.substring(0, tab).lowercase(), line.substring(0, tab), line.substring(tab + 1).trim().toInt()))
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
            learned[key] = Learned(word.getString("spelling"), word.getInt("count"))
        }
        val following = json.optJSONObject("pairs") ?: return
        following.keys().forEach { previous ->
            val counts = following.getJSONObject(previous)
            pairs[previous] = HashMap<String, Int>().apply { counts.keys().forEach { put(it, counts.getInt(it)) } }
        }
    }
}
