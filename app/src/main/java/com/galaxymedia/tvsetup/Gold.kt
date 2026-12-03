package com.galaxymedia.tvsetup

import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable

/** The premium look shared by the smaller screens: black, champagne gold, ivory, Cardo. High contrast keeps the plain look. */
object Gold {
    val BG = Color.parseColor("#050403")
    val GOLD = Color.parseColor("#D6B87A")
    val GOLD_HI = Color.parseColor("#F0DAA8")
    val IVORY = Color.parseColor("#F4EEE2")
    val MUTED = Color.argb(170, 244, 238, 226)
    private val PANEL = Color.parseColor("#0B0907")
    private val PANEL_FOCUS = Color.parseColor("#1A150C")

    private var serifCache: Typeface? = null
    private var capsCache: Typeface? = null

    fun on(p: Prefs): Boolean = !p.highContrast

    fun serif(ctx: Context): Typeface = serifCache ?: load(ctx, "Cardo-Regular").also { serifCache = it }
    fun caps(ctx: Context): Typeface = capsCache ?: load(ctx, "Montserrat-Medium").also { capsCache = it }

    private fun load(ctx: Context, name: String): Typeface =
        try { Typeface.createFromAsset(ctx.assets, "fonts/$name.ttf") } catch (e: Exception) { Typeface.DEFAULT }

    fun page(p: Prefs, plain: Int): Int = if (on(p)) BG else plain

    /** Page background: premium gets the shared gold backdrop (warm glow and a few faint stars), plain keeps its colour. */
    fun bg(p: Prefs, plain: Int): android.graphics.drawable.Drawable =
        if (on(p)) Backdrop() else android.graphics.drawable.ColorDrawable(plain)

    class Backdrop : android.graphics.drawable.Drawable() {
        private val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG)
        private val stars = run {
            val r = java.util.Random(11L)
            List(48) { floatArrayOf(r.nextFloat(), r.nextFloat(), 0.5f + r.nextFloat() * 1.1f, 40f + r.nextFloat() * 90f) }
        }
        override fun draw(c: android.graphics.Canvas) {
            val w = bounds.width().toFloat(); val h = bounds.height().toFloat()
            if (w <= 0f || h <= 0f) return
            paint.shader = null; paint.color = BG; c.drawRect(bounds, paint)
            paint.shader = android.graphics.RadialGradient(w * 0.88f, h * 0.05f, w * 0.62f, intArrayOf(Color.argb(70, 214, 184, 122), Color.argb(0, 214, 184, 122)), null, android.graphics.Shader.TileMode.CLAMP)
            c.drawRect(bounds, paint)
            paint.shader = android.graphics.RadialGradient(w * 0.05f, h * 1.0f, w * 0.55f, intArrayOf(Color.argb(46, 200, 140, 70), Color.argb(0, 200, 140, 70)), null, android.graphics.Shader.TileMode.CLAMP)
            c.drawRect(bounds, paint)
            paint.shader = null
            for (s in stars) { paint.color = Color.argb(s[3].toInt(), 244, 238, 226); c.drawCircle(s[0] * w, s[1] * h, s[2] * h / 540f, paint) }
        }
        override fun setAlpha(alpha: Int) {}
        override fun setColorFilter(cf: android.graphics.ColorFilter?) {}
        @Suppress("DEPRECATION") override fun getOpacity(): Int = android.graphics.PixelFormat.OPAQUE
    }

    /** Button background: plain look keeps the accent fill; premium is a dark panel with a gold line, brighter when selected. */
    fun button(p: Prefs, dp: (Int) -> Int, accent: Int, plainFill: Int, plainLine: Int, focused: Boolean) = GradientDrawable().apply {
        cornerRadius = dp(12).toFloat()
        if (on(p)) {
            if (focused) { setColor(PANEL_FOCUS); setStroke(dp(3), GOLD_HI) }
            else { setColor(PANEL); setStroke(dp(2), (GOLD and 0x00FFFFFF) or 0x99000000.toInt()) }
        } else {
            if (focused) { setColor(accent); setStroke(dp(3), Color.WHITE) } else { setColor(plainFill); setStroke(dp(1), plainLine) }
        }
    }

    fun buttonText(p: Prefs, focused: Boolean): Int =
        if (on(p)) (if (focused) GOLD_HI else IVORY) else (if (focused) Color.BLACK else Color.WHITE)

    fun title(p: Prefs, ctx: Context, tv: android.widget.TextView) {
        if (on(p)) { tv.setTextColor(IVORY); tv.typeface = serif(ctx) }
        else { tv.setTextColor(Color.WHITE); tv.setTypeface(null, Typeface.BOLD) }
    }

    /** Premium buttons read like the card labels: small spaced capitals. */
    fun capsButton(p: Prefs, ctx: Context, tv: android.widget.TextView) {
        if (on(p)) { tv.typeface = caps(ctx); tv.isAllCaps = true; tv.letterSpacing = 0.08f; tv.textSize = 13f }
    }

    fun body(p: Prefs, plain: Int): Int = if (on(p)) MUTED else plain

    /** A gold-edged pill instead of the plain system toast. High contrast keeps the system toast. */
    fun toast(ctx: Context, msg: CharSequence, length: Int) {
        val p = Prefs(ctx)
        val t = android.widget.Toast.makeText(ctx, msg, length)
        if (on(p)) {
            val d = ctx.resources.displayMetrics.density
            val tv = android.widget.TextView(ctx).apply {
                text = msg
                textSize = 18f
                typeface = serif(ctx)
                setTextColor(IVORY)
                gravity = android.view.Gravity.CENTER
                setPadding((26 * d).toInt(), (12 * d).toInt(), (26 * d).toInt(), (12 * d).toInt())
                background = GradientDrawable().apply {
                    cornerRadius = 40 * d
                    setColor(Color.parseColor("#F00B0907"))
                    setStroke((1 * d).toInt(), GOLD)
                }
            }
            @Suppress("DEPRECATION")
            t.view = tv
        }
        t.show()
    }
}
