package io.github.ambroal.climer.ui.theme

import org.junit.Assert.assertEquals
import org.junit.Test

class TypographyTest {
    @Test
    fun `ogni stile usa cifre a larghezza fissa, cosi il tempo non si sposta mentre scorre`() {
        val styles = with(AppTypography) {
            listOf(
                displayLarge, displayMedium, displaySmall,
                headlineLarge, headlineMedium, headlineSmall,
                titleLarge, titleMedium, titleSmall,
                bodyLarge, bodyMedium, bodySmall,
                labelLarge, labelMedium, labelSmall
            )
        }
        styles.forEach { assertEquals("tnum", it.fontFeatureSettings) }
    }
}
