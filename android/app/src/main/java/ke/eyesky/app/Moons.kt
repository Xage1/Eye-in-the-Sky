package ke.eyesky.app

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

/** Screen position (pixels, inside the 3D view) of one moon, written by the renderer. */
class MoonLabel(val name: String, val x: Float, val y: Float, val visible: Boolean)

private const val EARTH_MOON_RADIUS_KM = 1737.4
private val US = java.util.Locale.US

private fun cap(s: String) = s.replaceFirstChar { it.uppercase() }
private fun fmt0(v: Double) = String.format(US, "%,.0f", v)

/** Tappable name tags that follow the moons in the 3D view. */
@Composable
fun MoonChips(renderer: SphereRenderer, onTap: (String) -> Unit) {
    var labels by remember { mutableStateOf<List<MoonLabel>>(emptyList()) }
    LaunchedEffect(renderer) {
        while (true) {
            labels = renderer.moonLabels
            delay(40)
        }
    }
    val dens = LocalDensity.current.density
    Box(Modifier.fillMaxSize()) {
        for (l in labels) {
            if (!l.visible) continue
            Text(
                l.name,
                color = Color.White,
                style = MaterialTheme.typography.labelSmall,
                modifier = Modifier
                    .offset { IntOffset((l.x + 6f * dens).roundToInt(), (l.y - 9f * dens).roundToInt()) }
                    .background(Color(0x99000000), RoundedCornerShape(8.dp))
                    .clickable { onTap(l.name) }
                    .padding(horizontal = 7.dp, vertical = 4.dp)
            )
        }
    }
}

@Composable
private fun MSection(title: String, color: Color) {
    Spacer(Modifier.height(6.dp))
    Text(title.uppercase(), style = MaterialTheme.typography.labelLarge, color = color)
    Spacer(Modifier.height(4.dp))
}

@Composable
private fun MRow(label: String, value: String, labelColor: Color, valueColor: Color) {
    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
        Text(label, color = labelColor, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(0.4f))
        Text(value, color = valueColor, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(0.6f))
    }
}

/** Live list of a planet's moons: where each one is on its orbit right now. */
@Composable
fun MoonList(planet: String, cyan: Color, ink: Color, dim: Color, line: Color, onOpen: (String) -> Unit) {
    var now by remember { mutableStateOf(System.currentTimeMillis()) }
    LaunchedEffect(planet) {
        while (true) {
            now = System.currentTimeMillis()
            delay(1000)
        }
    }
    val pr = MoonOrbits.planetRadiusKm[planet.lowercase()] ?: return
    val pos = MoonOrbits.positions(planet, now).sortedBy { it.trueDistKm }
    Spacer(Modifier.height(16.dp))
    MSection("Moons  (tap one for its card)", cyan)
    Text(
        "Positions are live. Orbit sizes are squeezed in the 3D view so the whole system fits; directions and timing are real.",
        color = dim, style = MaterialTheme.typography.bodySmall
    )
    for (p in pos) {
        HorizontalDivider(color = line.copy(alpha = 0.4f))
        Row(Modifier.fillMaxWidth().clickable { onOpen(p.def.name) }.padding(vertical = 10.dp)) {
            Text(p.def.name + "  ›", color = ink, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(0.4f))
            Text(
                p.phaseDeg.roundToInt().toString() + "° round its orbit  ·  " + fmt0(p.trueDistKm) + " km  (" +
                    String.format(US, "%.1f", p.trueDistKm / pr) + " radii)",
                color = dim, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(0.6f)
            )
        }
    }
}

/** The body of a moon's card: discovery story, then size and orbit numbers. */
@Composable
fun MoonCardBody(name: String, cyan: Color, ink: Color, dim: Color, line: Color) {
    val def = MoonOrbits.moons.firstOrNull { it.name == name } ?: return
    val info = MoonInfos.all[name]
    val pr = MoonOrbits.planetRadiusKm[def.planet] ?: 1.0

    if (info != null) {
        Spacer(Modifier.height(16.dp))
        MSection("Discovery", cyan)
        for ((k, v) in listOf("Discovered" to info.discovered, "Discovered by" to info.discoverer, "Named after" to info.nameOrigin)) {
            HorizontalDivider(color = line.copy(alpha = 0.4f))
            MRow(k, v, dim, ink)
        }
        Spacer(Modifier.height(10.dp))
        Text(info.story, style = MaterialTheme.typography.bodyMedium, color = ink)
    }

    Spacer(Modifier.height(16.dp))
    MSection("Size and orbit", cyan)
    val days = def.periodDays
    val period = if (days < 2.0) String.format(US, "%.2f days (%.1f hours)", days, days * 24.0) else String.format(US, "%.2f days", days)
    val shape = when {
        def.e < 0.01 -> "nearly circular"
        def.e < 0.05 -> "slightly oval"
        else -> "noticeably oval"
    }
    val rows = ArrayList<Pair<String, String>>()
    rows.add("Moon of" to cap(def.planet))
    rows.add("Mean radius" to fmt0(def.radiusKm) + " km  (" + String.format(US, "%.2f", def.radiusKm / EARTH_MOON_RADIUS_KM) + " × Earth's Moon)")
    rows.add("Diameter" to fmt0(def.radiusKm * 2.0) + " km")
    rows.add("Average distance" to fmt0(def.aKm) + " km  (" + String.format(US, "%.1f", def.aKm / pr) + " " + cap(def.planet) + " radii)")
    rows.add("Orbital period" to period)
    rows.add("Direction" to if (def.iDeg > 90.0) "Retrograde: against the planet's spin" else "Prograde: with the planet's spin")
    rows.add("Orbit shape" to shape + " (e = " + String.format(US, "%.3f", def.e) + ")")
    if (def.note.isNotEmpty()) rows.add("In brief" to def.note)
    if (info != null) rows.addAll(info.extra)
    rows.add("Orbit data" to "NASA/JPL mean orbital elements")
    for ((k, v) in rows) {
        HorizontalDivider(color = line.copy(alpha = 0.4f))
        MRow(k, v, dim, ink)
    }
}

/** One-line "Right now" text for a moon's card. */
fun moonDetailText(name: String): String {
    val def = MoonOrbits.moons.firstOrNull { it.name == name } ?: return "A moon"
    return "Moon of " + cap(def.planet) + "  ·  orbits every " + String.format(US, "%.2f", def.periodDays) +
        " days  ·  " + fmt0(def.aKm) + " km from the planet"
}

/** 3D spec for a moon: uses assets/textures/moons/<name>.jpg when present, otherwise a procedural tinted globe. */
fun moonBodySpec(ctx: Context, name: String): BodySpec {
    val file = name.lowercase() + ".jpg"
    val has = try { ctx.assets.list("textures/moons")?.contains(file) == true } catch (e: Exception) { false }
    return BodySpec("m:$name", if (has) "moons/$file" else null, 0f, 5f, 90f, null, kind = if (has) 0f else 7f)
}

fun moonColorRgb(name: String): FloatArray {
    val def = MoonOrbits.moons.firstOrNull { it.name == name } ?: return floatArrayOf(0.7f, 0.7f, 0.72f)
    val c = def.color
    fun ch(s: Int) = (((c shr s) and 255) / 255f * 1.3f).coerceIn(0f, 1f)
    return floatArrayOf(ch(16), ch(8), ch(0))
}
