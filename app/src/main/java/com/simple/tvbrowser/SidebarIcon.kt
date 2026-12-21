package com.simple.tvbrowser

import android.graphics.Canvas
import android.graphics.ColorFilter
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.drawable.Drawable

/** Small native stroke icons; no emoji fonts, image loading or additional dependency. */
internal class SidebarIcon(private val label: String, inkColor: Int) : Drawable() {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        this.color = inkColor
        style = Paint.Style.STROKE
        strokeWidth = 1.8f
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }

    override fun draw(canvas: Canvas) {
        if (bounds.isEmpty) return
        canvas.save()
        canvas.translate(bounds.left.toFloat(), bounds.top.toFloat())
        canvas.scale(bounds.width() / 24f, bounds.height() / 24f)
        fun line(vararg xy: Float) {
            val path = Path().apply {
                moveTo(xy[0], xy[1])
                for (i in 2 until xy.size step 2) lineTo(xy[i], xy[i + 1])
            }
            canvas.drawPath(path, paint)
        }
        fun rect(l: Float, t: Float, r: Float, b: Float, radius: Float = 1.5f) {
            canvas.drawRoundRect(l, t, r, b, radius, radius, paint)
        }
        when (label) {
            "검색" -> {
                canvas.drawCircle(10f, 10f, 6f, paint)
                line(14.5f, 14.5f, 21f, 21f)
            }
            "홈" -> {
                line(3f, 11f, 12f, 3f, 21f, 11f)
                line(5f, 10f, 5f, 21f, 10f, 21f, 10f, 15f, 14f, 15f, 14f, 21f, 19f, 21f, 19f, 10f)
            }
            "영화" -> {
                rect(3f, 6f, 21f, 20f)
                line(3f, 10f, 21f, 10f)
                line(6f, 6f, 9f, 10f)
                line(13f, 6f, 16f, 10f)
            }
            "드라마" -> {
                rect(3f, 6f, 21f, 19f)
                line(8f, 2.5f, 12f, 6f, 16f, 2.5f)
                line(7f, 22f, 17f, 22f)
            }
            "예능" -> {
                line(12f, 3f, 14.7f, 9.2f, 21.5f, 9.8f, 16.3f, 14.2f, 18f, 21f, 12f, 17.4f, 6f, 21f, 7.7f, 14.2f, 2.5f, 9.8f, 9.3f, 9.2f, 12f, 3f)
            }
            "시사교양" -> {
                rect(3f, 4f, 21f, 20f)
                rect(6f, 7f, 10f, 11f, 0f)
                line(13f, 7f, 18f, 7f)
                line(13f, 11f, 18f, 11f)
                line(6f, 15f, 18f, 15f)
            }
            "시청기록" -> {
                canvas.drawArc(4f, 4f, 20f, 20f, 225f, 310f, false, paint)
                line(3f, 4f, 3f, 10f, 9f, 10f)
                line(12f, 8f, 12f, 12f, 15.5f, 14f)
            }
            "앱 종료" -> {
                line(11f, 4f, 4f, 4f, 4f, 20f, 11f, 20f)
                line(9f, 12f, 21f, 12f)
                line(17f, 8f, 21f, 12f, 17f, 16f)
            }
            else -> {
                // settings: three adjustment sliders
                line(4f, 6f, 20f, 6f)
                line(4f, 12f, 20f, 12f)
                line(4f, 18f, 20f, 18f)
                line(9f, 3.5f, 9f, 8.5f)
                line(15f, 9.5f, 15f, 14.5f)
                line(8f, 15.5f, 8f, 20.5f)
            }
        }
        canvas.restore()
    }

    override fun setAlpha(alpha: Int) { paint.alpha = alpha; invalidateSelf() }
    override fun setColorFilter(colorFilter: ColorFilter?) { paint.colorFilter = colorFilter; invalidateSelf() }
    @Suppress("DEPRECATION")
    override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
}
