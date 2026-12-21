package com.tvquest.screensaver.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class UnlockStreakTrackerTest {

    @Test
    fun firstUnlockStartsStreakAtOneAndIsIdempotentSameDay() {
        val tracker = UnlockStreakTracker(InMemoryUnlockStorage())
        val day1 = LocalDate.of(2026, 12, 21)

        assertFalse(tracker.isUnlockedOn(day1))
        assertEquals(0, tracker.effectiveStreakOn(day1))

        val afterFirst = tracker.recordUnlock(day1)
        assertTrue(tracker.isUnlockedOn(day1))
        assertEquals(1, afterFirst.streakDays)
        assertEquals(1, afterFirst.totalSolved)

        // Unlocking again on the same day does not double-count
        val afterSecond = tracker.recordUnlock(day1)
        assertEquals(1, afterSecond.streakDays)
        assertEquals(1, afterSecond.totalSolved)
    }

    @Test
    fun consecutiveDaysIncrementStreakAndGapResetsIt() {
        val tracker = UnlockStreakTracker(InMemoryUnlockStorage())
        val day1 = LocalDate.of(2026, 12, 21)
        val day2 = day1.plusDays(1)
        val day3 = day1.plusDays(2)
        val day5 = day1.plusDays(4)

        tracker.recordUnlock(day1)
        assertFalse(tracker.isUnlockedOn(day2))
        assertEquals(1, tracker.effectiveStreakOn(day2))

        val state2 = tracker.recordUnlock(day2)
        assertEquals(2, state2.streakDays)

        val state3 = tracker.recordUnlock(day3)
        assertEquals(3, state3.streakDays)

        // Skip day4 -> effective streak drops to 0 on day5 and resets to 1 upon solving
        assertEquals(0, tracker.effectiveStreakOn(day5))
        val state5 = tracker.recordUnlock(day5)
        assertEquals(1, state5.streakDays)
        assertEquals(4, state5.totalSolved)
    }

    @Test
    fun relockTodayRestoresPriorStreakAndDate() {
        val tracker = UnlockStreakTracker(InMemoryUnlockStorage())
        val day1 = LocalDate.of(2026, 12, 20)
        val day2 = LocalDate.of(2026, 12, 21)

        tracker.recordUnlock(day1)
        tracker.recordUnlock(day2)
        assertTrue(tracker.isUnlockedOn(day2))
        assertEquals(2, tracker.currentState().streakDays)

        val relocked = tracker.relockToday(day2)
        assertFalse(tracker.isUnlockedOn(day2))
        assertEquals(day1, relocked.lastUnlockedDate)
        assertEquals(1, relocked.streakDays)
        assertEquals(1, relocked.totalSolved)

        // Re-solving today brings streak right back to 2
        val reUnlocked = tracker.recordUnlock(day2)
        assertTrue(tracker.isUnlockedOn(day2))
        assertEquals(2, reUnlocked.streakDays)
        assertEquals(2, reUnlocked.totalSolved)
    }

    @Test
    fun relockFirstEverDayReturnsToCleanState() {
        val tracker = UnlockStreakTracker(InMemoryUnlockStorage())
        val day1 = LocalDate.of(2026, 12, 21)

        tracker.recordUnlock(day1)
        val relocked = tracker.relockToday(day1)
        assertFalse(tracker.isUnlockedOn(day1))
        assertNull(relocked.lastUnlockedDate)
        assertEquals(0, relocked.streakDays)
        assertEquals(0, relocked.totalSolved)
    }
}
