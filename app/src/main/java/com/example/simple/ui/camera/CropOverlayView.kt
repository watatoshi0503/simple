package com.example.simple.ui.camera

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.View
import kotlin.math.hypot

/**
 * 画像の上に重ねて表示し、写真のトリミングのように
 * 「四隅をドラッグしてリサイズ」「内側をドラッグして移動」できる範囲選択ビュー。
 */
class CropOverlayView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : View(context, attrs) {

    private enum class Mode { NONE, DRAW_NEW, MOVE, RESIZE_TL, RESIZE_TR, RESIZE_BL, RESIZE_BR }

    private var mode = Mode.NONE
    private var hasSelection = false
    private val rect = RectF()

    // 新規描画時の固定アンカー(ドラッグ開始点)
    private var drawAnchorX = 0f
    private var drawAnchorY = 0f

    // 移動時の直前のタッチ位置
    private var lastX = 0f
    private var lastY = 0f

    private val density = context.resources.displayMetrics.density
    private val handleTouchRadius = 28f * density  // 指で四隅をつまみやすくするための判定範囲
    private val handleDrawRadius = 10f * density
    private val minSize = 24f * density

    private val dimPaint = Paint().apply {
        color = Color.parseColor("#88000000")
        style = Paint.Style.FILL
    }

    private val borderPaint = Paint().apply {
        color = Color.RED
        style = Paint.Style.STROKE
        strokeWidth = 4f
    }

    private val handlePaint = Paint().apply {
        color = Color.RED
        style = Paint.Style.FILL
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        val x = event.x
        val y = event.y

        when (event.action) {
            MotionEvent.ACTION_DOWN -> {
                mode = if (hasSelection) {
                    detectModeForTouch(x, y)
                } else {
                    Mode.DRAW_NEW
                }

                when (mode) {
                    Mode.DRAW_NEW -> {
                        drawAnchorX = x
                        drawAnchorY = y
                        rect.set(x, y, x, y)
                        hasSelection = true
                    }
                    Mode.MOVE -> {
                        lastX = x
                        lastY = y
                    }
                    else -> { /* リサイズ系は特別な初期化不要 */ }
                }
                invalidate()
            }

            MotionEvent.ACTION_MOVE -> {
                when (mode) {
                    Mode.DRAW_NEW -> {
                        rect.set(
                            minOf(drawAnchorX, x), minOf(drawAnchorY, y),
                            maxOf(drawAnchorX, x), maxOf(drawAnchorY, y)
                        )
                    }
                    Mode.MOVE -> {
                        val dx = x - lastX
                        val dy = y - lastY
                        var newLeft = rect.left + dx
                        var newTop = rect.top + dy
                        var newRight = rect.right + dx
                        var newBottom = rect.bottom + dy

                        // 画面外に出ないように補正
                        if (newLeft < 0) { newRight -= newLeft; newLeft = 0f }
                        if (newTop < 0) { newBottom -= newTop; newTop = 0f }
                        if (newRight > width) { val over = newRight - width; newLeft -= over; newRight = width.toFloat() }
                        if (newBottom > height) { val over = newBottom - height; newTop -= over; newBottom = height.toFloat() }

                        rect.set(newLeft, newTop, newRight, newBottom)
                        lastX = x
                        lastY = y
                    }
                    Mode.RESIZE_TL -> {
                        rect.left = x.coerceAtMost(rect.right - minSize)
                        rect.top = y.coerceAtMost(rect.bottom - minSize)
                    }
                    Mode.RESIZE_TR -> {
                        rect.right = x.coerceAtLeast(rect.left + minSize)
                        rect.top = y.coerceAtMost(rect.bottom - minSize)
                    }
                    Mode.RESIZE_BL -> {
                        rect.left = x.coerceAtMost(rect.right - minSize)
                        rect.bottom = y.coerceAtLeast(rect.top + minSize)
                    }
                    Mode.RESIZE_BR -> {
                        rect.right = x.coerceAtLeast(rect.left + minSize)
                        rect.bottom = y.coerceAtLeast(rect.top + minSize)
                    }
                    Mode.NONE -> { /* 何もしない */ }
                }
                invalidate()
            }

            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                mode = Mode.NONE
            }
        }
        return true
    }

    /** 既存の枠に対して、タッチ位置がどの操作(四隅/内側/枠外)に該当するか判定 */
    private fun detectModeForTouch(x: Float, y: Float): Mode {
        if (distance(x, y, rect.left, rect.top) <= handleTouchRadius) return Mode.RESIZE_TL
        if (distance(x, y, rect.right, rect.top) <= handleTouchRadius) return Mode.RESIZE_TR
        if (distance(x, y, rect.left, rect.bottom) <= handleTouchRadius) return Mode.RESIZE_BL
        if (distance(x, y, rect.right, rect.bottom) <= handleTouchRadius) return Mode.RESIZE_BR
        if (rect.contains(x, y)) return Mode.MOVE
        // 枠の外を新しくタッチした場合は、新しい範囲の描画を開始する
        return Mode.DRAW_NEW
    }

    private fun distance(x1: Float, y1: Float, x2: Float, y2: Float): Float =
        hypot((x1 - x2).toDouble(), (y1 - y2).toDouble()).toFloat()

    /** 現在選択されている矩形(このビュー自身の座標系)。未選択ならnull */
    fun getSelectionRect(): RectF? {
        if (!hasSelection) return null
        return RectF(rect)
    }

    /** 選択をクリアする(撮り直す時などに呼ぶ) */
    fun clearSelection() {
        hasSelection = false
        mode = Mode.NONE
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (!hasSelection) return

        // 選択範囲の外側を暗く塗る
        canvas.drawRect(0f, 0f, width.toFloat(), rect.top, dimPaint)
        canvas.drawRect(0f, rect.bottom, width.toFloat(), height.toFloat(), dimPaint)
        canvas.drawRect(0f, rect.top, rect.left, rect.bottom, dimPaint)
        canvas.drawRect(rect.right, rect.top, width.toFloat(), rect.bottom, dimPaint)

        // 選択範囲の枠線
        canvas.drawRect(rect, borderPaint)

        // 四隅のつまみ(ハンドル)
        canvas.drawCircle(rect.left, rect.top, handleDrawRadius, handlePaint)
        canvas.drawCircle(rect.right, rect.top, handleDrawRadius, handlePaint)
        canvas.drawCircle(rect.left, rect.bottom, handleDrawRadius, handlePaint)
        canvas.drawCircle(rect.right, rect.bottom, handleDrawRadius, handlePaint)
    }
}