package com.sameerasw.essentials.ui.components

import org.junit.Assert.assertEquals
import org.junit.Test

class FrameTimingSamplesTest {
    @Test fun percentilesAndKnownDeadlinesAreComputedSeparately() {
        val samples = FrameTimingSamples()
        samples.record(10_000_000L, 16_000_000L, 0)
        samples.record(16_000_000L, 16_000_000L, 1)
        samples.record(30_000_000L, -1L, 0)
        val report = samples.report()
        assertEquals(3, report.frames)
        assertEquals(16.0, report.medianMs, 0.0)
        assertEquals(30.0, report.p95Ms, 0.0)
        assertEquals(2, report.measuredDeadlines)
        assertEquals(1, report.missedDeadlines)
        assertEquals(1, report.omitted)
    }

    @Test fun storageIsBoundedAndInvalidFramesAreNotFabricated() {
        val samples = FrameTimingSamples(capacity = 1)
        samples.record(-1, 10, 0)
        samples.record(5, 10, 0)
        samples.record(6, 10, 0)
        assertEquals(1, samples.report().frames)
        assertEquals(2, samples.report().omitted)
        assertEquals(0, FrameTimingSamples().report().frames)
    }
}
