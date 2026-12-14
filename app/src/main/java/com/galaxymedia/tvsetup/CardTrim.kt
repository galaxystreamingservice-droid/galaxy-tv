package com.galaxymedia.tvsetup

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorFilter
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.drawable.Drawable
import java.util.Calendar
import java.util.Random

/**
 * Theme trim for every message card (v0.14.22). The card is the same everywhere: icon, label, title, text, buttons.
 * Only the edges and the label color follow the current theme. Decorations stay near the edges so the text is never covered.
 * Still drawing (no animation), so it is the same on every stick.
 */
object CardTrim {

    /** "christmas", "sports", "space", "thanksgiving", "newyear", "valentines", "stpatricks", "easter", "july4", "halloween", or "" (plain gold). */
    fun theme(ctx: Context): String {
        val p = Prefs(ctx)
        if (p.highContrast) return ""
        val wp = try { Themes.resolve(p.wallpaper, Themes.liteFor(ctx, p.animations), p.rotateMin) } catch (e: Exception) { p.wallpaper }
        return fromBackground(wp, p.previewScene.ifEmpty { Seasons.sceneFor(Calendar.getInstance()) })
    }

    /** The same rule, for screens that already know their background and scene (Home). */
    fun fromBackground(wallpaper: String, scene: String): String = when (wallpaper) {
        "stadium" -> "sports"
        "season" -> if (scene == "galaxy" || scene.isEmpty()) "space" else scene
        "galaxy_g", "stars", "nebula", "aurora" -> "space"
        else -> ""
    }

    /** Label color: a hint of the theme, never strong enough to fight the gold. */
    fun accent(theme: String): Int = when (theme) {
        "christmas" -> Color.parseColor("#E8A3A3")
        "space" -> Color.parseColor("#B9A6F0")
        "thanksgiving" -> Color.parseColor("#E2A15E")
        "newyear" -> Gold.GOLD_HI
        "valentines" -> Color.parseColor("#F2A7BF")
        "stpatricks" -> Color.parseColor("#8FD19E")
        "halloween" -> Color.parseColor("#F0A050")
        "july4" -> Color.parseColor("#A9C1F2")
        "easter" -> Color.parseColor("#CDB6EC")
        else -> Gold.GOLD
    }

    /** The card's background: dark glass, gold line, plus the theme's edge touches. */
    fun background(ctx: Context, theme: String, fill: Int, radius: Float, stroke: Float): Drawable =
        Trim(theme, ctx.resources.displayMetrics.density, fill, radius, stroke)

