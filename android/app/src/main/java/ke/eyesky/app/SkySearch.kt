package ke.eyesky.app

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.math.roundToInt

/** One search result. ra/dec are set for fixed objects; moving bodies are found by bodyName. */
class SkyHit(
    val title: String, val subtitle: String, val kind: String,
    val ra: Double?, val dec: Double?, val bodyName: String?, val isSat: Boolean = false
)

private val PLANET_NAMES = listOf("Sun", "Moon", "Mercury", "Venus", "Mars", "Jupiter", "Saturn", "Uranus", "Neptune")

private fun norm(s: String) = s.lowercase().replace(" ", "").replace("-", "").replace("'", "")

/** Things worth showing before the user types anything. */
private val SUGGESTED = listOf("M42", "M31", "M45", "M8", "M13", "M104", "NGC 3372", "NGC 5139", "LMC", "SMC", "Milky Way core", "Coalsack")

fun searchSky(q: String, stars: List<SkyStar>, bodies: Bodies, deep: List<DeepSky>): List<SkyHit> {
    val out = ArrayList<SkyHit>()
    val n = norm(q)
    fun dsoHit(d: DeepSky) = SkyHit(
        d.title,
        d.typeName + (if (d.id != d.title) " · " + d.id else "") + (if (d.con.isNotEmpty()) " · " + d.con else "") +
            (if (d.mag < 90f) " · mag " + d.mag else ""),
        "dso:" + d.id, d.ra, d.dec, null
    )
    if (n.isEmpty()) {
        for (id in SUGGESTED) deep.firstOrNull { it.id == id }?.let { out.add(dsoHit(it)) }
        for (p in listOf("Jupiter", "Saturn", "Mars", "Venus")) {
            out.add(SkyHit(p, "Planet", p.lowercase(), null, null, p))
        }
        return out
    }
    for (p in PLANET_NAMES) {
        if (norm(p).contains(n)) out.add(SkyHit(p, if (p == "Sun" || p == "Moon") "Our " + p else "Planet", p.lowercase(), null, null, p))
    }
    if (norm("International Space Station ISS").contains(n) || n == "iss") {
        out.add(SkyHit("International Space Station", "Space station · moves fast", "iss", null, null, "ISS", true))
    }
    var sats = 0
    for (s in bodies.sats) {
        if (sats >= 8) break
        if (norm(s.name).contains(n)) {
            out.add(SkyHit(s.name, "Satellite · above your horizon now", "sat:" + s.name, null, null, s.name, true))
            sats++
        }
    }
    // deep-sky: exact id first, then starts-with, then contains
    val dso = deep.filter {
        norm(it.id) == n || norm(it.ngc) == n || norm(it.name).contains(n) || norm(it.id).startsWith(n) || norm(it.ngc).startsWith(n)
    }.sortedWith(compareBy({ if (norm(it.id) == n || norm(it.ngc) == n) 0 else if (norm(it.title).startsWith(n)) 1 else 2 }, { it.mag }))
    for (d in dso.take(25)) out.add(dsoHit(d))
    var ns = 0
    for (s in stars) {
        if (ns >= 15) break
        val byName = s.name.isNotEmpty() && norm(s.name).contains(n)
        val byHr = n.startsWith("hr") && n.removePrefix("hr") == s.hr.toString()
        if (byName || byHr) {
            out.add(
                SkyHit(
                    if (s.name.isNotEmpty()) s.name else "HR " + s.hr,
                    "Star" + (if (s.constellation.isNotEmpty()) " · " + s.constellation else "") + " · mag " + s.mag,
                    "star:" + s.hr, s.ra, s.dec, null
                )
            )
            ns++
        }
    }
    return out.take(40)
}

// ------------------------------------------------------------------ where to stand

class Site(val name: String, val lat: Double, val lon: Double)

class TravelPlan(val name: String, val lat: Double, val lon: Double, val objAlt: Double, val sunAlt: Double)

object SkyTravel {
    val DARK_SITES = listOf(
        Site("Atacama Desert, Chile", -24.63, -70.40),
        Site("Mauna Kea, Hawaii", 19.82, -155.47),
        Site("La Palma, Canary Islands", 28.76, -17.89),
        Site("NamibRand, Namibia", -24.97, 16.00),
        Site("Sutherland, South Africa", -32.38, 20.81),
        Site("Uluru, Australia", -25.34, 131.04),
        Site("Aoraki Mackenzie, New Zealand", -43.99, 170.46),
        Site("Western Australian outback", -26.50, 118.00),
        Site("Mojave Desert, USA", 35.00, -115.50),
        Site("Cherry Springs, Pennsylvania", 41.66, -77.82),
        Site("Jasper, Canada", 52.87, -118.08),
        Site("Uyuni salt flat, Bolivia", -20.46, -66.82),
        Site("Patagonia, Argentina", -50.30, -72.30),
        Site("Sahara, Algeria", 25.50, 3.00),
        Site("Wadi Rum, Jordan", 29.57, 35.42),
        Site("Ladakh, India", 32.78, 78.96),
        Site("Gobi Desert, Mongolia", 43.50, 104.50),
        Site("Lapland, Finland", 68.40, 23.60),
        Site("Nanyuki, Kenya", 0.02, 37.07),
        Site("Highlands of Iceland", 64.70, -18.50)
    )

