package app.cristal.ui.gestures

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.os.Handler
import android.os.Looper
import android.view.MotionEvent
import android.view.View
import kotlin.math.abs

/**
 * Barre d'accueil (en bas) : glisser vers le haut = accueil, glisser et maintenir = multitâche,
 * glisser le long de la barre = app précédente.
 */
@SuppressLint("ViewConstructor")
class HomeBarView(
    context: Context,
    private val onHome: () -> Unit,
    private val onMultitask: () -> Unit,
    private val onSwitch: (Int) -> Unit,
) : View(context) {
    private val d = resources.displayMetrics.density
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xE6FFFFFF.toInt() }
    private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x55000000; style = Paint.Style.STROKE; strokeWidth = 1f * d }
    private val handler = Handler(Looper.getMainLooper())
    private var downX = 0f; private var downY = 0f
    private var lastY = 0f; private var lastT = 0L
    private var handled = false
    private val holdCheck = Runnable {
        if (!handled && downY - lastY > 70 * d) { handled = true; performHapticFeedback(HAPTIC_FEEDBACK_ENABLED); onMultitask() }
    }

    override fun onDraw(canvas: Canvas) {
        val w = 134 * d; val h = 5 * d
        val r = RectF((width - w) / 2, height - 9 * d - h, (width + w) / 2, height - 9 * d)
        canvas.drawRoundRect(r, h, h, paint)
        canvas.drawRoundRect(r, h, h, stroke)
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(e: MotionEvent): Boolean {
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> { downX = e.rawX; downY = e.rawY; lastY = e.rawY; lastT = e.eventTime; handled = false }
            MotionEvent.ACTION_MOVE -> {
                val moved = abs(e.rawY - lastY) > 4 * d
                lastY = e.rawY
                if (moved) { lastT = e.eventTime; handler.removeCallbacks(holdCheck); handler.postDelayed(holdCheck, 220) }
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                handler.removeCallbacks(holdCheck)
                if (!handled && e.actionMasked == MotionEvent.ACTION_UP) {
                    val dy = downY - e.rawY; val dx = e.rawX - downX
                    when {
                        dy > 28 * d && dy > abs(dx) -> onHome()
                        abs(dx) > 50 * d -> onSwitch(if (dx > 0) 1 else -1)
                    }
                }
            }
        }
        return true
    }
}
