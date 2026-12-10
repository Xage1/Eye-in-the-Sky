package ke.eyesky.app

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

private const val HOUR = 3600000L
private const val DAY = 24 * HOUR

/** "Sat 12 Dec 21:30" on the phone's clock. */
fun timeLabel(ms: Long): String = SimpleDateFormat("EEE d MMM yyyy HH:mm", Locale.getDefault()).format(Date(ms))

fun offsetLabel(offsetMs: Long): String {
    if (offsetMs == 0L) return "now"
    val a = abs(offsetMs)
    val d = a / DAY
    val h = (a % DAY) / HOUR
    val sign = if (offsetMs < 0) "-" else "+"
    return if (d >= 60) sign + (d / 30) + " months"
    else if (d > 0) sign + d + " d" + (if (h > 0) " " + h + " h" else "")
    else sign + h + " h"
}

/**
 * The first dark moment (Sun below -12 degrees) in the next 400 days when the object is high in the sky,
 * nudged to the highest point of that night. Falls back to the best dark moment of the year if it never gets that high.
 */
fun bestTime(ra: Double, dec: Double, lat: Double, lon: Double, fromMs: Long): Long? {
    val step = HOUR / 2
    var t = fromMs
    val end = fromMs + 400 * DAY
    var fallbackAlt = -90.0
    var fallbackT = -1L
    while (t < end) {
        if (sunAltitude(lat, lon, t) < -12.0) {
            val alt = altAzOf(ra, dec, lat, lon, t).alt
            if (alt > fallbackAlt) { fallbackAlt = alt; fallbackT = t }
            if (alt >= 35.0) {
                var bestT = t
                var bestA = alt
                var u = t
                val stop = t + 12 * HOUR
                while (u < stop) {
                    if (sunAltitude(lat, lon, u) < -12.0) {
                        val a = altAzOf(ra, dec, lat, lon, u).alt
                        if (a > bestA) { bestA = a; bestT = u }
                    }
                    u += step
                }
                return bestT
            }
        }
        t += step
    }
    return if (fallbackAlt >= 15.0) fallbackT else null
}

/** Text for the "wait for it" button of the travel offer, or null if the object never gets up in a dark sky from here. */
fun waitLabel(tg: SkyTarget, lat: Double?, lon: Double?, nowMs: Long): String? {
    val ra = tg.ra
    val dec = tg.dec
    if (ra == null || dec == null || lat == null || lon == null) return null
    val t = bestTime(ra, dec, lat, lon, nowMs) ?: return null
    return "Or wait: " + timeLabel(t)
}

@Composable
fun TimeDialog(
    offsetMs: Long, target: SkyTarget?, lat: Double?, lon: Double?,
    onSet: (Long) -> Unit, onDismiss: () -> Unit
) {
    val now = System.currentTimeMillis()
    val cur = now + offsetMs
    val month = 30 * DAY
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Time travel") },
        text = {
            Column {
                Text("Sky time: " + timeLabel(cur) + "  (" + offsetLabel(offsetMs) + ")", style = MaterialTheme.typography.bodyMedium)
                Spacer(Modifier.height(4.dp))
                Text(
                    "Stars, constellations, deep-sky objects and the Milky Way follow the time you pick. " +
                        "Planets, the Sun, the Moon and satellites are hidden while you travel because they come live from the server.",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(8.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    TextButton(onClick = { onSet(offsetMs - month) }) { Text("-1 month") }
                    TextButton(onClick = { onSet(offsetMs - DAY) }) { Text("-1 day") }
                    TextButton(onClick = { onSet(offsetMs - HOUR) }) { Text("-1 hour") }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    TextButton(onClick = { onSet(offsetMs + HOUR) }) { Text("+1 hour") }
                    TextButton(onClick = { onSet(offsetMs + DAY) }) { Text("+1 day") }
                    TextButton(onClick = { onSet(offsetMs + month) }) { Text("+1 month") }
                }
                TextButton(onClick = {
                    // the next 21:00 local solar time at this longitude
                    val lo = lon ?: 0.0
                    var t = (now / DAY) * DAY + ((21.0 - lo / 15.0) * HOUR).toLong()
                    while (t < now) t += DAY
                    while (t - DAY > now) t -= DAY
                    onSet(t - now)
                }, modifier = Modifier.fillMaxWidth()) { Text("Tonight at 9 pm there") }
                val ra = target?.ra
                val dec = target?.dec
                if (ra != null && dec != null && lat != null && lon != null) {
                    TextButton(onClick = {
                        val t = bestTime(ra, dec, lat, lon, now)
                        if (t != null) onSet(t - now)
                    }, modifier = Modifier.fillMaxWidth()) { Text("Best time to see " + (target?.title ?: "the target")) }
                }
                TextButton(onClick = { onSet(0L) }, modifier = Modifier.fillMaxWidth()) { Text("Back to now") }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } }
    )
}
