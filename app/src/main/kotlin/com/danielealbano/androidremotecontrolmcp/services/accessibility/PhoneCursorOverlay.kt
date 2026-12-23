package com.danielealbano.androidremotecontrolmcp.services.accessibility

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.RectF
import android.graphics.drawable.GradientDrawable
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.WindowManager
import android.view.animation.DecelerateInterpolator
import android.widget.TextView
import com.danielealbano.androidremotecontrolmcp.R
import com.danielealbano.androidremotecontrolmcp.utils.Logger
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlin.coroutines.resume
import kotlin.math.abs
import kotlin.math.hypot

/**
 * The cursor and the Stop button, as two accessibility overlay windows. The cursor's window covers the screen and lets
 * every touch through; the Stop button's window is as small as the button and can be dragged out of the way. Both are
 * added once per server start and stay until it stops, because a window that comes and goes while a tool reads the
 * screen changes what the tool reads. Main thread only, except [glideTo], [press] and [follow].
 */
internal class PhoneCursorOverlay(
    private val context: Context,
    private val windowManager: WindowManager,
    private val onStop: () -> Unit,
) : PhoneCursor {
    private val main = Handler(Looper.getMainLooper())
    private var cursorView: CursorView? = null
    private var stopButton: View? = null

    fun attach() {
        if (cursorView == null) {
            val view = CursorView(context)
            if (add(view, cursorParams())) cursorView = view
        }
        if (stopButton == null) {
            val params = stopParams()
            val button = createStopButton(params)
            if (add(button, params)) stopButton = button
        }
    }

    fun remove() {
        listOfNotNull(cursorView?.also { it.cancel() }, stopButton).forEach { view ->
            runCatching { windowManager.removeView(view) }
                .onFailure { Logger.w(TAG, "Could not remove an overlay", it) }
        }
        cursorView = null
        stopButton = null
    }

    override suspend fun glideTo(
        x: Float,
        y: Float,
    ) = withContext(Dispatchers.Main) {
        val view = cursorView ?: return@withContext
        suspendCancellableCoroutine { continuation ->
            view.moveTo(x, y, null) { if (continuation.isActive) continuation.resume(Unit) }
        }
    }

    override fun press() {
        main.post { cursorView?.press() }
    }

    override fun follow(
        x: Float,
        y: Float,
        durationMs: Long,
    ) {
        main.post { cursorView?.moveTo(x, y, durationMs) {} }
    }

    private fun add(
        view: View,
        params: WindowManager.LayoutParams,
    ): Boolean =
        runCatching { windowManager.addView(view, params) }
            .onFailure { Logger.w(TAG, "Could not add an overlay", it) }
            .isSuccess

    private fun cursorParams() =
        WindowManager
            .LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                    WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
                PixelFormat.TRANSLUCENT,
            ).apply {
                layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
            }

    private fun stopParams() =
        WindowManager
            .LayoutParams(
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
                PixelFormat.TRANSLUCENT,
            ).apply {
                gravity = Gravity.TOP or Gravity.END
                x = STOP_MARGIN_DP.dp().toInt()
                y = (context.resources.displayMetrics.heightPixels * STOP_START_HEIGHT).toInt()
            }

    @SuppressLint("ClickableViewAccessibility") // A press without a drag goes through performClick
    private fun createStopButton(params: WindowManager.LayoutParams): View {
        val button =
            TextView(context).apply {
                text = context.getString(R.string.phone_cursor_stop)
                contentDescription = context.getString(R.string.phone_cursor_stop_description)
                setTextColor(Color.WHITE)
                textSize = STOP_TEXT_SP
                gravity = Gravity.CENTER
                minHeight = STOP_MIN_HEIGHT_DP.dp().toInt()
                setPadding(STOP_PADDING_DP.dp().toInt(), 0, STOP_PADDING_DP.dp().toInt(), 0)
                background =
                    GradientDrawable().apply {
                        setColor(STOP_COLOR)
                        cornerRadius = STOP_MIN_HEIGHT_DP.dp()
                    }
                setOnClickListener { onStop() }
            }
        val slop = ViewConfiguration.get(context).scaledTouchSlop
        var downX = 0f
        var downY = 0f
        var startX = 0
        var startY = 0
        var dragged = false
        button.setOnTouchListener { view, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    downX = event.rawX
                    downY = event.rawY
                    startX = params.x
                    startY = params.y
                    dragged = false
                }

                MotionEvent.ACTION_MOVE -> {
                    val dx = event.rawX - downX
                    val dy = event.rawY - downY
                    if (abs(dx) > slop || abs(dy) > slop) dragged = true
                    if (dragged) {
                        // Placed from the right edge, so x grows to the left
                        params.x = (startX - dx).toInt().coerceAtLeast(0)
                        params.y = (startY + dy).toInt().coerceAtLeast(0)
                        runCatching { windowManager.updateViewLayout(view, params) }
                    }
                }

                MotionEvent.ACTION_UP -> {
                    if (!dragged) view.performClick()
                }
            }
            true
        }
        return button
    }

    private fun Int.dp(): Float = this * context.resources.displayMetrics.density

    private companion object {
        const val TAG = "MCP:PhoneCursor"
        const val STOP_MARGIN_DP = 8
        const val STOP_START_HEIGHT = 0.3f
        const val STOP_MIN_HEIGHT_DP = 48
        const val STOP_PADDING_DP = 18
        const val STOP_TEXT_SP = 15f
        const val STOP_COLOR = 0xF2D92D20.toInt()
    }
}

