package com.galaxymedia.tvsetup

import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.util.Base64
import android.view.Gravity
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import org.json.JSONObject

/**
 * Renew screen: payment QR codes and a short "message me" note. Everything shown here (the pictures, the
 * handle, the wording) comes from the secret codes file, so none of it is stored in the public app.
 */
class PayActivity : AppCompatActivity() {

    private lateinit var prefs: Prefs
    private lateinit var body: LinearLayout
    private var accent = Color.parseColor("#22D3EE")

    private fun dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        prefs = Prefs(this)
        accent = if (Gold.on(prefs)) Gold.GOLD else Themes.accentColor(prefs.accent)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = Gold.bg(prefs, Color.parseColor("#050816"))
            setPadding(dp(56), dp(if (Gold.on(prefs)) 14 else 24), dp(56), dp(14))
        }
        body = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        root.addView(ScrollView(this).apply { addView(body) }, LinearLayout.LayoutParams(-1, 0, 1f))
        val buttons = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        val done = button("Done") { finish() }
        buttons.addView(done, LinearLayout.LayoutParams(dp(200), dp(48)))
        buttons.addView(button("Paid? Set the next reminder") { ReminderPicker.show(this, prefs, true) { } },
            LinearLayout.LayoutParams(-2, dp(48)).apply { marginStart = dp(14) })
        root.addView(buttons, LinearLayout.LayoutParams(-2, -2).apply { topMargin = dp(8) })
        setContentView(root)
        done.requestFocus()

        say("Renew your VPN", "Loading…")
        PaymentLoader.load(this, prefs,
            onData = { render(it) },
            onFail = { reachable ->
                if (reachable) say("Renew your VPN", "The payment details aren't set up yet. Please contact the owner.")
                else say("Renew your VPN", "Couldn't reach the internet. Check Wi-Fi and try again.")
            })
    }

    private fun button(label: String, onClick: () -> Unit) = TextView(this).apply {
        text = label
        textSize = 20f
        Gold.capsButton(prefs, context, this)
        gravity = Gravity.CENTER
        setTextColor(Gold.buttonText(prefs, false))
        setPadding(dp(18), 0, dp(18), 0)
        isFocusable = true
        isClickable = true
        background = btnBg(false)
        setOnFocusChangeListener { v, has ->
            v.background = btnBg(has)
            (v as TextView).setTextColor(Gold.buttonText(prefs, has))
        }
        setOnClickListener { onClick() }
    }

    private fun btnBg(focused: Boolean) = Gold.button(prefs, ::dp, accent, Color.parseColor("#14203D"), Color.parseColor("#2A3A63"), focused)

    private fun say(title: String, message: String) {
        body.removeAllViews()
        body.addView(TextView(this).apply {
            text = title; textSize = 30f; Gold.title(prefs, context, this)
        })
        body.addView(TextView(this).apply {
            text = message; textSize = 20f; setTextColor(Gold.body(prefs, Color.parseColor("#9FB3C8"))); setPadding(0, dp(12), 0, 0)
            if (Gold.on(prefs)) { typeface = Gold.serif(context); textSize = 22f }
        })
    }

    private fun render(p: JSONObject) {
        body.removeAllViews()

        // Title, with this stick's name on the right so they can quote it
        val head = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        head.addView(TextView(this).apply {
            text = p.optString("title", "Renew your VPN")
            textSize = 30f; Gold.title(prefs, context, this)
            if (Gold.on(prefs)) textSize = 28f
        }, LinearLayout.LayoutParams(0, -2, 1f))
        val who = prefs.userName
        if (who.isNotBlank()) head.addView(TextView(this).apply {
            text = "This stick: $who"; textSize = 18f; setTextColor(accent)
            if (Gold.on(prefs)) { typeface = Gold.caps(context); textSize = 13f; isAllCaps = true; letterSpacing = 0.14f }
        })
        body.addView(head)

        // The instruction comes first, so it is never cut off
        val note = p.optString("text")
        if (note.isNotBlank()) body.addView(TextView(this).apply {
            text = note
            textSize = 19f
            setTextColor(if (Gold.on(prefs)) Gold.IVORY else Color.WHITE)
            if (Gold.on(prefs)) { typeface = Gold.serif(context); textSize = 19f }
            setPadding(0, dp(6), 0, dp(if (Gold.on(prefs)) 12 else 8))
        })

        // v0.14.22: the current deal (only when the owner posted one)
        val deal = Deals.active(prefs)
        if (deal != null) body.addView(TextView(this).apply {
            text = listOf(deal.optString("title").trim().ifEmpty { "Special offer" }, deal.optString("text").trim(), Deals.endsLine(deal))
                .filter { it.isNotEmpty() }.joinToString("  ·  ")
            textSize = 18f; setTextColor(if (Gold.on(prefs)) Gold.GOLD_HI else Color.parseColor("#FFE08A"))
            if (Gold.on(prefs)) typeface = Gold.serif(context)
            setPadding(dp(16), dp(10), dp(16), dp(10))
            background = GradientDrawable().apply {
                cornerRadius = dp(10).toFloat(); setColor(Color.parseColor("#1A150C"))
                setStroke(dp(2), if (Gold.on(prefs)) Gold.GOLD_HI else accent)
            }
        }, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(12) })

        // v0.14.22: two big codes, "See prices" and "Pay now" (one page with Apple Pay, Cash App, card and Zelle).
        // Set "prices" and "payPage" links in "_payment". When "payPage" is set, the separate method codes are not shown.
        val prices = p.optString("prices").trim().takeIf { it.startsWith("http") }
        val payPage = p.optString("payPage").trim().takeIf { it.startsWith("http") }
        if (prices != null || payPage != null) {
            val big = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; isBaselineAligned = false }
            if (prices != null) big.addView(linkCard("See prices", "Every plan and what it costs", prices),
                LinearLayout.LayoutParams(0, -2, 1f).apply { setMargins(dp(5), 0, dp(5), 0) })
            if (payPage != null) big.addView(linkCard("Pay now", "Apple Pay, Cash App, card or Zelle, all on one page", payPage),
                LinearLayout.LayoutParams(0, -2, 1f).apply { setMargins(dp(5), 0, dp(5), 0) })
            body.addView(big)
            if (payPage != null) return
        }

        val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; setPadding(0, dp(2), 0, dp(4)); isBaselineAligned = false }
        val shown = ArrayList<JSONObject>()
        val all = p.optJSONArray("methods")
        if (all != null) for (i in 0 until all.length()) {
            val m = all.optJSONObject(i) ?: continue
            if (!m.optString("label").contains("telegram", ignoreCase = true)) shown += m   // Telegram lives on the Contact screen
        }
        val n = shown.size
        val qrDp = if (Gold.on(prefs)) (if (n >= 4) 120 else if (n == 3) 140 else 190) else if (n >= 4) 150 else if (n == 3) 180 else 210
        for (m in shown) {
            val card = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER_HORIZONTAL
                setPadding(dp(8), dp(8), dp(8), dp(8))
                background = GradientDrawable().apply {
                    cornerRadius = dp(14).toFloat()
                    if (Gold.on(prefs)) { setColor(Color.parseColor("#0B0907")); setStroke(dp(2), (Gold.GOLD and 0x00FFFFFF) or 0xB3000000.toInt()) }
                    else { setColor(Color.parseColor("#0E1830")); setStroke(dp(1), Color.parseColor("#2A3A63")) }
                }
            }
            card.addView(TextView(this).apply {
                text = m.optString("label"); textSize = 20f; Gold.title(prefs, context, this)
                if (Gold.on(prefs)) textSize = 22f
                gravity = Gravity.CENTER
            })
            // How-to line ABOVE the code. Zelle gets a default, because scanning its code with the phone
            // camera opens the Zelle app instead of the person's bank. "steps" in the codes file overrides it.
            val isZelle = m.optString("label").contains("zelle", ignoreCase = true)
            val customSteps = m.optString("steps")
            val steps = customSteps.ifBlank {
                if (isZelle) "Don't use your phone camera. Open your bank's app, go to Zelle, tap the QR code icon, then scan this code." else ""
            }
            if (steps.isNotBlank()) card.addView(TextView(this).apply {
                text = steps; textSize = 15f; setTextColor(if (Gold.on(prefs)) Gold.GOLD_HI else Color.parseColor("#FFE08A")); gravity = Gravity.CENTER
                if (Gold.on(prefs)) { typeface = Gold.serif(context); textSize = 16f } else setTypeface(null, Typeface.BOLD)
            }, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(4) })
            val qr = m.optString("qr")
            if (qr.isNotBlank()) {
                val bmp = try {
                    val bytes = Base64.decode(qr, Base64.DEFAULT)
                    BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                } catch (e: Exception) { null }
                if (bmp != null) card.addView(ImageView(this).apply {
                    setImageBitmap(bmp)
                    setBackgroundColor(Color.WHITE)
                    setPadding(dp(6), dp(6), dp(6), dp(6))
                    scaleType = ImageView.ScaleType.FIT_CENTER
                    adjustViewBounds = true
                }, LinearLayout.LayoutParams(dp(qrDp), dp(qrDp)).apply { topMargin = dp(6); bottomMargin = dp(6) })
            }
            // The old Zelle note ("scan with your camera...") contradicts the steps above, so it is dropped
            // when the default Zelle steps are shown.
            val note = if (isZelle && customSteps.isBlank()) "" else m.optString("note")
            if (note.isNotBlank()) card.addView(TextView(this).apply {
                text = note; textSize = 15f; setTextColor(Gold.body(prefs, Color.parseColor("#C9D6E8"))); gravity = Gravity.CENTER
                if (Gold.on(prefs)) { typeface = Gold.serif(context); textSize = 16f }
            })
            row.addView(card, LinearLayout.LayoutParams(0, -1, 1f).apply { setMargins(dp(5), 0, dp(5), 0) })
        }
        body.addView(row)
    }

    /** A big card with a QR code made from a link: scan with the phone camera to open it. */
    private fun linkCard(title: String, sub: String, url: String): LinearLayout {
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(12), dp(12), dp(12), dp(12))
            background = GradientDrawable().apply {
                cornerRadius = dp(14).toFloat()
                if (Gold.on(prefs)) { setColor(Color.parseColor("#0B0907")); setStroke(dp(2), (Gold.GOLD and 0x00FFFFFF) or 0xB3000000.toInt()) }
                else { setColor(Color.parseColor("#0E1830")); setStroke(dp(1), Color.parseColor("#2A3A63")) }
            }
        }
        card.addView(TextView(this).apply {
            text = title; textSize = 22f; Gold.title(prefs, context, this); gravity = Gravity.CENTER
        })
        card.addView(TextView(this).apply {
            text = sub; textSize = 16f; setTextColor(Gold.body(prefs, Color.parseColor("#C9D6E8"))); gravity = Gravity.CENTER
            if (Gold.on(prefs)) typeface = Gold.serif(context)
        })
        val side = dp(if (Gold.on(prefs)) 200 else 220)
        val bmp = HelpVideos.qr(url, side)
        if (bmp != null) card.addView(ImageView(this).apply {
            setImageBitmap(bmp); setBackgroundColor(Color.WHITE); setPadding(dp(6), dp(6), dp(6), dp(6))
        }, LinearLayout.LayoutParams(side, side).apply { topMargin = dp(8) })
        return card
    }
}
