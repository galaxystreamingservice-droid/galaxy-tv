package com.galaxymedia.tvsetup

import android.app.Activity
import android.app.AlertDialog
import android.app.Dialog
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.view.Window
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView

/**
 * The one message card for the app: smoked black glass, thick gold line, small gold caps label, serif text, optional QR code,
 * gold buttons. High contrast keeps the plain system pop-up. Buttons: first one is the main choice.
 */
object GoldDialog {
    fun show(a: Activity, label: String, title: String, message: String, qrUrl: String? = null, buttons: List<Pair<String, () -> Unit>>) {
        val prefs = Prefs(a)
        if (!Gold.on(prefs)) {
            val b = AlertDialog.Builder(a).setTitle(title).setMessage(if (qrUrl != null) "$message\n\n$qrUrl" else message)
            buttons.getOrNull(0)?.let { (n, f) -> b.setPositiveButton(n) { _, _ -> f() } }
            buttons.getOrNull(1)?.let { (n, f) -> b.setNegativeButton(n) { _, _ -> f() } }
            b.show(); return
        }
        fun dp(v: Int) = (v * a.resources.displayMetrics.density).toInt()
        val dlg = Dialog(a)
        dlg.requestWindowFeature(Window.FEATURE_NO_TITLE)
        val panel = LinearLayout(a).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(34), dp(28), dp(34), dp(26))
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE; cornerRadius = dp(16).toFloat()
                setColor(Color.parseColor("#F00B0907")); setStroke(dp(2), Gold.GOLD)
            }
        }
        val body = LinearLayout(a).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        val text = LinearLayout(a).apply { orientation = LinearLayout.VERTICAL }
        text.addView(TextView(a).apply { this.text = label; textSize = 12f; setTextColor(Gold.GOLD); typeface = Gold.caps(a); isAllCaps = true; letterSpacing = 0.2f })
        text.addView(TextView(a).apply { this.text = title; textSize = 30f; setTextColor(Gold.IVORY); typeface = Gold.serif(a); setPadding(0, dp(4), 0, dp(10)) })
        text.addView(TextView(a).apply { this.text = message; textSize = 19f * prefs.textScale; setTextColor(Gold.MUTED); typeface = Gold.serif(a); setLineSpacing(0f, 1.1f) })
        body.addView(text, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        if (qrUrl != null) {
            val bmp = HelpVideos.qr(qrUrl, dp(200))
            if (bmp != null) body.addView(ImageView(a).apply { setImageBitmap(bmp); setBackgroundColor(Color.WHITE); setPadding(dp(8), dp(8), dp(8), dp(8)) },
                LinearLayout.LayoutParams(dp(216), dp(216)).apply { marginStart = dp(30) })
        }
        panel.addView(body)
        val row = LinearLayout(a).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.END; setPadding(0, dp(22), 0, 0) }
        var first: View? = null
        buttons.forEach { (name, act) ->
            val b = TextView(a).apply {
                this.text = name; gravity = Gravity.CENTER; textSize = 13f; typeface = Gold.caps(a); isAllCaps = true; letterSpacing = 0.12f
                setPadding(dp(24), dp(10), dp(24), dp(10)); isFocusable = true; isClickable = true
                background = Gold.button(prefs, ::dp, Gold.GOLD, Color.BLACK, Color.WHITE, false)
                setTextColor(Gold.buttonText(prefs, false))
                setOnFocusChangeListener { v, has -> v.background = Gold.button(prefs, ::dp, Gold.GOLD, Color.BLACK, Color.WHITE, has); (v as TextView).setTextColor(Gold.buttonText(prefs, has)) }
                setOnClickListener { dlg.dismiss(); act() }
            }
            if (first == null) first = b
            row.addView(b, LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { marginStart = dp(12) })
        }
        panel.addView(row)
        dlg.setContentView(panel)
        dlg.window?.apply {
            setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
            setDimAmount(0.7f)
            addFlags(android.view.WindowManager.LayoutParams.FLAG_DIM_BEHIND)
            setLayout(dp(if (qrUrl != null) 860 else 700), android.view.WindowManager.LayoutParams.WRAP_CONTENT)
        }
        dlg.show()
        first?.requestFocus()
    }
}
