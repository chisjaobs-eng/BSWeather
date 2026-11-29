package com.brightstar.weather.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.util.AttributeSet
import android.view.View

/**
 * 毛玻璃背景：在极小尺寸位图上绘制渐变 + 天气色光斑，做多次盒式模糊后拉伸铺满整屏。
 * 老设备（Android 7）上开销极低，且没有任何 RenderScript / RenderEffect 依赖。
 */
class BackdropView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    private var backdrop: Bitmap? = null
    private val paint = Paint(Paint.FILTER_BITMAP_FLAG or Paint.DITHER_FLAG)
    private val dst = Rect()

    private var lastTop = 0xFF1B3E73.toInt()
    private var lastBottom = 0xFF3F6D96.toInt()
    private var lastAccent = 0xFFFFC46B.toInt()

    fun setPalette(top: Int, bottom: Int, accent: Int) {
        if (top == lastTop && bottom == lastBottom && accent == lastAccent && backdrop != null) return
        lastTop = top
        lastBottom = bottom
        lastAccent = accent
        val newBitmap = buildBackdrop(top, bottom, accent)
        val old = backdrop
        backdrop = newBitmap
        invalidate()
        old?.recycle()
    }

    override fun onDraw(canvas: Canvas) {
        if (backdrop == null) {
            backdrop = buildBackdrop(lastTop, lastBottom, lastAccent)
        }
        val bmp = backdrop ?: return
        dst.set(0, 0, width, height)
        canvas.drawBitmap(bmp, null, dst, paint)
    }

    override fun onDetachedFromWindow() {
        super.onDetachedFromWindow()
        backdrop?.recycle()
        backdrop = null
    }

    private fun buildBackdrop(top: Int, bottom: Int, accent: Int): Bitmap {
        val w = 44
        val h = 80
        val pixels = IntArray(w * h)

        // 1. 竖向渐变打底
        for (y in 0 until h) {
            val t = y / (h - 1f)
            val eased = t * t * (3f - 2f * t)
            val color = blend(top, bottom, eased)
            val rowStart = y * w
            for (x in 0 until w) {
                pixels[rowStart + x] = color
            }
        }

        // 2. 叠加天气色光斑，制造通透感
        addGlow(pixels, w, h, cx = 0.16f, cy = 0.10f, radius = 0.62f, color = accent, strength = 0.55f)
        addGlow(pixels, w, h, cx = 0.88f, cy = 0.34f, radius = 0.55f, color = accent, strength = 0.32f)
        addGlow(pixels, w, h, cx = 0.52f, cy = 0.98f, radius = 0.75f, color = accent, strength = 0.16f)

        // 3. 模糊，得到柔和的“雾面”质感
        boxBlur(pixels, w, h, radius = 3, passes = 3)

        val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        bitmap.setPixels(pixels, 0, w, 0, 0, w, h)
        return bitmap
    }

    private fun addGlow(
        pixels: IntArray,
        w: Int,
        h: Int,
        cx: Float,
        cy: Float,
        radius: Float,
        color: Int,
        strength: Float
    ) {
        val centerX = cx * w
        val centerY = cy * h
        val radiusPx = radius * w.coerceAtLeast(h)
        for (y in 0 until h) {
            for (x in 0 until w) {
                val dx = x - centerX
                val dy = y - centerY
                val dist = kotlin.math.sqrt(dx * dx + dy * dy)
                if (dist >= radiusPx) continue
                val falloff = 1f - dist / radiusPx
                val factor = falloff * falloff * strength
                val index = y * w + x
                pixels[index] = blend(pixels[index], color, factor)
            }
        }
    }

    private fun boxBlur(pixels: IntArray, w: Int, h: Int, radius: Int, passes: Int) {
        if (radius < 1) return
        val temp = IntArray(pixels.size)
        val div = radius * 2 + 1
        repeat(passes) {
            // 横向
            for (y in 0 until h) {
                val row = y * w
                for (x in 0 until w) {
                    var a = 0
                    var r = 0
                    var g = 0
                    var b = 0
                    for (k in -radius..radius) {
                        val xx = (x + k).coerceIn(0, w - 1)
                        val c = pixels[row + xx]
                        a += (c ushr 24) and 0xFF
                        r += (c ushr 16) and 0xFF
                        g += (c ushr 8) and 0xFF
                        b += c and 0xFF
                    }
                    temp[row + x] = ((a / div) shl 24) or ((r / div) shl 16) or ((g / div) shl 8) or (b / div)
                }
            }
            // 纵向
            for (x in 0 until w) {
                for (y in 0 until h) {
                    var a = 0
                    var r = 0
                    var g = 0
                    var b = 0
                    for (k in -radius..radius) {
                        val yy = (y + k).coerceIn(0, h - 1)
                        val c = temp[yy * w + x]
                        a += (c ushr 24) and 0xFF
                        r += (c ushr 16) and 0xFF
                        g += (c ushr 8) and 0xFF
                        b += c and 0xFF
                    }
                    pixels[y * w + x] =
                        ((a / div) shl 24) or ((r / div) shl 16) or ((g / div) shl 8) or (b / div)
                }
            }
        }
    }

    /** 按比例混合两个 ARGB 颜色，factor = 0 取 from，1 取 to */
    private fun blend(from: Int, to: Int, factor: Float): Int {
        val f = factor.coerceIn(0f, 1f)
        val a = (((from ushr 24) and 0xFF) * (1 - f) + ((to ushr 24) and 0xFF) * f).toInt()
        val r = (((from ushr 16) and 0xFF) * (1 - f) + ((to ushr 16) and 0xFF) * f).toInt()
        val g = (((from ushr 8) and 0xFF) * (1 - f) + ((to ushr 8) and 0xFF) * f).toInt()
        val b = ((from and 0xFF) * (1 - f) + (to and 0xFF) * f).toInt()
        return (a shl 24) or (r shl 16) or (g shl 8) or b
    }
}
