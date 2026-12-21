package com.tvquest.screensaver.engine

import kotlin.random.Random

interface QuestionHistoryStorage {
    fun loadSeenIds(): Set<String>
    fun saveSeenIds(ids: Set<String>)
}

class InMemoryQuestionHistoryStorage(initial: Set<String> = emptySet()) : QuestionHistoryStorage {
    private var current: Set<String> = initial
    override fun loadSeenIds(): Set<String> = current
    override fun saveSeenIds(ids: Set<String>) {
        current = ids
    }
}

class QuestionHistoryTracker(
    private val storage: QuestionHistoryStorage
) {
    fun seenIds(): Set<String> = storage.loadSeenIds()

    fun markSeen(questionId: String) {
        val current = storage.loadSeenIds()
        if (questionId !in current) {
            storage.saveSeenIds(current + questionId)
        }
    }

    fun markAllSeen(questionIds: Collection<String>) {
        if (questionIds.isEmpty()) return
        val current = storage.loadSeenIds()
        val merged = current + questionIds
        if (merged.size != current.size) {
            storage.saveSeenIds(merged)
        }
    }

    fun resetHistory() {
        storage.saveSeenIds(emptySet())
    }

    /**
     * Selects up to [count] distinct questions from [pool], strictly prioritizing unseen questions.
     * Only resets the pool's seen entries once all questions in [pool] have been exhausted.
     */
    fun pickUnseenBatch(
        pool: List<MultipleChoiceQuestion>,
        count: Int,
        seed: Long,
        pinnedFirst: MultipleChoiceQuestion? = null
    ): List<MultipleChoiceQuestion> {
        if (pool.isEmpty() || count <= 0) return emptyList()

        val rng = Random(seed)
        val result = mutableListOf<MultipleChoiceQuestion>()
        val usedIds = mutableSetOf<String>()

        if (pinnedFirst != null) {
            result.add(pinnedFirst)
            usedIds.add(pinnedFirst.id)
        }

        val seen = storage.loadSeenIds()
        val remainingNeeded = count - result.size
        if (remainingNeeded <= 0) return result

        val unseen = pool.filter { it.id !in seen && it.id !in usedIds }.shuffled(rng)
        for (q in unseen) {
            if (result.size >= count) break
            result.add(q)
            usedIds.add(q.id)
        }

        // If we exhausted every unseen question in the pool, clear this pool's history and refill
        if (result.size < count) {
            val poolIds = pool.map { it.id }.toSet()
            storage.saveSeenIds(seen - poolIds)
            val recycled = pool.filter { it.id !in usedIds }.shuffled(rng)
            for (q in recycled) {
                if (result.size >= count) break
                result.add(q)
                usedIds.add(q.id)
            }
        }

        return result
    }
}
