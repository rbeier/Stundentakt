package de.stundentakt

import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

/** Platzhalter der JVM-Schicht (ADR-0013): beweist, dass JUnit und Coroutines-Test laufen. */
class PlaceholderJvmTest {
    @Test
    fun jvmLayerRuns() = runTest {
        assertEquals(4, 2 + 2)
    }
}
