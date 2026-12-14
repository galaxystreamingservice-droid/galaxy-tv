package com.galaxymedia.tvsetup

import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Locale

/**
 * Deals (v0.14.22). Nothing shows unless the owner fills in "_deal" in the shared codes file (later also from the
 * Telegram message board): {"id", "chip", "title", "text", "url", "until": "yyyy-MM-dd"}.
 * A deal ends on its "until" day (end of that day), otherwise 14 days after this stick first saw it.
 */
object Deals {

    fun active(prefs: Prefs): JSONObject? {
        val raw = prefs.dealRaw
        val o = try { if (raw.isEmpty()) null else JSONObject(raw) } catch (e: Exception) { null } ?: return null
        val title = o.optString("title").trim()
        val text = o.optString("text").trim()
        if (title.isEmpty() && text.isEmpty()) return null
        val id = o.optString("id").ifEmpty { (title + text).hashCode().toString() }
        val now = System.currentTimeMillis()
        if (prefs.dealId != id) { prefs.dealId = id; prefs.dealSeenAt = now }
        val endsAt = untilDay(o)?.let { it + 24L * 3600 * 1000 } ?: (prefs.dealSeenAt + 14L * 24 * 3600 * 1000)
        return if (now > endsAt) null else o
    }

    /** "Ends December 31." or "" when there is no end date. */
    fun endsLine(o: JSONObject): String =
        untilDay(o)?.let { "Ends " + SimpleDateFormat("MMMM d", Locale.US).format(java.util.Date(it)) + "." } ?: ""

    private fun untilDay(o: JSONObject): Long? {
        val until = o.optString("until").trim()
        if (until.isEmpty()) return null
        return try { SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(until)?.time } catch (e: Exception) { null }
    }
}
