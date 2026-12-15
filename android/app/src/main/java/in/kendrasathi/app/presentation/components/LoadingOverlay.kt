package `in`.kendrasathi.app.presentation.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.*
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import `in`.kendrasathi.app.R
import `in`.kendrasathi.app.core.designsystem.*

@Composable
fun FullScreenLoadingOverlay(visible: Boolean, slow: Boolean) {
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(180)),
        exit = fadeOut(tween(180))
    ) {
        val transition = rememberInfiniteTransition(label = "kendra_loader")
        val spinCw by transition.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(tween(1350, easing = LinearEasing)),
            label = "spin_cw"
        )
        val spinCcw by transition.animateFloat(
            initialValue = 360f,
            targetValue = 0f,
            animationSpec = infiniteRepeatable(tween(2000, easing = LinearEasing)),
            label = "spin_ccw"
        )
        val ripple by transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(1800, easing = LinearEasing)),
            label = "ripple"
        )
        val pulse by transition.animateFloat(
            initialValue = 0.94f,
            targetValue = 1.06f,
            animationSpec = infiniteRepeatable(tween(900, easing = FastOutSlowInEasing), RepeatMode.Reverse),
            label = "logo_pulse"
        )
        val dot0 by transition.animateFloat(
            initialValue = 0.35f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(520, easing = FastOutSlowInEasing), RepeatMode.Reverse, StartOffset(0)),
            label = "dot0"
        )
        val dot1 by transition.animateFloat(
            initialValue = 0.35f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(520, easing = FastOutSlowInEasing), RepeatMode.Reverse, StartOffset(160)),
            label = "dot1"
        )
        val dot2 by transition.animateFloat(
            initialValue = 0.35f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(520, easing = FastOutSlowInEasing), RepeatMode.Reverse, StartOffset(320)),
            label = "dot2"
        )

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(
                            Charcoal.copy(alpha = 0.56f),
                            Color(0xFF231C19).copy(alpha = 0.72f)
                        )
                    )
                )
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {}
                ),
            contentAlignment = Alignment.Center
        ) {
            Surface(
                modifier = Modifier
                    .padding(horizontal = 28.dp)
                    .widthIn(min = 248.dp, max = 320.dp),
                shape = RoundedCornerShape(30.dp),
                color = Cream,
                shadowElevation = 20.dp,
                border = BorderStroke(1.5.dp, Color.White)
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 28.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Box(Modifier.size(134.dp), contentAlignment = Alignment.Center) {
                        Canvas(Modifier.fillMaxSize()) {
                            val r1 = ripple
                            val r2 = (ripple + 0.5f) % 1f
                            drawCircle(color = Peach.copy(alpha = 0.65f), radius = size.minDimension * 0.28f)
                            drawCircle(
                                color = Orange.copy(alpha = (1f - r1) * 0.32f),
                                radius = size.minDimension * (0.28f + 0.21f * r1),
                                style = Stroke(width = 2.dp.toPx())
                            )
                            drawCircle(
                                color = Orange.copy(alpha = (1f - r2) * 0.32f),
                                radius = size.minDimension * (0.28f + 0.21f * r2),
                                style = Stroke(width = 2.dp.toPx())
                            )
                            val padOuter = 11.dp.toPx()
                            drawArc(
                                brush = Brush.sweepGradient(listOf(Orange, Color(0xFFFFB27E), Color(0xFFD9522C), Orange)),
                                startAngle = spinCw,
                                sweepAngle = 245f,
                                useCenter = false,
                                topLeft = Offset(padOuter, padOuter),
                                size = Size(size.width - padOuter * 2f, size.height - padOuter * 2f),
                                style = Stroke(width = 4.2.dp.toPx(), cap = StrokeCap.Round)
                            )
                            val padInner = 21.dp.toPx()
                            drawArc(
                                color = Charcoal.copy(alpha = 0.28f),
                                startAngle = spinCcw,
                                sweepAngle = 115f,
                                useCenter = false,
                                topLeft = Offset(padInner, padInner),
                                size = Size(size.width - padInner * 2f, size.height - padInner * 2f),
                                style = Stroke(width = 2.8.dp.toPx(), cap = StrokeCap.Round)
                            )
                        }
                        Box(Modifier.graphicsLayer { scaleX = pulse; scaleY = pulse }) {
                            Logo(56.dp)
                        }
                    }

                    Text(
                        text = t(R.string.loading_title),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = Charcoal,
                        textAlign = TextAlign.Center
                    )

                    AnimatedContent(
                        targetState = slow,
                        transitionSpec = { fadeIn(tween(240)) togetherWith fadeOut(tween(180)) },
                        label = "loading_status"
                    ) { isSlow ->
                        if (isSlow) {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = Peach.copy(alpha = 0.65f)
                            ) {
                                Text(
                                    text = t(R.string.cold_start),
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color(0xFF9A421D),
                                    textAlign = TextAlign.Center
                                )
                            }
                        } else {
                            Text(
                                text = t(R.string.loading_subtitle),
                                style = MaterialTheme.typography.bodySmall,
                                color = Muted,
                                textAlign = TextAlign.Center
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        listOf(dot0, dot1, dot2).forEach { alpha ->
                            Box(
                                Modifier
                                    .size(8.dp)
                                    .graphicsLayer {
                                        val s = 0.72f + alpha * 0.4f
                                        scaleX = s
                                        scaleY = s
                                        this.alpha = alpha
                                    }
                                    .background(Orange, CircleShape)
                            )
                        }
                    }
                }
            }
        }
    }
}
