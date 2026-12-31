package com.loyltworks.astrohop.game.ui

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Rect
import android.os.Build
import android.util.AttributeSet
import android.view.Choreographer
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import com.loyltworks.astrohop.game.engine.AstroHopEngine
import com.loyltworks.astrohop.game.model.AstroHopConfig
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.roundToInt

/** Runs the frame loop, draws the world and turns touches into drag-to-move and tap-to-fire. */
class AstroHopGameView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : View(context, attrs) {

    private val renderer = AstroHopRenderer()
    private val touchSlop = ViewConfiguration.get(context).scaledTouchSlop
    private val tapTimeout = ViewConfiguration.getLongPressTimeout()

    private var engine: AstroHopEngine? = null
    private var reduceMotion: () -> Boolean = { false }
    private var onFrame: () -> Unit = {}

    private var scale = 1f
    private var running = false

    private var dragPointerId = MotionEvent.INVALID_POINTER_ID
    private var downX = 0f
    private var downY = 0f
    private var mayBeTap = false

    private val frameCallback = object : Choreographer.FrameCallback {
        override fun doFrame(frameTimeNanos: Long) {
            if (!running) return
            engine?.step(frameTimeNanos, reduceMotion())
            onFrame()
            invalidate()
            // onFrame may have stopped the loop
            if (running) Choreographer.getInstance().postFrameCallback(this)
        }
    }

    init {
        isClickable = true
    }

    fun attach(engine: AstroHopEngine, reduceMotion: () -> Boolean, onFrame: () -> Unit) {
        this.engine = engine
        this.reduceMotion = reduceMotion
        this.onFrame = onFrame
        applySize()
    }

    fun start() {
        if (running) return
        running = true
        Choreographer.getInstance().postFrameCallback(frameCallback)
    }

    fun stop() {
        running = false
        Choreographer.getInstance().removeFrameCallback(frameCallback)
    }

    /**
     * Steering uses horizontal drags, which would trigger the system back gesture near the screen
     * edges. Android lets an app reserve up to 200 dp of each edge; use it where the thumb rests.
     */
    fun setEdgeDragProtected(protect: Boolean) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return
        systemGestureExclusionRects = if (protect && width > 0) {
            val density = resources.displayMetrics.density
            val edge = (48 * density).roundToInt()
            val bottom = height - (72 * density).roundToInt()
            val top = bottom - (200 * density).roundToInt()
            listOf(Rect(0, top, edge, bottom), Rect(width - edge, top, width, bottom))
        } else {
            emptyList()
        }
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        applySize()
    }

    private fun applySize() {
        if (width == 0 || height == 0) return
        scale = min(width / AstroHopConfig.LOGICAL_WIDTH, height / AstroHopConfig.MIN_LOGICAL_HEIGHT)
        engine?.updateCanvasSize(width / scale, height / scale)
    }

    override fun onDraw(canvas: Canvas) {
        val engine = engine ?: return
        canvas.save()
        canvas.scale(scale, scale)
        renderer.draw(canvas, engine)
        canvas.restore()
    }

    // Taps go through performClick() below, so accessibility services can fire too
    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(event: MotionEvent): Boolean {
        val engine = engine ?: return false
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                beginDrag(event, 0)
                mayBeTap = true
            }
            MotionEvent.ACTION_POINTER_DOWN -> {
                // One thumb steers, any other finger shoots
                mayBeTap = false
                performClick()
            }
            MotionEvent.ACTION_MOVE -> {
                val index = event.findPointerIndex(dragPointerId)
                if (index >= 0) {
                    val x = event.getX(index)
                    if (abs(x - downX) > touchSlop || abs(event.getY(index) - downY) > touchSlop) mayBeTap = false
                    engine.handleDragChanged(x / scale)
                }
            }
            MotionEvent.ACTION_POINTER_UP -> {
                if (event.getPointerId(event.actionIndex) == dragPointerId) {
                    beginDrag(event, if (event.actionIndex == 0) 1 else 0)
                }
            }
            MotionEvent.ACTION_UP -> {
                engine.handleDragEnded()
                if (mayBeTap && event.eventTime - event.downTime < tapTimeout) performClick()
            }
            MotionEvent.ACTION_CANCEL -> engine.handleDragEnded()
        }
        return true
    }

    private fun beginDrag(event: MotionEvent, pointerIndex: Int) {
        dragPointerId = event.getPointerId(pointerIndex)
        downX = event.getX(pointerIndex)
        downY = event.getY(pointerIndex)
        engine?.handleDragEnded()
        engine?.handleDragChanged(downX / scale)
    }

    override fun performClick(): Boolean {
        super.performClick()
        engine?.fireLaser()
        return true
    }

    override fun onDetachedFromWindow() {
        stop()
        super.onDetachedFromWindow()
    }
}