/** Draws the arrow, its name tag and a ring for a press. Points are screen coordinates. Main thread only. */
@SuppressLint("ViewConstructor")
private class CursorView(
    context: Context,
) : View(context) {
    private val density = resources.displayMetrics.density
    private val label = context.getString(R.string.phone_cursor_label)
    private val origin = IntArray(2)
    private var pointX = resources.displayMetrics.widthPixels / 2f
    private var pointY = resources.displayMetrics.heightPixels / 2f
    private var ring = 1f
    private var moving: ValueAnimator? = null
    private var pressing: ValueAnimator? = null
    private val fade = Runnable { animate().alpha(0f).setDuration(FADE_MS).start() }

    private val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = CURSOR_COLOR }
    private val outline =
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            style = Paint.Style.STROKE
            strokeWidth = 2.5f * density
            strokeJoin = Paint.Join.ROUND
        }
    private val ringPaint =
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = CURSOR_COLOR
            style = Paint.Style.STROKE
            strokeWidth = 4f * density
        }
    private val text =
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 13f * resources.displayMetrics.scaledDensityCompat()
        }

    /** An arrow whose tip is the origin, in dp. */
    private val arrow =
        Path().apply {
            moveTo(0f, 0f)
            lineTo(0f, 30f * density)
            lineTo(8f * density, 23f * density)
            lineTo(13f * density, 34f * density)
            lineTo(18f * density, 32f * density)
            lineTo(13f * density, 21f * density)
            lineTo(23f * density, 21f * density)
            close()
        }

    init {
        alpha = 0f
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
    }

    fun moveTo(
        x: Float,
        y: Float,
        durationMs: Long?,
        onArrived: () -> Unit,
    ) {
        wake()
        moving?.cancel()
        val fromX = pointX
        val fromY = pointY
        if (hypot(x - fromX, y - fromY) < 1f) {
            onArrived()
            return
        }
        moving =
            ValueAnimator.ofFloat(0f, 1f).apply {
                duration = durationMs ?: GLIDE_MS
                if (durationMs == null) interpolator = DecelerateInterpolator()
                addUpdateListener {
                    val done = it.animatedValue as Float
                    pointX = fromX + (x - fromX) * done
                    pointY = fromY + (y - fromY) * done
                    invalidate()
                }
                addListener(
                    object : AnimatorListenerAdapter() {
                        // Also after a cancel: whoever waits for the cursor goes on
                        override fun onAnimationEnd(animation: Animator) = onArrived()
                    },
                )
                start()
            }
    }

    fun press() {
        wake()
        pressing?.cancel()
        pressing =
            ValueAnimator.ofFloat(0f, 1f).apply {
                duration = PRESS_MS
                addUpdateListener {
                    ring = it.animatedValue as Float
                    invalidate()
                }
                start()
            }
    }

    fun cancel() {
        removeCallbacks(fade)
        moving?.cancel()
        pressing?.cancel()
        animate().cancel()
    }

    private fun wake() {
        removeCallbacks(fade)
        animate().cancel()
        alpha = 1f
        postDelayed(fade, IDLE_MS)
    }

    override fun onDraw(canvas: Canvas) {
        getLocationOnScreen(origin)
        canvas.save()
        canvas.translate(pointX - origin[0], pointY - origin[1])
        if (ring < 1f) {
            ringPaint.alpha = ((1f - ring) * OPAQUE).toInt()
            canvas.drawCircle(0f, 0f, (8f + 30f * ring) * density, ringPaint)
        }
        canvas.drawPath(arrow, outline)
        canvas.drawPath(arrow, fill)
        drawLabel(canvas)
        canvas.restore()
    }

    /** The name tag sits right below the arrow, or on its other side when it would leave the screen. */
    private fun drawLabel(canvas: Canvas) {
        val padding = 9f * density
        val tagWidth = text.measureText(label) + 2 * padding
        val tagHeight = text.textSize + padding
        val gap = 20f * density
        val left = if (pointX + gap + tagWidth > width) -gap - tagWidth else gap
        val below = 34f * density
        val top = if (pointY + below + tagHeight > height) -tagHeight - gap else below
        canvas.drawRoundRect(RectF(left, top, left + tagWidth, top + tagHeight), tagHeight / 2, tagHeight / 2, fill)
        canvas.drawText(label, left + padding, top + tagHeight / 2 - (text.ascent() + text.descent()) / 2, text)
    }

    @Suppress("DEPRECATION")
    private fun android.util.DisplayMetrics.scaledDensityCompat(): Float = scaledDensity

    private companion object {
        const val CURSOR_COLOR = 0xFF2563EB.toInt()
        const val GLIDE_MS = 350L
        const val PRESS_MS = 400L
        const val FADE_MS = 300L
        const val IDLE_MS = 4_000L
        const val OPAQUE = 255
    }
}
