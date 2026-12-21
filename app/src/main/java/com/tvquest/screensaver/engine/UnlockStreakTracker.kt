package com.tvquest.screensaver.engine

import java.time.LocalDate

data class UnlockState(
    val lastUnlockedDate: LocalDate? = null,
    val streakDays: Int = 0,
    val totalSolved: Int = 0,
    val previousUnlockedDate: LocalDate? = null,
    val previousStreakDays: Int = 0
)

interface UnlockStorage {
    fun load(): UnlockState
    fun save(state: UnlockState)
}

class InMemoryUnlockStorage(initial: UnlockState = UnlockState()) : UnlockStorage {
    private var current: UnlockState = initial
    override fun load(): UnlockState = current
    override fun save(state: UnlockState) {
        current = state
    }
}

class UnlockStreakTracker(
    private val storage: UnlockStorage
) {
    fun currentState(): UnlockState = storage.load()

    fun isUnlockedOn(today: LocalDate): Boolean {
        return storage.load().lastUnlockedDate == today
    }

    fun effectiveStreakOn(today: LocalDate): Int {
        val state = storage.load()
        val last = state.lastUnlockedDate ?: return 0
        return if (last == today || last == today.minusDays(1)) {
            state.streakDays
        } else {
            0
        }
    }

    fun recordUnlock(today: LocalDate): UnlockState {
        val current = storage.load()
        if (current.lastUnlockedDate == today) {
            return current
        }

        val newStreak = if (current.lastUnlockedDate == today.minusDays(1)) {
            current.streakDays + 1
        } else {
            1
        }

        val updated = UnlockState(
            lastUnlockedDate = today,
            streakDays = newStreak,
            totalSolved = current.totalSolved + 1,
            previousUnlockedDate = current.lastUnlockedDate,
            previousStreakDays = current.streakDays
        )
        storage.save(updated)
        return updated
    }

    fun relockToday(today: LocalDate): UnlockState {
        val current = storage.load()
        if (current.lastUnlockedDate != today) {
            return current
        }

        val reverted = UnlockState(
            lastUnlockedDate = current.previousUnlockedDate,
            streakDays = current.previousStreakDays,
            totalSolved = (current.totalSolved - 1).coerceAtLeast(0),
            previousUnlockedDate = null,
            previousStreakDays = 0
        )
        storage.save(reverted)
        return reverted
    }
}
