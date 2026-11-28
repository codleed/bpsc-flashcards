package com.bpsc.flashcards.interview

/**
 * Interview question selection, ported 1:1 from the google-live prototype
 * (src/lib/questionPicker.ts): arbitrary but panel-realistic — tag quotas so
 * every subject appears, heavier weight for questions asked in more panels,
 * time-sensitive questions excluded, basics asked first, scripted opening and
 * closing. Pure Kotlin: no Android types, fully unit-tested.
 */
object QuestionPicker {

    private val DURATION_COUNTS = mapOf(
        DurationMinutes.FIVE to 7,
        DurationMinutes.SEVEN to 9,
        DurationMinutes.TEN to 12,
    )

    private val TAG_DISTRIBUTION = mapOf(
        DeckTag.IT to 0.40,
        DeckTag.TEACHING to 0.20,
        DeckTag.ISLAMIYAT to 0.15,
        DeckTag.GK to 0.15,
        DeckTag.MIXED to 0.10,
    )

    private val TIME_SENSITIVE = Regex("\\b(current|today|recent|these days|latest|20[2-3]\\d)\\b", RegexOption.IGNORE_CASE)

    /** "Who is the current CM" is stale next year; "when was X passed" is not. */
    fun isTimeSensitive(text: String): Boolean = TIME_SENSITIVE.containsMatchIn(text)

    private fun normalize(text: String): String = text.trim().lowercase()

    /**
     * How often each question was asked across panels, matched by exact text
     * (or a known variant), case-insensitively. Drives the sampling weight.
     */
    fun buildRepeatedWeightMap(
        decks: List<PoolDeck>,
        repeated: List<RepeatedEntry>,
    ): Map<String, Int> {
        val textToId = mutableMapOf<String, String>()
        for (deck in decks) {
            for (q in deck.questions) {
                textToId[normalize(q.q)] = "${deck.id}-${q.n}"
            }
        }
        val out = mutableMapOf<String, Int>()
        for (entry in repeated) {
            var matchedId: String? = null
            for (candidate in listOf(entry.question) + entry.variants) {
                val id = textToId[normalize(candidate)]
                if (id != null) {
                    matchedId = id
                    break
                }
            }
            val id = matchedId ?: continue
            out[id] = maxOf(out[id] ?: 0, entry.timesAsked)
        }
        return out
    }

    /** Every eligible question, weighted: asked more often -> more likely. */
    fun buildQuestionPool(
        decks: List<PoolDeck>,
        repeated: List<RepeatedEntry>,
    ): List<InterviewQuestion> {
        val repeatedMap = buildRepeatedWeightMap(decks, repeated)
        val pool = mutableListOf<InterviewQuestion>()
        for (deck in decks) {
            for (q in deck.questions) {
                if (isTimeSensitive(q.q)) continue
                val id = "${deck.id}-${q.n}"
                val timesAsked = repeatedMap[id] ?: 0
                pool += InterviewQuestion(
                    id = id,
                    deckId = deck.id,
                    deckTitle = deck.title,
                    deckTitleUr = deck.titleUr,
                    tag = deck.tag,
                    n = q.n,
                    q = q.q,
                    a = q.a,
                    qUr = q.qUr,
                    aUr = q.aUr,
                    timesAsked = timesAsked,
                    weight = if (timesAsked > 0) 1 + 2 * timesAsked else 1,
                )
            }
        }
        return pool
    }

    /** Largest-remainder quotas so the subject mix always sums to [middleCount]. */
    fun computeTagQuotas(middleCount: Int): Map<DeckTag, Int> {
        val tags = listOf(DeckTag.IT, DeckTag.TEACHING, DeckTag.ISLAMIYAT, DeckTag.GK, DeckTag.MIXED)
        val raw = TAG_DISTRIBUTION.mapValues { (_, share) -> middleCount * share }
        val quotas = raw.mapValues { (_, value) -> value.toInt() }.toMutableMap()
        var assigned = tags.sumOf { quotas[it] ?: 0 }
        val remainders = tags.sortedByDescending { (raw[it] ?: 0.0) - (quotas[it] ?: 0) }
        var idx = 0
        while (assigned < middleCount) {
            val tag = remainders[idx % remainders.size]
            quotas[tag] = (quotas[tag] ?: 0) + 1
            assigned += 1
            idx += 1
        }
        return quotas
    }

