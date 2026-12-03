package app.gocast.ui

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.gocast.R
import app.gocast.ui.theme.concentricRadius

@Composable
internal fun ConnectionIllustration(modifier: Modifier = Modifier) {
    val description = stringResource(R.string.intro_illustration_description)
    Canvas(modifier.semantics { contentDescription = description }) {
        val w = size.width
        val h = size.height
        val border = Color(0xFF424751)
        val strokeWidth = 1.5.dp
        val stroke = strokeWidth.toPx()
        val screenDp = 14.dp
        val screenRadius = CornerRadius(screenDp.toPx())
        // The outline stroke is centred on the edge, so half of it sits inside each frame.
        val frameBorder = strokeWidth / 2
        // Insets scale with the canvas, so the concentric radii are worked out per size (smallest inset wins).
        val monitorScreenDp = concentricRadius(screenDp, minOf(w * .035f, h * .06f).toDp(), frameBorder, own = 8.dp)
        val monitorPanelRadius = CornerRadius(
            concentricRadius(monitorScreenDp, minOf(w * .025f, h * .04f).toDp(), own = 6.dp).toPx(),
        )
        val phonePanelRadius = CornerRadius(
            concentricRadius(screenDp, minOf(w * .02f, h * .07f).toDp(), frameBorder, own = 6.dp).toPx(),
        )
        // The knockout ring around the phone is the outer shape: its radius is the phone's plus the gap.
        val haloGap = 3.dp
        val haloRadius = CornerRadius((screenDp + haloGap).toPx())

        // Monitor and stand. The same blue composition appears on both screens.
        drawRoundRect(
            color = border,
            topLeft = Offset(w * .35f, h * .72f),
            size = Size(w * .10f, h * .14f),
            cornerRadius = CornerRadius(3.dp.toPx()),
        )
        drawRoundRect(
            color = border,
            topLeft = Offset(w * .26f, h * .85f),
            size = Size(w * .28f, h * .025f),
            cornerRadius = CornerRadius(3.dp.toPx()),
        )
        drawRoundRect(WalkthroughColors.Surface, Offset(w * .03f, h * .08f), Size(w * .77f, h * .66f), screenRadius)
        drawRoundRect(
            border, Offset(w * .03f, h * .08f), Size(w * .77f, h * .66f), screenRadius,
            style = Stroke(stroke),
        )
        drawRoundRect(
            Color(0xFF2D323C), Offset(w * .065f, h * .14f), Size(w * .70f, h * .49f),
            CornerRadius(monitorScreenDp.toPx()),
        )
        drawRoundRect(
            WalkthroughColors.Blue, Offset(w * .09f, h * .18f), Size(w * .39f, h * .41f),
            monitorPanelRadius,
        )
        drawCircle(Color(0xFFCAE0FF), w * .065f, Offset(w * .285f, h * .32f))
        drawRoundRect(
            Color(0xFF537AB7), Offset(w * .13f, h * .46f), Size(w * .27f, h * .055f),
            CornerRadius(5.dp.toPx()),
        )
        drawRoundRect(
            Color(0xFFB9C2D0), Offset(w * .51f, h * .18f), Size(w * .23f, h * .18f),
            monitorPanelRadius,
        )
        drawRoundRect(
            Color(0xFF454E5F), Offset(w * .51f, h * .40f), Size(w * .23f, h * .19f),
            monitorPanelRadius,
        )
        drawCircle(border, 2.dp.toPx(), Offset(w * .415f, h * .685f))

        // Phone overlaps the monitor rather than sitting in another decorative card.
        val phone = Offset(w * .70f, h * .30f)
        val phoneSize = Size(w * .25f, h * .65f)
        drawRoundRect(
            WalkthroughColors.Background, phone - Offset(haloGap.toPx(), haloGap.toPx()),
            Size(phoneSize.width + (haloGap * 2).toPx(), phoneSize.height + (haloGap * 2).toPx()), haloRadius,
        )
        drawRoundRect(WalkthroughColors.Surface, phone, phoneSize, screenRadius)
        drawRoundRect(border, phone, phoneSize, screenRadius, style = Stroke(stroke))
        drawRoundRect(
            WalkthroughColors.Blue, Offset(w * .72f, h * .37f), Size(w * .21f, h * .45f),
            phonePanelRadius,
        )
        drawCircle(Color(0xFFCAE0FF), w * .04f, Offset(w * .825f, h * .52f))
        drawRoundRect(
            Color(0xFF537AB7), Offset(w * .745f, h * .70f), Size(w * .16f, h * .04f),
            CornerRadius(4.dp.toPx()),
        )
        drawLine(border, Offset(w * .80f, h * .335f), Offset(w * .85f, h * .335f), 2.dp.toPx(), StrokeCap.Round)
        drawLine(border, Offset(w * .80f, h * .90f), Offset(w * .85f, h * .90f), 2.dp.toPx(), StrokeCap.Round)
    }
}
