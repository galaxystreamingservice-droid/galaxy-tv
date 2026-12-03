package com.galaxymedia.tvsetup

import android.app.Activity
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import org.json.JSONObject

/**
 * Tips & tricks: one card per video, each with a QR code to scan with a phone camera.
 * The list comes from the "_tips" block of the codes file, so videos can be added without a new build:
 * "_tips": {"intro": "...", "items": [{"title": "Setup", "note": "From a fresh Fire TV to your apps", "url": "https://youtu.be/..."}]}
 */
class TipsActivity : Activity() {

    private lateinit var prefs: Prefs
    private var accent = Color.parseColor("#22D3EE")
    private var bg = Color.parseColor("#060A16")
    private var card = Color.parseColor("#141B3A")
    private var textColor = Color.parseColor("#EAF6FF")
    private var muted = Color.parseColor("#9FB8C8")
    private lateinit var list: LinearLayout
    private lateinit var intro: TextView

    private val defaults = listOf(
        "Galaxy Media basics" to "Home screen, the menu, settings and updates",
        "Keep it running" to "Maintenance, resetting an app, quick fixes",
        "Live TV with Galaxy 2.0" to "WorldVPN, live TV, sports search, multi-screen",
        "TiviMate and movies" to "TiviMate, then Galaxy Theater"
    )

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()
    private val FIX_IT = "Something not working?"

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        prefs = Prefs(this)
        accent = Themes.accentColor(prefs.accent)
        if (Gold.on(prefs)) { bg = Gold.BG; card = Color.parseColor("#0B0907"); textColor = Gold.IVORY; muted = Gold.MUTED; accent = Gold.GOLD }
        val body = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(56), dp(32), dp(56), dp(32))
        }
        body.addView(TextView(this).apply {
            text = "Help and how-to videos"; textSize = 32f * prefs.textScale; setTextColor(textColor); if (Gold.on(prefs)) typeface = Gold.serif(this@TipsActivity) else setTypeface(null, Typeface.BOLD)
        })
        intro = TextView(this).apply {
            text = "Loading…"; textSize = 18f * prefs.textScale; setTextColor(muted); setPadding(0, dp(6), 0, dp(16))
            if (Gold.on(prefs)) { typeface = Gold.serif(this@TipsActivity); textSize = 20f * prefs.textScale }
        }
        body.addView(intro)
        list = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        body.addView(list)
        val scroll = ScrollView(this).apply { isVerticalScrollBarEnabled = false; addView(body) }
        val root = FrameLayout(this).apply { setBackgroundColor(bg); if (Gold.on(prefs)) background = Gold.bg(prefs, bg); addView(scroll) }
        setContentView(root)
        Thread {
            val r = SetupCodes.tips()
            runOnUiThread { show(r.data, r.reachable) }
        }.start()
    }

    private fun show(data: JSONObject?, reachable: Boolean) {
        val items = mutableListOf<Triple<String, String, String>>()
        val arr = data?.optJSONArray("items")
        if (arr != null) for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            items += Triple(o.optString("title"), o.optString("note"), o.optString("url"))
        }
        if (items.isEmpty()) defaults.forEach { items += Triple(it.first, it.second, "") }
        intro.text = when {
            !reachable -> "No internet right now. Check the Wi-Fi, then open Tips again."
            data?.optString("intro").isNullOrBlank() -> "Point your phone's camera at a code to watch that video on your phone."
            else -> data!!.optString("intro")
        }
        list.removeAllViews()
        val premium = Gold.on(prefs)
        if (intent.getStringExtra("highlight") == "maintenance") {
            // From the Maintenance chip: this is the one video for today
            val vid = data?.optJSONObject("help")?.optString("maintenance").orEmpty().takeIf { it.startsWith("http") }
                ?: items.firstOrNull { it.first.contains("maintenance", true) && it.third.startsWith("http") }?.third
            list.addView(maintenanceCard(vid), LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(18) })
        }
        if (premium) list.addView(fixBar(), LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(16) })
        else items.add(0, Triple(FIX_IT, "Step-by-step fixes, with videos", ""))
        val perRow = if (premium) 4 else 3
        items.chunked(perRow).forEach { row ->
            val line = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
            row.forEach { (title, note, url) ->
                val v = tile(title, note, url)
                if (title == FIX_IT) v.setOnClickListener { startActivity(android.content.Intent(this, HelpActivity::class.java)) }
                line.addView(v, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                    marginEnd = dp(16); bottomMargin = dp(16)
                })
            }
            repeat(perRow - row.size) { line.addView(View(this), LinearLayout.LayoutParams(0, 1, 1f)) }
            list.addView(line)
        }
        list.addView(phoneSection(data?.optJSONObject("phone")), LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(10) })
        if (premium) list.getChildAt(0)?.requestFocus()
        else (list.getChildAt(0) as? LinearLayout)?.getChildAt(0)?.requestFocus()
    }

    /**
     * "Get the apps on your phone": QR codes for iPhone and Android. Links come from the codes file:
     * "_tips": {"phone": {"iphone": [{"name","note","url"}], "android": [{"name","note","url"}]}}. A blank link shows "Link coming soon".
     */
    private fun phoneSection(ph: JSONObject?): View {
        fun apps(key: String, defaults: List<Triple<String, String, String>>): List<Triple<String, String, String>> {
            val arr = ph?.optJSONArray(key) ?: return defaults
            val out = mutableListOf<Triple<String, String, String>>()
            for (i in 0 until arr.length()) { val o = arr.optJSONObject(i) ?: continue; out += Triple(o.optString("name"), o.optString("note"), o.optString("url")) }
            return if (out.isEmpty()) defaults else out
        }
        val iphone = apps("iphone", listOf(
            Triple("WorldVPN", "VPN for iPhone and iPad", "https://apps.apple.com/us/app/worldvpn-fast-vpn-services/id1598393107"),
            Triple("WireGuard", "Backup, if the VPN app will not log in", "https://apps.apple.com/us/app/wireguard/id1441195209")))
        val android = apps("android", listOf(
            Triple("WorldVPN", "VPN for Android", "https://play.google.com/store/apps/details?id=io.world.vpn"),
            Triple("IPTV Smarters Player", "Live TV on your phone", ""),
            Triple("XC Player", "Live TV on your phone", ""),
            Triple("Galaxy Theater", "Movies and shows", "")))
        val gp = Gold.on(prefs)
        val hi = if (gp) Gold.GOLD else accent
        val serif = if (gp) Gold.serif(this) else null
        val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        col.addView(TextView(this).apply {
            text = "On your phone"; textSize = 12f; setTextColor(hi); isAllCaps = true; letterSpacing = 0.2f
            if (gp) typeface = Gold.caps(this@TipsActivity)
        })
        col.addView(TextView(this).apply {
            text = "Get the apps on your phone"; textSize = 28f * prefs.textScale; setTextColor(textColor); setPadding(0, dp(4), 0, dp(4))
            if (serif != null) typeface = serif else setTypeface(null, Typeface.BOLD)
        })
        col.addView(TextView(this).apply {
            text = "Point your phone's camera at a code to open that app's download page."
            textSize = 18f * prefs.textScale; setTextColor(muted); setPadding(0, 0, 0, dp(12)); if (serif != null) typeface = serif
        })
        listOf("iPhone" to iphone, "Android" to android).forEach { (group, items) ->
            col.addView(TextView(this).apply {
                text = group; textSize = 13f; setTextColor(hi); isAllCaps = true; letterSpacing = 0.16f; setPadding(0, dp(8), 0, dp(8))
                if (gp) typeface = Gold.caps(this@TipsActivity)
            })
            items.chunked(4).forEach { rowItems ->
                val line = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
                rowItems.forEach { (name, note, url) ->
                    line.addView(phoneTile(name, note, url, serif), LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(16); bottomMargin = dp(16) })
                }
                repeat(4 - rowItems.size) { line.addView(View(this), LinearLayout.LayoutParams(0, 1, 1f)) }
                col.addView(line)
            }
        }
        return col
    }

    private fun phoneTile(name: String, note: String, url: String, serif: Typeface?): View {
        val t = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(14), dp(14), dp(14), dp(14))
            isFocusable = true
            background = box(false)
            setOnFocusChangeListener { v, has -> v.background = box(has) }
        }
        val side = dp(132)
        val bmp = if (url.startsWith("http")) qr(url, side) else null
        if (bmp != null) t.addView(ImageView(this).apply {
            setImageBitmap(bmp); setBackgroundColor(Color.WHITE); setPadding(dp(5), dp(5), dp(5), dp(5))
        }, LinearLayout.LayoutParams(side, side))
        else t.addView(TextView(this).apply {
            text = "Link coming soon"; textSize = 15f * prefs.textScale; setTextColor(muted); gravity = Gravity.CENTER; if (serif != null) typeface = serif
        }, LinearLayout.LayoutParams(side, side))
        t.addView(TextView(this).apply {
            text = name; textSize = 20f * prefs.textScale; setTextColor(textColor); gravity = Gravity.CENTER; setPadding(0, dp(10), 0, 0)
            if (serif != null) typeface = serif else setTypeface(null, Typeface.BOLD)
        })
        if (note.isNotBlank()) t.addView(TextView(this).apply {
            text = note; textSize = 15f * prefs.textScale; setTextColor(muted); gravity = Gravity.CENTER; maxLines = 2; if (serif != null) typeface = serif
        })
        return t
    }

    /** The highlighted card when you arrive from "Maintenance due": the video code and the button that starts it. */
    private fun maintenanceCard(videoUrl: String?): View {
        val gp = Gold.on(prefs)
        val hi = if (gp) Gold.GOLD_HI else accent
        val serif = if (gp) Gold.serif(this) else null
        val panel = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(26), dp(20), dp(26), dp(20))
            background = GradientDrawable().apply {
                cornerRadius = dp(14).toFloat(); setColor(if (gp) Color.parseColor("#0B0907") else card)
                setStroke(dp(3), hi)
            }
        }
        val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        col.addView(TextView(this).apply {
            text = "This is the one for you today"; textSize = 12f; setTextColor(hi); isAllCaps = true; letterSpacing = 0.2f
            if (gp) typeface = Gold.caps(this@TipsActivity)
        })
        col.addView(TextView(this).apply {
            text = "Monthly maintenance"; textSize = 30f * prefs.textScale; setTextColor(textColor); setPadding(0, dp(4), 0, dp(6))
            if (serif != null) typeface = serif else setTypeface(null, Typeface.BOLD)
        })
        col.addView(TextView(this).apply {
            text = "A one-minute refresh that keeps your stick smooth. Scan the code to watch how it is done, then start it below. You don't have to, but your stick will thank you."
            textSize = 19f * prefs.textScale; setTextColor(muted); if (serif != null) typeface = serif
        })
        val go = TextView(this).apply {
            text = "Start guided maintenance"; gravity = Gravity.CENTER; textSize = 13f; isAllCaps = true; letterSpacing = 0.1f
            if (gp) typeface = Gold.caps(this@TipsActivity)
            setPadding(dp(24), dp(10), dp(24), dp(10)); isFocusable = true; isClickable = true
            background = Gold.button(prefs, ::dp, accent, card, Color.WHITE, false)
            setTextColor(Gold.buttonText(prefs, false))
            setOnFocusChangeListener { v, has -> v.background = Gold.button(prefs, ::dp, accent, card, Color.WHITE, has); (v as TextView).setTextColor(Gold.buttonText(prefs, has)) }
            setOnClickListener { startActivity(android.content.Intent(this@TipsActivity, CleanupActivity::class.java)) }
        }
        col.addView(go, LinearLayout.LayoutParams(-2, -2).apply { topMargin = dp(16) })
        panel.addView(col, LinearLayout.LayoutParams(0, -2, 1f))
        val qrBmp = if (videoUrl != null) qr(videoUrl, dp(170)) else null
        if (qrBmp != null) panel.addView(ImageView(this).apply {
            setImageBitmap(qrBmp); setBackgroundColor(Color.WHITE); setPadding(dp(6), dp(6), dp(6), dp(6))
        }, LinearLayout.LayoutParams(dp(182), dp(182)).apply { marginStart = dp(26) })
        else panel.addView(TextView(this).apply {
            text = "Video coming soon"; textSize = 17f; setTextColor(muted); gravity = Gravity.CENTER; if (serif != null) typeface = serif
        }, LinearLayout.LayoutParams(dp(182), dp(120)).apply { marginStart = dp(26) })
        return panel
    }

    /** Gold look: "Something not working?" is one wide bar on top, so the videos fit on one row. */
    private fun fixBar(): View {
        val serif = Gold.serif(this)
        val bar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(22), dp(14), dp(22), dp(14))
            isFocusable = true
            isClickable = true
            background = box(false)
            setOnFocusChangeListener { v, has -> v.background = box(has) }
            setOnClickListener { startActivity(android.content.Intent(this@TipsActivity, HelpActivity::class.java)) }
        }
        bar.addView(TextView(this).apply { text = FIX_IT; textSize = 22f * prefs.textScale; setTextColor(textColor); typeface = serif })
        bar.addView(TextView(this).apply { text = "Step-by-step fixes, with videos"; textSize = 17f * prefs.textScale; setTextColor(muted); typeface = serif; setPadding(dp(18), 0, 0, 0) }, LinearLayout.LayoutParams(0, -2, 1f))
        bar.addView(TextView(this).apply { text = "Press OK"; textSize = 13f; setTextColor(Gold.GOLD); typeface = Gold.caps(this@TipsActivity); isAllCaps = true; letterSpacing = 0.16f })
        return bar
    }

    private fun tile(title: String, note: String, url: String): View {
        val t = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(16), dp(16), dp(16), dp(16))
            isFocusable = true
            background = box(false)
            setOnFocusChangeListener { v, has -> v.background = box(has) }
        }
        if (title == FIX_IT) {
            t.addView(TextView(this).apply {
                text = if (Gold.on(prefs)) "Press OK" else "🛠\nPress OK"; textSize = 26f * prefs.textScale; setTextColor(accent); gravity = Gravity.CENTER
            }, LinearLayout.LayoutParams(dp(162), dp(162)))
        } else if (url.isNotBlank()) {
            val qr = qr(url, dp(150))
            val side = if (Gold.on(prefs)) dp(150) else dp(162)
            if (qr != null) t.addView(ImageView(this).apply {
                setImageBitmap(qr); setBackgroundColor(Color.WHITE); setPadding(dp(6), dp(6), dp(6), dp(6))
            }, LinearLayout.LayoutParams(side, side))
        } else {
            t.addView(TextView(this).apply {
                text = "Video coming soon"; textSize = 15f * prefs.textScale; setTextColor(muted); gravity = Gravity.CENTER
            }, LinearLayout.LayoutParams(dp(162), dp(162)))
        }
        t.addView(TextView(this).apply {
            text = title; textSize = 20f * prefs.textScale; setTextColor(textColor); if (Gold.on(prefs)) typeface = Gold.serif(this@TipsActivity) else setTypeface(null, Typeface.BOLD)
            gravity = Gravity.CENTER; setPadding(0, dp(10), 0, 0)
            if (Gold.on(prefs)) textSize = 21f * prefs.textScale
        })
        if (note.isNotBlank()) t.addView(TextView(this).apply {
            text = note; textSize = 15f * prefs.textScale; setTextColor(muted); gravity = Gravity.CENTER
            if (Gold.on(prefs)) { typeface = Gold.serif(this@TipsActivity); textSize = 16f * prefs.textScale; maxLines = 3 }
        })
        return t
    }

    private fun box(focused: Boolean) = GradientDrawable().apply {
        cornerRadius = dp(if (Gold.on(prefs)) 10 else 16).toFloat()
        setColor(card)
        setStroke(dp(if (focused) (if (Gold.on(prefs)) 3 else 4) else (if (Gold.on(prefs)) 2 else 1)), if (focused) (if (Gold.on(prefs)) Gold.GOLD_HI else accent) else (if (Gold.on(prefs)) ((Gold.GOLD and 0x00FFFFFF) or 0xB3000000.toInt()) else Color.parseColor("#2A3560")))
    }

    private fun qr(content: String, size: Int): Bitmap? = try {
        val m = QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, size, size, mapOf(EncodeHintType.MARGIN to 1))
        val px = IntArray(size * size) { i -> if (m.get(i % size, i / size)) Color.BLACK else Color.WHITE }
        Bitmap.createBitmap(px, size, size, Bitmap.Config.RGB_565)
    } catch (e: Exception) { null }
}
