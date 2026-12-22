package io.github.ambroal.climer.ui.components

import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.FirstBaseline
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import kotlin.math.roundToInt

private val BarHeight = 56.dp

/** Altezza delle cifre rispetto al carattere: senza lo spazio vuoto sopra e sotto il tempo può essere più grande. */
private const val DIGIT_HEIGHT = 0.72f

private val ClockGap = 10.dp

/** Parte dell'altezza libera data alle cifre: a tutta altezza toccano quasi l'etichetta e i pulsanti. */
private const val CLOCK_FILL = 0.8f

/** Cerchio dietro le icone: scuro sui colori delle fasi, chiaro sul grigio scuro dove altrimenti non si vedrebbe. */
private val LocalButtonColor = staticCompositionLocalOf { Color.Black.copy(alpha = 0.2f) }

/**
 * Schermata orizzontale "Tutto colore" di timer e cronometro: [color] riempie lo schermo fino ai bordi,
 * [main] sta al centro e il resto in due righe basse, sopra e sotto.
 */
@Composable
fun LandscapeFrame(
    color: Color,
    top: @Composable RowScope.() -> Unit,
    bottom: @Composable RowScope.() -> Unit,
    modifier: Modifier = Modifier,
    overlay: @Composable () -> Unit = {},
    main: @Composable ColumnScope.() -> Unit
) {
    val buttonColor = if (color.luminance() < 0.05f) Color.White.copy(alpha = 0.14f) else Color.Black.copy(alpha = 0.2f)
    CompositionLocalProvider(LocalButtonColor provides buttonColor) {
        Box(modifier.fillMaxSize().background(color)) {
            overlay()
            // Non la tastiera: una finestra che la apre non deve rimpicciolire il tempo dietro.
            Column(
                Modifier.fillMaxSize().windowInsetsPadding(
                    WindowInsets.systemBars.union(WindowInsets.displayCutout)
                ).padding(horizontal = 18.dp, vertical = 10.dp)
            ) {
                Row(Modifier.height(BarHeight), Arrangement.spacedBy(8.dp), Alignment.CenterVertically, top)
                main()
                Row(Modifier.height(BarHeight), Arrangement.spacedBy(8.dp), Alignment.CenterVertically, bottom)
            }
        }
    }
}

/** Nome sopra e tempo grande quanto larghezza e altezza permettono. */
@Composable
fun FittedClock(title: String?, time: String?, color: Color, modifier: Modifier = Modifier) {
    BoxWithConstraints(modifier, contentAlignment = Alignment.Center) {
        val titleHeight = when {
            title == null -> 0.dp
            // Da solo ("Fine") il nome prende il posto del tempo.
            time == null -> (maxHeight * 0.5f).coerceIn(20.dp, 96.dp)
            else -> (maxHeight * 0.17f).coerceIn(20.dp, 40.dp)
        }
        val density = LocalDensity.current
        val byHeight = with(density) { ((maxHeight - titleHeight - ClockGap * 2) * CLOCK_FILL / DIGIT_HEIGHT).coerceAtLeast(1.dp).toSp() }
        val byWidth = time?.let { fittingFontSize(it, maxWidth, FontWeight.Black) } ?: 0f
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            if (title != null) {
                Text(
                    title.uppercase(),
                    color = color,
                    // In dp: qui il testo è già il più grande che ci sta, ingrandirlo ancora toglierebbe spazio al tempo.
                    fontSize = with(density) { (titleHeight * 0.85f).toSp() },
                    lineHeight = with(density) { titleHeight.toSp() },
                    fontWeight = FontWeight.Black,
                    maxLines = 1,
                    modifier = Modifier.semantics { heading() }
                )
            }
            if (time != null) {
                val size = minOf(byWidth, byHeight.value).sp
                Text(
                    time,
                    color = color,
                    fontSize = size,
                    fontWeight = FontWeight.Black,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Visible,
                    modifier = Modifier
                        .padding(vertical = ClockGap)
                        // Area letta dallo screen reader: solo le cifre, altrimenti copre il nome della fase.
                        .clearAndSetSemantics { text = AnnotatedString(time) }
                        .digitsOnlyHeight(size)
                )
            }
        }
    }
}

/** Occupa in altezza solo le cifre, dalla cima alla linea di base: restano centrate con qualunque font. */
private fun Modifier.digitsOnlyHeight(fontSize: TextUnit) = layout { measurable, constraints ->
    val text = measurable.measure(constraints.copy(minHeight = 0, maxHeight = Constraints.Infinity))
    val height = (fontSize.toPx() * DIGIT_HEIGHT).roundToInt()
    layout(text.width, height) { text.place(0, height - text[FirstBaseline]) }
}

/** Testo su una riga che si rimpicciolisce invece di uscire dal suo spazio. */
@Composable
fun FittingText(text: String, color: Color, maxSp: Int, modifier: Modifier = Modifier) {
    Text(
        text,
        color = color,
        fontWeight = FontWeight.Black,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        autoSize = TextAutoSize.StepBased(minFontSize = 12.sp, maxFontSize = maxSp.sp, stepSize = 1.sp),
        modifier = modifier
    )
}

/** Etichetta nera, leggibile su qualunque colore di fase. */
@Composable
fun BlackPill(modifier: Modifier = Modifier, content: @Composable RowScope.() -> Unit) {
    Row(
        modifier.height(BarHeight).clip(CircleShape).background(Color.Black).padding(horizontal = 24.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
        content = content
    )
}

@Composable
fun CircleButton(icon: ImageVector, label: String, tint: Color, onClick: () -> Unit, enabled: Boolean = true) {
    Box(
        Modifier
            .size(BarHeight)
            .clip(CircleShape)
            .background(LocalButtonColor.current)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription = label, tint = tint.copy(alpha = if (enabled) 1f else 0.4f), modifier = Modifier.size(30.dp))
    }
}

/** Il comando principale: avvia, pausa o chiudi. */
@Composable
fun MainPillButton(icon: ImageVector, label: String, onClick: () -> Unit) {
    Box(
        Modifier
            .width(120.dp)
            .height(BarHeight)
            .clip(CircleShape)
            .background(Color.Black)
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription = label, tint = Color.White, modifier = Modifier.size(36.dp))
    }
}

/** Icone della barra di stato leggibili sul colore della fase; uscendo tornano com'erano. */
@Composable
fun StatusBarIcons(dark: Boolean) {
    val window = LocalActivity.current?.window ?: return
    val view = LocalView.current
    DisposableEffect(window, dark) {
        val controller = WindowCompat.getInsetsController(window, view)
        val before = controller.isAppearanceLightStatusBars
        controller.isAppearanceLightStatusBars = dark
        onDispose { controller.isAppearanceLightStatusBars = before }
    }
}