    private class Trim(
        private val theme: String,
        private val d: Float,
        private val fill: Int,
        private val radius: Float,
        private val stroke: Float
    ) : Drawable() {
        private val p = Paint(Paint.ANTI_ALIAS_FLAG)

        override fun draw(c: Canvas) {
            val b = bounds
            if (b.width() <= 0 || b.height() <= 0) return
            // Bulbs and the snow cap sit on the line, so leave room for them inside the card's own area.
            val inset = if (theme == "sports" || theme == "christmas") 6f * d else stroke / 2f
            val r = RectF(b.left + inset, b.top + inset, b.right - inset, b.bottom - inset)
            val shape = Path().apply { addRoundRect(r, radius, radius, Path.Direction.CW) }

            p.style = Paint.Style.FILL; p.shader = null; p.color = fill
            c.drawPath(shape, p)

            // Inside touches, clipped to the card
            c.save()
            c.clipPath(shape)
            inside(c, r)
            c.restore()

            p.style = Paint.Style.STROKE; p.shader = null; p.strokeWidth = stroke; p.color = Gold.GOLD
            c.drawPath(shape, p)
            p.style = Paint.Style.FILL

            outside(c, r)
        }

        /** Faint things inside the card, kept to the outer sixth on each side. */
        private fun inside(c: Canvas, r: RectF) {
            val rnd = Random(7L)
            when (theme) {
                "space" -> {
                    p.shader = RadialGradient(r.right - r.width() * 0.18f, r.top + r.height() * 0.25f, r.width() * 0.45f,
                        intArrayOf(Color.argb(60, 150, 110, 230), Color.argb(0, 150, 110, 230)), null, Shader.TileMode.CLAMP)
                    c.drawRect(r, p); p.shader = null
                    sideDots(c, r, rnd, 34, 0.6f, 1.6f, Color.rgb(236, 230, 255), 90, 220)
                }
                "christmas" -> sideDots(c, r, rnd, 22, 1.0f, 2.2f, Color.WHITE, 120, 230)
                "halloween" -> {
                    p.shader = RadialGradient(r.centerX(), r.bottom, r.width() * 0.6f,
                        intArrayOf(Color.argb(60, 240, 140, 50), Color.argb(0, 240, 140, 50)), null, Shader.TileMode.CLAMP)
                    c.drawRect(r, p); p.shader = null
                }
                "stpatricks" -> {
                    p.shader = RadialGradient(r.left, r.bottom, r.width() * 0.5f,
                        intArrayOf(Color.argb(50, 90, 190, 120), Color.argb(0, 90, 190, 120)), null, Shader.TileMode.CLAMP)
                    c.drawRect(r, p); p.shader = null
                }
                "thanksgiving" -> {
                    p.shader = RadialGradient(r.right, r.bottom, r.width() * 0.5f,
                        intArrayOf(Color.argb(55, 226, 150, 80), Color.argb(0, 226, 150, 80)), null, Shader.TileMode.CLAMP)
                    c.drawRect(r, p); p.shader = null
                }
                "newyear", "july4" -> sideDots(c, r, rnd, 18, 0.8f, 1.8f, Gold.GOLD_HI, 90, 200)
            }
        }

        /** Touches that sit on the gold line or in the corners. */
        private fun outside(c: Canvas, r: RectF) {
            when (theme) {
                "christmas" -> { snowCap(c, r); holly(c, r.left + 14f * d, r.top + 4f * d, false); holly(c, r.right - 14f * d, r.top + 4f * d, true) }
                "sports" -> bulbs(c, r)
                "thanksgiving" -> {
                    val cols = intArrayOf(Color.rgb(214, 150, 70), Color.rgb(176, 96, 48), Color.rgb(128, 40, 48))
                    leaves(c, r.left + 10f * d, r.bottom - 10f * d, cols, 1f); leaves(c, r.right - 10f * d, r.bottom - 10f * d, cols, -1f)
                }
                "newyear" -> { confetti(c, r.left + 8f * d, r.top + 8f * d, 1f); confetti(c, r.right - 8f * d, r.top + 8f * d, -1f) }
                "valentines" -> { heart(c, r.left + 16f * d, r.top + 14f * d, 7f * d); heart(c, r.left + 30f * d, r.top + 9f * d, 4.5f * d); heart(c, r.right - 16f * d, r.bottom - 14f * d, 7f * d) }
                "stpatricks" -> { clover(c, r.left + 16f * d, r.top + 16f * d); clover(c, r.right - 16f * d, r.bottom - 16f * d) }
                "easter" -> {
                    val cols = intArrayOf(Color.rgb(246, 196, 214), Color.rgb(200, 226, 246), Color.rgb(222, 206, 246), Color.rgb(250, 236, 180))
                    for (i in 0..3) { p.color = cols[i]; c.drawOval(RectF(r.left + (10f + i * 13f) * d, r.bottom - 22f * d, r.left + (19f + i * 13f) * d, r.bottom - 10f * d), p) }
                }
                "july4" -> { stars(c, r.left + 14f * d, r.top + 14f * d); stars(c, r.right - 14f * d, r.top + 14f * d) }
            }
        }

        private fun sideDots(c: Canvas, r: RectF, rnd: Random, n: Int, minR: Float, maxR: Float, color: Int, aMin: Int, aMax: Int) {
            for (i in 0 until n) {
                val band = r.width() * 0.16f
                val x = if (rnd.nextBoolean()) r.left + rnd.nextFloat() * band else r.right - rnd.nextFloat() * band
                val y = r.top + rnd.nextFloat() * r.height()
                p.color = (color and 0x00FFFFFF) or ((aMin + rnd.nextInt(aMax - aMin + 1)) shl 24)
                c.drawCircle(x, y, (minR + rnd.nextFloat() * (maxR - minR)) * d, p)
            }
        }

        private fun snowCap(c: Canvas, r: RectF) {
            val rnd = Random(3L)
            p.color = Color.argb(245, 250, 252, 255)
            val left = r.left + radius * 0.6f; val right = r.right - radius * 0.6f
            c.drawRoundRect(RectF(left, r.top - 2.5f * d, right, r.top + 2.5f * d), 3f * d, 3f * d, p)
            var x = left
            while (x < right) {
                c.drawCircle(x, r.top - 0.5f * d, (2.2f + rnd.nextFloat() * 2.6f) * d, p)
                x += (5f + rnd.nextFloat() * 6f) * d
            }
        }

        private fun holly(c: Canvas, x: Float, y: Float, flip: Boolean) {
            val s = if (flip) -1f else 1f
            p.color = Color.rgb(46, 110, 64)
            c.save(); c.rotate(-30f * s, x, y); c.drawOval(RectF(x - 11f * d, y - 4f * d, x + 1f * d, y + 4f * d), p); c.restore()
            c.save(); c.rotate(25f * s, x, y); c.drawOval(RectF(x - 1f * d, y - 4f * d, x + 11f * d, y + 4f * d), p); c.restore()
            p.color = Color.rgb(196, 40, 48)
            c.drawCircle(x - 2f * d, y + 2f * d, 3f * d, p); c.drawCircle(x + 2.5f * d, y + 3f * d, 3f * d, p)
        }

        private fun bulbs(c: Canvas, r: RectF) {
            val step = 30f * d
            val pts = ArrayList<FloatArray>()
            var x = r.left + radius; while (x <= r.right - radius) { pts += floatArrayOf(x, r.top); pts += floatArrayOf(x, r.bottom); x += step }
            var y = r.top + radius; while (y <= r.bottom - radius) { pts += floatArrayOf(r.left, y); pts += floatArrayOf(r.right, y); y += step }
            for (pt in pts) {
                p.shader = RadialGradient(pt[0], pt[1], 8f * d, intArrayOf(Color.argb(110, 255, 205, 120), Color.argb(0, 255, 205, 120)), null, Shader.TileMode.CLAMP)
                c.drawCircle(pt[0], pt[1], 8f * d, p)
                p.shader = null; p.color = Color.rgb(255, 228, 168)
                c.drawCircle(pt[0], pt[1], 3.2f * d, p)
            }
        }

        private fun leaves(c: Canvas, x: Float, y: Float, cols: IntArray, s: Float) {
            for (i in 0..2) {
                p.color = cols[i]
                c.save(); c.rotate((-50f + i * 35f) * s, x, y)
                c.drawOval(RectF(x + (i * 7f - 4f) * d * s - 6f * d, y - 3f * d, x + (i * 7f - 4f) * d * s + 6f * d, y + 3f * d), p)
                c.restore()
            }
        }

        private fun confetti(c: Canvas, x: Float, y: Float, s: Float) {
            val rnd = Random(5L)
            val cols = intArrayOf(Gold.GOLD_HI, Gold.IVORY, Color.rgb(232, 163, 163), Gold.GOLD)
            for (i in 0 until 9) {
                p.color = cols[i % 4]
                val cx = x + rnd.nextFloat() * 34f * d * s; val cy = y + rnd.nextFloat() * 22f * d
                c.save(); c.rotate(rnd.nextFloat() * 180f, cx, cy)
                c.drawRect(cx - 2.5f * d, cy - 1.2f * d, cx + 2.5f * d, cy + 1.2f * d, p)
                c.restore()
            }
        }

        private fun heart(c: Canvas, x: Float, y: Float, s: Float) {
            p.color = Color.rgb(226, 120, 150)
            val path = Path().apply {
                moveTo(x, y + s * 0.9f)
                cubicTo(x - s * 1.4f, y - s * 0.1f, x - s * 0.6f, y - s * 1.1f, x, y - s * 0.35f)
                cubicTo(x + s * 0.6f, y - s * 1.1f, x + s * 1.4f, y - s * 0.1f, x, y + s * 0.9f)
                close()
            }
            c.drawPath(path, p)
        }

        private fun clover(c: Canvas, x: Float, y: Float) {
            p.color = Color.rgb(70, 160, 100)
            val q = 4.2f * d
            c.drawCircle(x, y - q, q, p); c.drawCircle(x - q, y + q * 0.4f, q, p); c.drawCircle(x + q, y + q * 0.4f, q, p)
            p.color = Gold.GOLD; c.drawCircle(x, y, 1.6f * d, p)
        }

        private fun stars(c: Canvas, x: Float, y: Float) {
            val cols = intArrayOf(Color.rgb(200, 80, 70), Gold.IVORY, Color.rgb(110, 140, 220))
            for (i in 0..2) { p.color = cols[i]; star(c, x + (i - 1) * 12f * d, y + (if (i == 1) -4f else 2f) * d, 4.5f * d) }
        }

        private fun star(c: Canvas, x: Float, y: Float, s: Float) {
            val path = Path()
            for (i in 0 until 10) {
                val a = Math.toRadians((i * 36 - 90).toDouble())
                val rr = if (i % 2 == 0) s else s * 0.45f
                val px = x + (Math.cos(a) * rr).toFloat(); val py = y + (Math.sin(a) * rr).toFloat()
                if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
            }
            path.close(); c.drawPath(path, p)
        }

        override fun setAlpha(alpha: Int) {}
        override fun setColorFilter(cf: ColorFilter?) {}
        @Suppress("DEPRECATION") override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
    }
}
