package pl.librarium.reader

import org.junit.Assert.*
import org.junit.Test

class ForegroundReadingSessionTest {
    @Test fun pausesDuringBackgroundInsteadOfCountingAwayTime() {
        val clock = ForegroundReadingSession()
        clock.start(1000)
        assertEquals(10, clock.stop(11000))
        clock.start(600_000)
        assertEquals(7, clock.stop(607_000))
        assertEquals(0, clock.stop(700_000))
    }

    @Test fun duplicateStartsAndStopsDoNotDoubleCount() {
        val clock = ForegroundReadingSession()
        clock.start(100)
        clock.start(1000)
        assertEquals(5, clock.stop(5100))
        assertEquals(0, clock.stop(6000))
    }

    @Test fun negativeElapsedClockAndLongSessionsAreBounded() {
        val clock = ForegroundReadingSession()
        clock.start(1000)
        assertEquals(0, clock.stop(500))
        clock.start(0)
        assertEquals(12 * 60 * 60, clock.stop(72L * 60L * 60L * 1000L))
    }

    @Test fun sessionNeverStartsUntilForeground() {
        val clock = ForegroundReadingSession()
        assertEquals(0, clock.stop(20000))
        clock.start(20000)
        assertEquals(6, clock.stop(26000))
    }
}
