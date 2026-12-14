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
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

/**
 * The one message card for the app: smoked black glass, gold line, small caps label, serif text, optional QR code,
 * gold buttons. Since v0.14.22 the edges and the label color follow the current theme (CardTrim).
 * Also used for typing boxes (extra = an EditText), lists (pick) and tick lists (multi), so every pop-up looks the same.
 * High contrast keeps the plain system pop-up. Buttons: the first one is the main choice.
 */
object GoldDialog {

    private const val MATCH = LinearLayout.LayoutParams.MATCH_PARENT
    private const val WRAP = LinearLayout.LayoutParams.WRAP_CONTENT

    fun show(
        a: Activity, label: String, title: String, message: String, qrUrl: String? = null,
        buttons: List<Pair<String, () -> Unit>>, extra: View? = null, cancelable: Boolean = true,
        onDismiss: (() -> Unit)? = null
    ): Dialog {
        val prefs = Prefs(a)
        if (!Gold.on(prefs)) {
            val b = AlertDialog.Builder(a).setTitle(title).setCancelable(cancelable)
            if (message.isNotEmpty() || qrUrl != null) b.setMessage(if (qrUrl != null) "$message\n\n$qrUrl" else message)
            if (extra != null) b.setView(extra)
            plainButtons(b, buttons)
            if (onDismiss != null) b.setOnDismissListener { onDismiss() }
            return b.show()
        }
        var focus: View? = null
        if (extra is EditText) { styleInput(a, prefs, extra); focus = extra }
        return build(a, prefs, label, title, message, qrUrl, extra, buttons, cancelable, onDismiss, focus)
    }

    /** A list to choose one from. The current choice (if any) gets a tick and starts selected. */
    fun pick(
        a: Activity, label: String, title: String, items: List<String>, selected: Int = -1,
        buttons: List<Pair<String, () -> Unit>> = listOf("Cancel" to {}), onPick: (Int) -> Unit
    ): Dialog {
        val prefs = Prefs(a)
        if (!Gold.on(prefs)) {
            val b = AlertDialog.Builder(a).setTitle(title)
            val arr = items.toTypedArray()
            if (selected >= 0) b.setSingleChoiceItems(arr, selected) { d, w -> d.dismiss(); onPick(w) }
            else b.setItems(arr) { _, w -> onPick(w) }
            plainButtons(b, buttons)
            return b.show()
        }
        val holder = arrayOfNulls<Dialog>(1)
        val rows = items.mapIndexed { i, name ->
            row(a, prefs, (if (i == selected) "✓  " else "") + name) { holder[0]?.dismiss(); onPick(i) }
        }
        val dlg = build(a, prefs, label, title, "", null, scroller(a, rows), buttons, true, null, rows.getOrNull(selected.coerceAtLeast(0)))
        holder[0] = dlg
        return dlg
    }

    /** A tick list (several can be on). Ticks change the array as they are pressed; Save runs onSave. */
    fun multi(
        a: Activity, label: String, title: String, items: List<String>, checked: BooleanArray,
        saveLabel: String = "Save", onSave: () -> Unit
    ): Dialog {
        val prefs = Prefs(a)
        if (!Gold.on(prefs)) {
            return AlertDialog.Builder(a).setTitle(title)
                .setMultiChoiceItems(items.toTypedArray(), checked) { _, i, on -> checked[i] = on }
                .setPositiveButton(saveLabel) { _, _ -> onSave() }
                .setNegativeButton("Cancel", null)
                .show()
        }
        fun text(i: Int) = (if (checked[i]) "✓  " else "○  ") + items[i]
        val rows = ArrayList<TextView>()
        items.forEachIndexed { i, _ ->
            val tv = row(a, prefs, text(i)) {}
            tv.setOnClickListener { checked[i] = !checked[i]; tv.text = text(i) }
            rows += tv
        }
        return build(a, prefs, label, title, "", null, scroller(a, rows),
            listOf(saveLabel to onSave, "Cancel" to {}), true, null, rows.firstOrNull())
    }

    // ── pieces ──

    private fun plainButtons(b: AlertDialog.Builder, buttons: List<Pair<String, () -> Unit>>) {
        buttons.getOrNull(0)?.let { (n, f) -> b.setPositiveButton(n) { _, _ -> f() } }
        buttons.getOrNull(1)?.let { (n, f) -> b.setNegativeButton(n) { _, _ -> f() } }
        buttons.getOrNull(2)?.let { (n, f) -> b.setNeutralButton(n) { _, _ -> f() } }
    }

    private fun dp(a: Activity, v: Int) = (v * a.resources.displayMetrics.density).toInt()

    private fun styleInput(a: Activity, prefs: Prefs, e: EditText) {
        e.setTextColor(Gold.IVORY)
        e.setHintTextColor(Gold.MUTED)
        e.textSize = 22f * prefs.textScale
        e.typeface = Gold.serif(a)
        e.setPadding(dp(a, 18), dp(a, 12), dp(a, 18), dp(a, 12))
        fun bg(has: Boolean) = GradientDrawable().apply {
            cornerRadius = dp(a, 10).toFloat()
            setColor(Color.parseColor("#1A150C"))
            setStroke(dp(a, if (has) 3 else 2), if (has) Gold.GOLD_HI else Gold.GOLD)
        }
        e.background = bg(false)
        e.setOnFocusChangeListener { v, has -> v.background = bg(has) }
    }

