package io.github.ambroal.climer.data.files

import java.io.File
import java.io.IOException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class ReplaceFileTest {
    @get:Rule
    val tmp = TemporaryFolder()

    @Test
    fun `se la copia fallisce il documento vecchio resta`() {
        val dir = File(tmp.root, "1").apply { mkdirs() }
        val old = File(dir, "vecchio.pdf").apply { writeText("vecchio") }
        val result = runCatching {
            replaceContent(dir, "nuovo.pdf") { out ->
                out.write(1)
                throw IOException("rete assente")
            }
        }
        assertTrue(result.isFailure)
        assertEquals("vecchio", old.readText())
        assertEquals(listOf(dir), tmp.root.listFiles()?.toList())
    }

    @Test
    fun `se la copia riesce resta solo il documento nuovo`() {
        val dir = File(tmp.root, "1").apply { mkdirs() }
        File(dir, "vecchio.pdf").writeText("vecchio")
        val file = replaceContent(dir, "nuovo.pdf") { it.write("nuovo".toByteArray()) }
        assertEquals("nuovo", file.readText())
        assertEquals(listOf("nuovo.pdf"), dir.list()?.toList())
        assertEquals(listOf(dir), tmp.root.listFiles()?.toList())
    }
}
