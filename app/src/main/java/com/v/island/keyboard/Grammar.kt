package com.v.island.keyboard

class Grammar private constructor(
    private val germanParticiple: Float,
    private val englishParticiple: Float,
    private val infinitive: Float,
    private val baseForm: Float,
    private val past: Float,
    val subject: String?,
) {
    fun bonusOf(key: String, spelling: String): Float {
        if (!spelling.first().isLowerCase()) return 0f
        var bonus = 0f
        if (germanParticiple != 0f && isGermanParticiple(key)) bonus += germanParticiple
        if (englishParticiple != 0f && (key.endsWith("ed") || key in englishParticiples)) bonus += englishParticiple
        if (infinitive != 0f && (key.endsWith("en") || key.endsWith("ern") || key.endsWith("eln"))) bonus += infinitive
        if (baseForm != 0f && (key.endsWith("ed") || key.endsWith("ing"))) bonus += baseForm
        if (past != 0f && isPast(key)) bonus += past
        if (subject != null && agrees(key, subject)) bonus += AGREEMENT
        return bonus
    }

    private fun isGermanParticiple(key: String): Boolean {
        if (key.length < PARTICIPLE_FROM || !(key.endsWith("t") || key.endsWith("en"))) return false
        if (key.startsWith("ge")) return true
        return separablePrefixes.any { key.startsWith(it + "ge") } || inseparablePrefixes.any { key.startsWith(it) }
    }

    private fun isPast(key: String) = key in pastForms || (key.length >= PARTICIPLE_FROM && (key.endsWith("ed") || key.endsWith("te") || key.endsWith("ten") || key.endsWith("test")))

    private fun agrees(key: String, subject: String) = when (subject) {
        "ich" -> key.endsWith("e")
        "du" -> key.endsWith("st")
        "er", "es", "man", "ihr" -> key.endsWith("t") && !key.endsWith("st")
        "wir" -> key.endsWith("en")
        "sie" -> key.endsWith("en") || (key.endsWith("t") && !key.endsWith("st"))
        else -> false
    }

    companion object {
        private const val PARTICIPLE = 0.8f
        private const val INFINITIVE = 0.5f
        private const val BASE_MISMATCH = -0.7f
        private const val PAST = 0.4f
        private const val AGREEMENT = 0.4f
        private const val PARTICIPLE_FROM = 5
        private const val PARTICIPLE_REACH = 3
        private const val PAST_LEAD = 2

        private val germanAuxiliaries = setOf("habe", "hast", "hat", "haben", "habt", "hatte", "hattest", "hatten", "bin", "bist", "ist", "sind", "seid", "war", "warst", "waren", "wird", "werden", "wurde", "wurden")
        private val germanModals = setOf("werde", "wirst", "wird", "werden", "werdet", "kann", "kannst", "können", "könnt", "muss", "musst", "müssen", "müsst", "will", "willst", "wollen", "wollt", "soll", "sollst", "sollen", "sollt", "darf", "darfst", "dürfen", "möchte", "möchtest", "möchten", "würde", "würdest", "würden", "könnte", "könnten", "sollte", "sollten", "müsste", "zu", "lass", "lasst", "lassen")
        private val englishAuxiliaries = setOf("have", "has", "had", "having", "i've", "you've", "we've", "they've", "haven't", "hasn't", "hadn't")
        private val englishBase = setOf("will", "would", "can", "could", "should", "must", "might", "may", "shall", "to", "do", "does", "did", "don't", "doesn't", "didn't", "won't", "wouldn't", "can't", "couldn't", "shouldn't", "i'll", "you'll", "we'll", "they'll", "he'll", "she'll", "it'll", "let's")
        private val englishParticiples = setOf("been", "done", "gone", "seen", "made", "said", "got", "gotten", "taken", "given", "known", "written", "come", "become", "found", "told", "heard", "left", "felt", "kept", "brought", "bought", "thought", "put", "read", "run", "sent", "met", "eaten", "driven", "spoken", "forgotten", "begun", "won", "lost", "paid", "sold")
        private val pastForms = setOf("was", "were", "had", "did", "went", "came", "said", "got", "saw", "told", "made", "took", "knew", "thought", "felt", "left", "found", "gave", "war", "waren", "warst", "hatte", "hatten", "ging", "gingen", "kam", "kamen", "sah", "gab", "fand", "nahm", "saß", "stand", "lag", "blieb", "fuhr", "lief", "rief", "schrieb", "sprach", "traf", "aß")
        private val pastMarkers = pastForms + setOf("yesterday", "ago", "gestern", "damals", "vorhin")
        private val presentMarkers = setOf("is", "are", "am", "i'm", "it's", "you're", "we're", "they're", "today", "now", "tomorrow", "ist", "sind", "bin", "bist", "heute", "jetzt", "morgen", "gerade")
        private val germanSubjects = setOf("ich", "du", "er", "sie", "es", "man", "wir", "ihr")
        private val separablePrefixes = listOf("ab", "an", "auf", "aus", "bei", "ein", "fest", "her", "hin", "los", "mit", "nach", "vor", "vorbei", "weg", "weiter", "zu", "zurück", "zusammen")
        private val inseparablePrefixes = listOf("be", "emp", "ent", "er", "ge", "miss", "ver", "zer")

        fun of(sentence: List<String>, recent: List<String>): Grammar {
            val pastLead = recent.count { it in pastMarkers || (it.length > PARTICIPLE_FROM && it.endsWith("ed")) } - recent.count { it in presentMarkers }
            return Grammar(
                germanParticiple = if (sentence.any { it in germanAuxiliaries }) PARTICIPLE else 0f,
                englishParticiple = if (sentence.takeLast(PARTICIPLE_REACH).any { it in englishAuxiliaries }) PARTICIPLE else 0f,
                infinitive = if (sentence.any { it in germanModals }) INFINITIVE else 0f,
                baseForm = if (sentence.lastOrNull() in englishBase) BASE_MISMATCH else 0f,
                past = if (pastLead >= PAST_LEAD) PAST else 0f,
                subject = sentence.lastOrNull()?.takeIf { it in germanSubjects },
            )
        }

        fun endingFor(subject: String, stem: String): String? {
            val needsVowel = stem.endsWith("t") || stem.endsWith("d")
            return when (subject) {
                "ich" -> "e"
                "du" -> if (needsVowel) "est" else if (stem.last() in "sßzx") "t" else "st"
                "er", "es", "man", "ihr", "sie" -> if (needsVowel) "et" else "t"
                else -> null
            }
        }
    }
}
