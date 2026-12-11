package pl.librarium.data

/**
 * Reading history is ordered oldest -> newest and expressed in seconds per
 * local calendar day. It is intentionally independent from Android UI/SQLite
 * so the rules can be tested without a device.
 */
data class ReadingInsights(
    val weeklySeconds: Long,
    val activeDaysLast7: Int,
    val goalDaysLast7: Int,
    val currentStreakDays: Int,
    val bestStreakInWindowDays: Int,
    val todaySeconds: Long,
    val week: List<Long>
) {
    companion object {
        fun from(dailySeconds: List<Long>, goalMinutes: Int): ReadingInsights {
            val days = dailySeconds.map { it.coerceAtLeast(0L) }.takeLast(30)
            val week = List(7) { index ->
                days.getOrNull(days.size - 7 + index) ?: 0L
            }
            val goalSeconds = goalMinutes.coerceIn(1, 240).toLong() * 60L
            var best = 0
            var running = 0
            for (seconds in days) {
                if (seconds > 0L) {
                    running++
                    if (running > best) best = running
                } else {
                    running = 0
                }
            }
            // A streak stays visible through the beginning of today if the user
            // has not started reading yet; it expires after two idle days.
            val end = if (days.lastOrNull() == 0L) days.lastIndex - 1 else days.lastIndex
            var streak = 0
            if (end >= 0) {
                for (i in end downTo 0) {
                    if (days[i] <= 0L) break
                    streak++
                }
            }
            return ReadingInsights(
                weeklySeconds = week.sum(),
                activeDaysLast7 = week.count { it > 0L },
                goalDaysLast7 = week.count { it >= goalSeconds },
                currentStreakDays = streak,
                bestStreakInWindowDays = best,
                todaySeconds = days.lastOrNull() ?: 0L,
                week = week
            )
        }
    }
}
