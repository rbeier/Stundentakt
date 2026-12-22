package de.stundentakt

import java.io.File
import org.junit.Assert.assertTrue
import org.junit.Test

/** ARC-31: `fallbackToDestructiveMigration` ist im Produktivcode verboten (auch im Debug-Build). */
class NoDestructiveMigrationTest {
    @Test
    fun productionSourcesDoNotFallBackToDestructiveMigration() {
        val root = File("src/main")
        assertTrue("src/main nicht gefunden unter ${root.absolutePath}", root.isDirectory)
        val hits = root.walkTopDown()
            .filter { it.isFile && it.extension in setOf("kt", "java") }
            .filter { file -> file.readLines().any { it.contains("fallbackToDestructiveMigration") && !it.trimStart().startsWith("//") && !it.trimStart().startsWith("*") } }
            .toList()
        assertTrue("fallbackToDestructiveMigration in: $hits", hits.isEmpty())
    }
}
