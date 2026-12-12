package app.chatheads.overlay

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Shader
import android.view.View
import app.chatheads.util.dp
import kotlin.math.max

/** The floating chat head: circular avatar, app badge, unread count, glassy rim and soft shadow. */
@SuppressLint("ViewConstructor")
class BubbleView(context: Context) : View(context) {
    var sizePx: Int = context.dp(60).toInt()
        set(v) { if (field != v) { field = v; requestLayout(); invalidate() } }
    var avatar: Bitmap? = null
        set(v) { field = v; invalidate() }
    var appIcon: Bitmap? = null
        set(v) { field = v; invalidate() }
    // Only redraw when something actually changed (the shadow layer is software-rendered).
    var count: Int = 0
        set(v) { if (field != v) { field = v; invalidate() } }
    var showBadge: Boolean = true
        set(v) { if (field != v) { field = v; invalidate() } }
    var accent: Int = 0xFF7C5CFF.toInt()
        set(v) { if (field != v) { field = v; invalidate() } }

    private val pad = context.dp(10)
    private val basePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        setShadowLayer(context.dp(6), 0f, context.dp(2), 0x66000000)
    }
    private val bitmapPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        textAlign = Paint.Align.CENTER
        isFakeBoldText = true
    }

    init {
        setLayerType(LAYER_TYPE_SOFTWARE, null) // needed for the shadow layer
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val s = (sizePx + pad * 2).toInt()
        setMeasuredDimension(s, s)
    }

    override fun onDraw(canvas: Canvas) {
        val cx = width / 2f
        val cy = height / 2f
        val r = sizePx / 2f
        canvas.drawCircle(cx, cy, r, basePaint)

        val main = avatar ?: appIcon
        if (main != null) {
            if (avatar == null) {
                fillPaint.color = Color.WHITE
                canvas.drawCircle(cx, cy, r, fillPaint)
                drawCircleBitmap(canvas, main, cx, cy, r * 0.82f)
            } else {
                drawCircleBitmap(canvas, main, cx, cy, r)
            }
        } else {
            fillPaint.color = accent
            canvas.drawCircle(cx, cy, r, fillPaint)
        }

        // Glassy rim
        ringPaint.strokeWidth = context.dp(2)
        ringPaint.color = 0xCCFFFFFF.toInt()
        canvas.drawCircle(cx, cy, r - ringPaint.strokeWidth / 2, ringPaint)

        // Small app badge when the main picture is a person
        val icon = appIcon
        if (avatar != null && icon != null) {
            val br = r * 0.36f
            val bx = cx + r * 0.72f
            val by = cy + r * 0.72f
            fillPaint.color = Color.WHITE
            canvas.drawCircle(bx, by, br + context.dp(1.5f), fillPaint)
            drawCircleBitmap(canvas, icon, bx, by, br)
        }

        if (showBadge && count > 0) {
            val br = max(r * 0.3f, context.dp(9))
            val bx = cx + r * 0.72f
            val by = cy - r * 0.72f
            fillPaint.color = 0xFFFF3B5C.toInt()
            canvas.drawCircle(bx, by, br, fillPaint)
            ringPaint.strokeWidth = context.dp(1.5f)
            ringPaint.color = Color.WHITE
            canvas.drawCircle(bx, by, br, ringPaint)
            textPaint.textSize = br * 1.1f
            val label = if (count > 99) "99+" else count.toString()
            canvas.drawText(label, bx, by - (textPaint.descent() + textPaint.ascent()) / 2, textPaint)
        }
    }

    private fun drawCircleBitmap(canvas: Canvas, b: Bitmap, cx: Float, cy: Float, r: Float) {
        if (b.isRecycled) return
        val shader = BitmapShader(b, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
        val scale = max(2 * r / b.width, 2 * r / b.height)
        val m = Matrix()
        m.setScale(scale, scale)
        m.postTranslate(cx - b.width * scale / 2, cy - b.height * scale / 2)
        shader.setLocalMatrix(m)
        bitmapPaint.shader = shader
        canvas.drawCircle(cx, cy, r, bitmapPaint)
        bitmapPaint.shader = null
    }
}

/** The "drop here to dismiss" target shown at the bottom of the screen while dragging a bubble. */
@SuppressLint("ViewConstructor")
class TrashView(context: Context) : View(context) {
    var overTarget = false
        set(v) {
            if (field != v) { field = v; animate().scaleX(if (v) 1.25f else 1f).scaleY(if (v) 1.25f else 1f).setDuration(120).start() }
        }
    val diameter = context.dp(64)
    private val pad = context.dp(16)
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xCC1B1B24.toInt()
        setShadowLayer(context.dp(8), 0f, context.dp(2), 0x55000000)
    }
    private val rim = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; strokeWidth = context.dp(1.5f); color = 0x88FFFFFF.toInt()
    }
    private val cross = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; strokeWidth = context.dp(3); color = Color.WHITE; strokeCap = Paint.Cap.ROUND
    }

    init { setLayerType(LAYER_TYPE_SOFTWARE, null) }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val s = (diameter + pad * 2).toInt()
        setMeasuredDimension(s, s)
    }

    override fun onDraw(canvas: Canvas) {
        val c = width / 2f
        val r = diameter / 2
        canvas.drawCircle(c, c, r, fill)
        canvas.drawCircle(c, c, r, rim)
        val k = r * 0.32f
        canvas.drawLine(c - k, c - k, c + k, c + k, cross)
        canvas.drawLine(c + k, c - k, c - k, c + k, cross)
    }
}
