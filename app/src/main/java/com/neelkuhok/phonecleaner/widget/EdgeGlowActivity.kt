package com.neelkuhok.phonecleaner.widget

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Intent
import android.os.Bundle
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.neelkuhok.phonecleaner.MainActivity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Transparent full-screen activity shown when the widget button is tapped.
 * The screen edges glow like edge lighting — a flowing mint → sky → coral
 * gradient border with a soft outer bloom — while the cache is cleaned,
 * then the app opens on the cache-guide screen.
 */
class EdgeGlowActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Draw over whatever is on screen, keep it visible behind the glow.
        window.addFlags(WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS)
        setContent {
            EdgeGlowBorder()
            LaunchedEffect(Unit) {
                val freed = withContext(Dispatchers.IO) {
                    CacheCleaner.clearOwnCache(this@EdgeGlowActivity)
                }
                CacheCleaner.saveLastCleaned(this@EdgeGlowActivity, freed)
                refreshWidgets()
                // Let the glow play ~2s total before handing over to the app.
                delay(1_600)
                Toast.makeText(
                    this@EdgeGlowActivity,
                    if (freed > 0) "ক্যাশ পরিষ্কার হইছে ✨ ${CacheCleaner.formatBytes(freed)} মুক্ত"
                    else "ক্যাশ আগেই পরিষ্কার ছিল ✨",
                    Toast.LENGTH_LONG,
                ).show()
                startActivity(
                    Intent(this@EdgeGlowActivity, MainActivity::class.java).apply {
                        flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                            Intent.FLAG_ACTIVITY_CLEAR_TOP
                        putExtra(MainActivity.EXTRA_OPEN_CACHE_GUIDE, true)
                        putExtra(MainActivity.EXTRA_FREED_BYTES, freed)
                    },
                )
                finish()
                @Suppress("DEPRECATION")
                overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out)
            }
        }
    }

    private fun refreshWidgets() {
        val manager = AppWidgetManager.getInstance(this)
        val ids = manager.getAppWidgetIds(
            ComponentName(this, CleanerWidgetProvider::class.java),
        )
        if (ids.isNotEmpty()) {
            val intent = Intent(this, CleanerWidgetProvider::class.java).apply {
                action = AppWidgetManager.ACTION_APPWIDGET_UPDATE
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, ids)
            }
            sendBroadcast(intent)
        }
    }
}

@Composable
fun EdgeGlowBorder() {
    val transition = rememberInfiniteTransition(label = "edgeGlow")
    // One full flow of the gradient around the border.
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = (2 * PI).toFloat(),
        animationSpec = infiniteRepeatable(tween(1_400, easing = LinearEasing)),
        label = "phase",
    )
    // Gentle breathing of the glow strength.
    val pulse by transition.animateFloat(
        initialValue = 0.75f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            tween(700, easing = LinearEasing),
            repeatMode = androidx.compose.animation.core.RepeatMode.Reverse,
        ),
        label = "pulse",
    )

    val mint = Color(0xFF12C2A0)
    val sky = Color(0xFF38BDF8)
    val coral = Color(0xFFFF7A66)
    val amber = Color(0xFFFF9F43)

    Box(Modifier.fillMaxSize()) {
        Canvas(Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val radius = 64.dp.toPx()
            // Rotating gradient centre makes the colours flow around the edge.
            val cx = w / 2 + cos(phase) * w * 0.65f
            val cy = h / 2 + sin(phase) * h * 0.65f
            val brush = Brush.linearGradient(
                colors = listOf(mint, sky, coral, amber, mint),
                start = Offset(cx - w * 0.7f, cy - h * 0.7f),
                end = Offset(cx + w * 0.7f, cy + h * 0.7f),
            )
            // Soft outer bloom: several wide, faint strokes.
            listOf(46.dp, 34.dp, 24.dp).forEachIndexed { i, width ->
                drawRoundRect(
                    brush = brush,
                    topLeft = Offset(width.toPx() / 2, width.toPx() / 2),
                    size = Size(w - width.toPx(), h - width.toPx()),
                    cornerRadius = CornerRadius(radius, radius),
                    style = Stroke(width = width.toPx()),
                    alpha = (0.10f + i * 0.07f) * pulse,
                )
            }
            // Bright core line right at the screen edge.
            val core = 7.dp.toPx()
            drawRoundRect(
                brush = brush,
                topLeft = Offset(core / 2, core / 2),
                size = Size(w - core, h - core),
                cornerRadius = CornerRadius(radius, radius),
                style = Stroke(width = core),
                alpha = pulse,
            )
        }
    }
}
