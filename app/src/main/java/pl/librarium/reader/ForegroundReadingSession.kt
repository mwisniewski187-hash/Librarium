package pl.librarium.reader

/**
 * Measures only time when reader activity is in foreground. Time is based on
 * monotonic elapsedRealtime(), so clock/timezone changes cannot inflate data.
 * Events are idempotent and an accidental duplicate ON_START is ignored.
 */
class ForegroundReadingSession {
    private var startedMillis: Long? = null

    fun start(elapsedMillis: Long) {
        if (startedMillis == null) startedMillis = elapsedMillis
    }

    /** Returns the completed foreground interval in seconds, never background time. */
    fun stop(elapsedMillis: Long): Int {
        val started = startedMillis ?: return 0
        startedMillis = null
        return ((elapsedMillis - started)
            .coerceIn(0L, 12L * 60L * 60L * 1000L) / 1000L).toInt()
    }
}
