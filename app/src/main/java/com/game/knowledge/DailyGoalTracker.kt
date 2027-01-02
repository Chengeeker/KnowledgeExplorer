package com.game.knowledge

import android.content.SharedPreferences
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.time.LocalDate

internal data class DailyGoalState(
    val todayAnswered: Int = 0,
    val dailyGoal: Int = DEFAULT_DAILY_GOAL,
    val streakDays: Int = 0,
    val lastActiveEpochDay: Long = -1L
) {
    val goalReached: Boolean get() = todayAnswered >= dailyGoal
    val progressFraction: Float
        get() = if (dailyGoal <= 0) 0f else (todayAnswered.toFloat() / dailyGoal).coerceIn(0f, 1f)

    fun activeStreak(today: Long): Int = when {
        lastActiveEpochDay == today || lastActiveEpochDay == today - 1L -> streakDays
        else -> 0
    }

    fun todayCount(today: Long): Int =
        if (lastActiveEpochDay == today) todayAnswered else 0

    fun record(today: Long): DailyGoalState = when {
        lastActiveEpochDay == today -> copy(todayAnswered = todayAnswered + 1)
        lastActiveEpochDay == today - 1L -> copy(
            todayAnswered = 1,
            streakDays = streakDays + 1,
            lastActiveEpochDay = today
        )
        else -> copy(
            todayAnswered = 1,
            streakDays = 1,
            lastActiveEpochDay = today
        )
    }

    companion object {
        const val DEFAULT_DAILY_GOAL = 5
    }
}

/** Tracks daily learning activity and consecutive-day streaks purely on device. */
internal class DailyGoalTracker(
    private val prefs: SharedPreferences? = null,
    private val todayProvider: () -> Long = { LocalDate.now().toEpochDay() }
) {
    var state by mutableStateOf(loadInitial())
        private set

    private fun loadInitial(): DailyGoalState {
        val p = prefs ?: return DailyGoalState()
        return DailyGoalState(
            todayAnswered = p.getInt(KEY_TODAY_COUNT, 0).coerceAtLeast(0),
            dailyGoal = p.getInt(KEY_DAILY_GOAL, DailyGoalState.DEFAULT_DAILY_GOAL).coerceIn(1, 50),
            streakDays = p.getInt(KEY_STREAK_DAYS, 0).coerceAtLeast(0),
            lastActiveEpochDay = p.getLong(KEY_LAST_DAY, -1L)
        )
    }

    fun currentTodayCount(): Int = state.todayCount(todayProvider())
    fun currentStreakDays(): Int = state.activeStreak(todayProvider())
    fun isGoalReachedToday(): Boolean = currentTodayCount() >= state.dailyGoal
    fun progressFractionToday(): Float =
        (currentTodayCount().toFloat() / state.dailyGoal).coerceIn(0f, 1f)

    fun recordActivity(today: Long = todayProvider()): DailyGoalState {
        val next = state.record(today)
        state = next
        prefs?.edit()
            ?.putInt(KEY_TODAY_COUNT, next.todayAnswered)
            ?.putInt(KEY_DAILY_GOAL, next.dailyGoal)
            ?.putInt(KEY_STREAK_DAYS, next.streakDays)
            ?.putLong(KEY_LAST_DAY, next.lastActiveEpochDay)
            ?.apply()
        return next
    }

    companion object {
        private const val KEY_TODAY_COUNT = "daily_today_count"
        private const val KEY_DAILY_GOAL = "daily_goal_target"
        private const val KEY_STREAK_DAYS = "daily_streak_days"
        private const val KEY_LAST_DAY = "daily_last_active_day"
    }
}

/** Pure-Kotlin star rating and headline calculation for quiz result ceremony. */
internal object QuizResultSummary {
    fun starsFor(score: Int, total: Int): Int {
        if (total <= 0) return 1
        val pct = score * 100 / total
        return when {
            pct >= 90 -> 3
            pct >= 60 -> 2
            else -> 1
        }
    }

    fun starRow(stars: Int): String {
        val clamped = stars.coerceIn(1, 3)
        return "⭐".repeat(clamped) + "☆".repeat(3 - clamped)
    }

    fun headline(stars: Int): String = when (stars) {
        3 -> "🌟 太出色了，满分探险星！"
        2 -> "👏 表现很棒，继续加油！"
        else -> "🌱 每一题都是新收获！"
    }
}
