package app.gocast.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp

/**
 * Concentric corners: the radius for a shape nested inside a rounded container, so both corners share one centre.
 * inner = outer − border − padding, never below half the outer radius (further apart, the corners stop reading as a
 * pair); past that point it eases back to the inner shape's own radius, reaching it when the gap is twice the outer.
 */
fun concentricRadius(outer: Dp, padding: Dp, border: Dp = 0.dp, own: Dp = outer / 2): Dp {
    val gap = (padding + border).coerceAtLeast(0.dp)
    val floor = outer / 2
    if (gap <= floor) return outer - gap
    val full = outer * 2
    if (gap >= full) return own
    return lerp(floor, own, (gap - floor) / (full - floor))
}

fun concentricShape(outer: Dp, padding: Dp, border: Dp = 0.dp, own: Dp = outer / 2) =
    RoundedCornerShape(concentricRadius(outer, padding, border, own))
