package io.github.ambroal.climer.ui.components

import androidx.compose.material3.LocalTextStyle
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.sp

private const val REFERENCE_SP = 100f

/**
 * Dimensione (in sp) con cui [text] occupa [fill] di [maxWidth] su una riga, misurata col font del telefono:
 * la larghezza delle cifre cambia molto da un font all'altro e una stima fissa può mandare il tempo a capo.
 * Si misura il testo con le cifre sostituite da "0": la dimensione resta ferma mentre il tempo scorre.
 */
@Composable
fun fittingFontSize(text: String, maxWidth: Dp, fontWeight: FontWeight, fill: Float = 0.95f): Float {
    val measurer = rememberTextMeasurer()
    val style = LocalTextStyle.current.copy(fontSize = REFERENCE_SP.sp, fontWeight = fontWeight)
    val template = text.map { if (it.isDigit()) '0' else it }.joinToString("")
    val widthPx = remember(template, style) { measurer.measure(template, style, softWrap = false, maxLines = 1).size.width }
    val availablePx = with(LocalDensity.current) { maxWidth.toPx() }
    return if (widthPx > 0) REFERENCE_SP * availablePx * fill / widthPx else REFERENCE_SP
}