    private fun plan(name: String, la: Double, lo: Double, ra: Double, dec: Double, now: Long, sunRa: Double, sunDec: Double): TravelPlan {
        val o = altAzOf(ra, dec, la, lo, now).alt
        val s = altAzOf(sunRa, sunDec, la, lo, now).alt
        return TravelPlan(name, la, lo, o, s)
    }

    /**
     * Where to stand to see an object right now. Prefers famous dark-sky sites where the Sun is well below
     * the horizon and the object is high; falls back to any spot on Earth, and always offers the spot directly beneath it.
     */
    fun plansFor(ra: Double, dec: Double, now: Long, needDark: Boolean): List<TravelPlan> {
        val sun = sunRaDec(now)
        val out = ArrayList<TravelPlan>()
        val sites = DARK_SITES.map { plan(it.name, it.lat, it.lon, ra, dec, now, sun[0], sun[1]) }
        val good = sites.filter { it.objAlt >= 25.0 && (!needDark || it.sunAlt <= -12.0) }.sortedByDescending { it.objAlt }
        out.addAll(good.take(3))
        if (out.isEmpty()) {
            // scan the whole globe for the best dark spot
            var best: TravelPlan? = null
            var la = -60.0
            while (la <= 70.0) {
                var lo = -180.0
                while (lo < 180.0) {
                    val p = plan("", la, lo, ra, dec, now, sun[0], sun[1])
                    val ok = !needDark || p.sunAlt <= -12.0
                    if (ok && (best == null || p.objAlt > best.objAlt)) best = p
                    lo += 10.0
                }
                la += 10.0
            }
            best?.let {
                out.add(TravelPlan("Open sky near " + coordText(it.lat, it.lon), it.lat, it.lon, it.objAlt, it.sunAlt))
            }
        }
        // directly beneath the object (it passes through the zenith there)
        var lon = ra - gmstDeg(now)
        lon = ((lon + 540.0) % 360.0) - 180.0
        val z = plan("", dec, lon, ra, dec, now, sun[0], sun[1])
        out.add(TravelPlan("Straight beneath it (" + coordText(dec, lon) + ")", dec, lon, z.objAlt, z.sunAlt))
        return out
    }

    fun coordText(la: Double, lo: Double): String =
        String.format("%.0f°%s %.0f°%s", abs(la), if (la >= 0) "N" else "S", abs(lo), if (lo >= 0) "E" else "W")
}

/** A target plus the places we can offer to view it from. */
class TravelOffer(val target: SkyTarget, val plans: List<TravelPlan>)

// ------------------------------------------------------------------ dialogs

@Composable
fun SkySearchDialog(
    premium: Boolean, stars: List<SkyStar>, bodies: Bodies, deep: List<DeepSky>,
    onDismiss: () -> Unit, onPick: (SkyHit) -> Unit
) {
    if (!premium) {
        AlertDialog(
            onDismissRequest = onDismiss,
            title = { Text("Premium: search the whole sky") },
            text = {
                Text(
                    "Premium lets you search any star, planet, nebula, galaxy or cluster, lock the pointer onto it, " +
                        "and if it is hidden from where you are, jump to a spot on Earth where you can see it tonight. " +
                        "In-app upgrades are coming soon."
                )
            },
            confirmButton = { TextButton(onClick = onDismiss) { Text("OK") } }
        )
        return
    }
    var q by remember { mutableStateOf("") }
    val hits = remember(q, stars, bodies, deep) { searchSky(q, stars, bodies, deep) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Search the sky") },
        text = {
            Column {
                OutlinedTextField(
                    value = q, onValueChange = { q = it },
                    label = { Text("Orion Nebula, M31, Vega, Jupiter...") },
                    singleLine = true, modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                if (q.isBlank()) {
                    Text("Popular", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.secondary)
                } else if (hits.isEmpty()) {
                    Text("Nothing found. Try a name (Vega), a catalogue number (M42, NGC 3372) or a planet.", style = MaterialTheme.typography.bodySmall)
                }
                LazyColumn(Modifier.heightIn(max = 320.dp)) {
                    items(hits) { h ->
                        Column(Modifier.fillMaxWidth().clickable { onPick(h) }.padding(vertical = 8.dp)) {
                            Text(h.title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                            Text(h.subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f))
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } }
    )
}

@Composable
fun TravelDialog(
    offer: TravelOffer, onGo: (TravelPlan) -> Unit, onDismiss: () -> Unit,
    waitText: String? = null, onWait: () -> Unit = {}
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(offer.target.title + " is below your horizon") },
        text = {
            Column {
                Text(
                    "You cannot see it from where you are right now. Pick a place on Earth and the sky will switch to that view; " +
                        "turn your phone to find it and the pointer will lock on.",
                    style = MaterialTheme.typography.bodyMedium
                )
                Spacer(Modifier.height(8.dp))
                for (p in offer.plans) {
                    TextButton(onClick = { onGo(p) }, modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.fillMaxWidth()) {
                            Text(p.name, color = MaterialTheme.colorScheme.primary)
                            Text(
                                "rises to " + p.objAlt.roundToInt() + "° · " +
                                    (if (p.sunAlt <= -12.0) "dark sky" else if (p.sunAlt <= -6.0) "twilight" else if (p.sunAlt <= 0.0) "dusk or dawn" else "daytime there"),
                                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
                if (waitText != null) {
                    HorizontalDivider()
                    TextButton(onClick = onWait, modifier = Modifier.fillMaxWidth()) {
                        Text(waitText, color = MaterialTheme.colorScheme.primary)
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