    /** Easier basics first: by card number, then subject order, opening/closing last. */
    fun orderEasierBasicsFirst(questions: List<InterviewQuestion>): List<InterviewQuestion> {
        val tagOrder = mapOf(
            DeckTag.IT to 0,
            DeckTag.TEACHING to 1,
            DeckTag.ISLAMIYAT to 2,
            DeckTag.GK to 3,
            DeckTag.MIXED to 4,
        )
        return questions.sortedWith(
            compareBy(
                { it.n },
                { if (it.isOpening || it.isClosing) 99 else (tagOrder[it.tag] ?: 98) },
            ),
        )
    }

    private fun weightedSampleOne(items: List<InterviewQuestion>, rng: () -> Double): InterviewQuestion? {
        if (items.isEmpty()) return null
        val totalWeight = items.sumOf { maxOf(1, it.weight) }
        var roll = rng() * totalWeight
        for (item in items) {
            roll -= maxOf(1, item.weight)
            if (roll <= 0) return item
        }
        return items.last()
    }

    /**
     * The interview script: opening, [middleCount] panel-realistic questions in
     * tag quotas (weighted by how often panels ask them), then the closing.
     */
    fun pickInterviewQuestions(
        decks: List<PoolDeck>,
        repeated: List<RepeatedEntry>,
        duration: DurationMinutes,
        rng: () -> Double = Math::random,
    ): List<InterviewQuestion> {
        val totalCount = DURATION_COUNTS[duration] ?: DurationMinutes.FIVE.questionCount
        val middleCount = maxOf(1, totalCount - 2)
        val pool = buildQuestionPool(decks, repeated)
        val usedIds = mutableSetOf<String>()
        val pickedMiddle = mutableListOf<InterviewQuestion>()

        for ((tag, need) in computeTagQuotas(middleCount)) {
            repeat(need) {
                val candidates = pool.filter { it.tag == tag && it.id !in usedIds }
                val picked = weightedSampleOne(candidates, rng) ?: return@repeat
                usedIds += picked.id
                pickedMiddle += picked
            }
        }
        while (pickedMiddle.size < middleCount) {
            val remaining = pool.filter { it.id !in usedIds }
            val picked = weightedSampleOne(remaining, rng) ?: break
            usedIds += picked.id
            pickedMiddle += picked
        }

        return listOf(ScriptedQuestions.OPENING) +
            orderEasierBasicsFirst(pickedMiddle) +
            listOf(ScriptedQuestions.CLOSING)
    }

    /**
     * Retry script after a weak interview: the questions you scored worst on
     * come back (capped), the rest is a fresh weighted fill.
     */
    fun pickWeakRetryQuestions(
        decks: List<PoolDeck>,
        repeated: List<RepeatedEntry>,
        weakQuestionIds: List<String>,
        duration: DurationMinutes,
        rng: () -> Double = Math::random,
    ): List<InterviewQuestion> {
        val pool = buildQuestionPool(decks, repeated)
        val byId = pool.associateBy { it.id }
        val totalCount = DURATION_COUNTS[duration] ?: DurationMinutes.FIVE.questionCount
        val middleCap = maxOf(1, totalCount - 2)

        val usedIds = mutableSetOf<String>()
        val weakMiddle = mutableListOf<InterviewQuestion>()
        for (id in weakQuestionIds) {
            if (id == ScriptedQuestions.OPENING.id || id == ScriptedQuestions.CLOSING.id) continue
            val found = byId[id] ?: continue
            if (found.id in usedIds || weakMiddle.size >= middleCap) continue
            usedIds += found.id
            weakMiddle += found
        }
        while (weakMiddle.size < middleCap) {
            val remaining = pool.filter { it.id !in usedIds }
            val picked = weightedSampleOne(remaining, rng) ?: break
            usedIds += picked.id
            weakMiddle += picked
        }

        return listOf(ScriptedQuestions.OPENING) +
            orderEasierBasicsFirst(weakMiddle) +
            listOf(ScriptedQuestions.CLOSING)
    }
}