    private fun row(a: Activity, prefs: Prefs, text: String, onClick: () -> Unit): TextView {
        fun d(v: Int) = dp(a, v)
        return TextView(a).apply {
            this.text = text; textSize = 20f * prefs.textScale; typeface = Gold.serif(a)
            setPadding(d(20), d(10), d(20), d(10)); isFocusable = true; isClickable = true
            background = Gold.button(prefs, ::d, Gold.GOLD, Color.BLACK, Color.WHITE, false)
            setTextColor(Gold.buttonText(prefs, false))
            setOnFocusChangeListener { v, has -> v.background = Gold.button(prefs, ::d, Gold.GOLD, Color.BLACK, Color.WHITE, has); (v as TextView).setTextColor(Gold.buttonText(prefs, has)) }
            setOnClickListener { onClick() }
        }
    }

    private fun scroller(a: Activity, rows: List<View>): View {
        val box = LinearLayout(a).apply { orientation = LinearLayout.VERTICAL }
        rows.forEach { box.addView(it, LinearLayout.LayoutParams(MATCH, WRAP).apply { bottomMargin = dp(a, 6) }) }
        val maxH = (a.resources.displayMetrics.heightPixels * 0.52f).toInt()
        val h = minOf(rows.size * dp(a, 58), maxH)
        return ScrollView(a).apply {
            isVerticalScrollBarEnabled = false
            addView(box)
            layoutParams = LinearLayout.LayoutParams(MATCH, h)
        }
    }

    private fun build(
        a: Activity, prefs: Prefs, label: String, title: String, message: String, qrUrl: String?, middle: View?,
        buttons: List<Pair<String, () -> Unit>>, cancelable: Boolean, onDismiss: (() -> Unit)?, focusFirst: View?
    ): Dialog {
        fun d(v: Int) = dp(a, v)
        val theme = CardTrim.theme(a)
        val dlg = Dialog(a)
        dlg.requestWindowFeature(Window.FEATURE_NO_TITLE)
        dlg.setCancelable(cancelable)
        val panel = LinearLayout(a).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(d(38), d(32), d(38), d(28))
            background = CardTrim.background(a, theme, Color.parseColor("#F00B0907"), d(16).toFloat(), d(2).toFloat())
        }
        val body = LinearLayout(a).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        val text = LinearLayout(a).apply { orientation = LinearLayout.VERTICAL }
        text.addView(TextView(a).apply { this.text = label; textSize = 12f; setTextColor(CardTrim.accent(theme)); typeface = Gold.caps(a); isAllCaps = true; letterSpacing = 0.2f })
        text.addView(TextView(a).apply { this.text = title; textSize = 30f; setTextColor(Gold.IVORY); typeface = Gold.serif(a); setPadding(0, d(4), 0, d(10)) })
        if (message.isNotEmpty())
            text.addView(TextView(a).apply { this.text = message; textSize = 19f * prefs.textScale; setTextColor(Gold.MUTED); typeface = Gold.serif(a); setLineSpacing(0f, 1.1f) })
        body.addView(text, LinearLayout.LayoutParams(0, WRAP, 1f))
        if (qrUrl != null) {
            val bmp = HelpVideos.qr(qrUrl, d(200))
            if (bmp != null) body.addView(ImageView(a).apply { setImageBitmap(bmp); setBackgroundColor(Color.WHITE); setPadding(d(8), d(8), d(8), d(8)) },
                LinearLayout.LayoutParams(d(216), d(216)).apply { marginStart = d(30) })
        }
        panel.addView(body)
        if (middle != null) {
            val lp = (middle.layoutParams as? LinearLayout.LayoutParams) ?: LinearLayout.LayoutParams(MATCH, WRAP)
            lp.topMargin = d(14)
            panel.addView(middle, lp)
        }
        var first: View? = null
        if (buttons.isNotEmpty()) {
            val row = LinearLayout(a).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.END; setPadding(0, d(22), 0, 0) }
            buttons.forEach { (name, act) ->
                val b = TextView(a).apply {
                    this.text = name; gravity = Gravity.CENTER; textSize = 13f; typeface = Gold.caps(a); isAllCaps = true; letterSpacing = 0.12f
                    setPadding(d(24), d(10), d(24), d(10)); isFocusable = true; isClickable = true
                    background = Gold.button(prefs, ::d, Gold.GOLD, Color.BLACK, Color.WHITE, false)
                    setTextColor(Gold.buttonText(prefs, false))
                    setOnFocusChangeListener { v, has -> v.background = Gold.button(prefs, ::d, Gold.GOLD, Color.BLACK, Color.WHITE, has); (v as TextView).setTextColor(Gold.buttonText(prefs, has)) }
                    setOnClickListener { dlg.dismiss(); act() }
                }
                if (first == null) first = b
                row.addView(b, LinearLayout.LayoutParams(WRAP, WRAP).apply { marginStart = d(12) })
            }
            panel.addView(row)
        }
        dlg.setContentView(panel)
        if (onDismiss != null) dlg.setOnDismissListener { onDismiss() }
        dlg.window?.apply {
            setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
            setDimAmount(0.7f)
            addFlags(android.view.WindowManager.LayoutParams.FLAG_DIM_BEHIND)
            setLayout(d(if (qrUrl != null) 860 else 720), android.view.WindowManager.LayoutParams.WRAP_CONTENT)
        }
        dlg.show()
        (focusFirst ?: first)?.requestFocus()
        return dlg
    }
}
