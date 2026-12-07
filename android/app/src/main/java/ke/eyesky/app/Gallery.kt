package ke.eyesky.app

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

class GalleryItem(val title: String, val tagline: String, val blurb: String, val facts: List<Pair<String, String>>)

private val GALLERY = listOf(
    GalleryItem(
        "International Space Station", "Orbiting laboratory · about 400 km up",
        "The largest structure humans have ever built in space, a research laboratory crewed without a break since November 2000. " +
            "It circles Earth about every 92 minutes, so its crew see around 16 sunrises a day.",
        listOf(
            "First module launched" to "Zarya, 20 November 1998",
            "First crew arrived" to "2 November 2000",
            "Orbit" to "about 400 km above Earth",
            "Speed" to "about 7.66 km/s (27,600 km/h)",
            "Time for one orbit" to "about 92 minutes",
            "Length" to "about 109 m, roughly a football field",
            "Mass" to "over 400 tonnes",
            "Partners" to "NASA, Roscosmos, ESA, JAXA and CSA",
            "In the sky" to "at its best it outshines every star and even Venus"
        )
    ),
    GalleryItem(
        "Hubble Space Telescope", "Orbiting observatory · about 540 km up",
        "Launched in 1990, Hubble sees the universe above the blurring of Earth's air. Its pictures of nebulae, galaxies and " +
            "the deep universe changed how we see the cosmos, and it has been repaired by astronauts five times.",
        listOf(
            "Launched" to "24 April 1990, Space Shuttle Discovery",
            "Orbit" to "about 540 km above Earth, one lap in about 95 minutes",
            "Main mirror" to "2.4 m across",
            "Length" to "13.2 m",
            "Mass" to "about 11 tonnes",
            "Servicing missions" to "five, from 1993 to 2009",
            "Named after" to "astronomer Edwin Hubble"
        )
    ),
    GalleryItem(
        "TDRS relay satellite", "NASA's data relay · 35,786 km up",
        "The Tracking and Data Relay Satellite system passes data between spacecraft such as the Space Station and Hubble and " +
            "the ground. Each one sits in geostationary orbit, so it hangs over the same spot on the equator.",
        listOf(
            "Orbit" to "35,786 km above the equator (geostationary)",
            "First launched" to "1983, TDRS-1 on Space Shuttle Challenger",
            "Job" to "relays data and voice between spacecraft and ground stations"
        )
    ),
    GalleryItem(
        "Terra Earth-observing satellite", "NASA climate and land satellite · 705 km up",
        "Terra, Latin for Earth, was the flagship of NASA's Earth Observing System. Five instruments watch the land, oceans, " +
            "clouds and air, and its picture of Earth has been unbroken for over two decades.",
        listOf(
            "Launched" to "18 December 1999",
            "Orbit" to "about 705 km, sun-synchronous (crosses the equator at about 10:30 am)",
            "Instruments" to "ASTER, CERES, MISR, MODIS and MOPITT"
        )
    ),
    GalleryItem(
        "GOES weather satellite", "Weather watcher · 35,786 km up",
        "GOES satellites hover over one longitude and watch the weather without a break. The newer GOES-R series images " +
            "the Western Hemisphere every few minutes and tracks lightning from space.",
        listOf(
            "Orbit" to "35,786 km above the equator (geostationary)",
            "GOES-R series" to "first launched in November 2016",
            "Run by" to "NOAA, with NASA building and launching them"
        )
    ),
    GalleryItem(
        "CubeSat", "Tiny satellite · 10 cm cube",
        "A CubeSat is a satellite built from standard 10 cm cubes called units. Cheap enough for universities and " +
            "start-ups, they have opened space to thousands of small missions.",
        listOf(
            "Size of one unit (1U)" to "10 cm cube, up to about 1.33 kg",
            "Standard created" to "1999, by Cal Poly and Stanford",
            "First launched" to "2003",
            "Often delivered by" to "rocket rideshares or released from the Space Station"
        )
    )
)

fun galleryFacts(title: String): Facts? {
    val g = GALLERY.firstOrNull { it.title == title } ?: return null
    return Facts(g.blurb + "  Model: NASA 3D Resources.", g.facts)
}

@Composable
fun GalleryScreen(onBack: () -> Unit) {
    var viewing by remember { mutableStateOf<ObjectTarget?>(null) }
    BackHandler(onBack = onBack)
    val gold = MaterialTheme.colorScheme.primary
    val dim = MaterialTheme.colorScheme.onSurfaceVariant
    val v = viewing
    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().systemBarsPadding().padding(16.dp)) {
            TextButton(onClick = onBack) { Text("‹ Back", color = MaterialTheme.colorScheme.onBackground) }
            Text("Spacecraft gallery", style = MaterialTheme.typography.headlineMedium, color = gold)
            Text(
                "Real NASA 3D models. Open one and spin it with your finger. Whether or not it is overhead tonight.",
                style = MaterialTheme.typography.bodyMedium, color = dim
            )
            Spacer(Modifier.height(12.dp))
            LazyColumn {
                items(GALLERY) { g ->
                    Column(
                        Modifier.fillMaxWidth()
                            .clickable { viewing = ObjectTarget("gal:" + g.title, g.title, g.tagline) }
                            .padding(vertical = 12.dp)
                    ) {
                        Text(g.title, style = MaterialTheme.typography.titleMedium, color = gold)
                        Text(g.tagline, style = MaterialTheme.typography.bodySmall, color = dim)
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f))
                }
            }
        }
        if (v != null) ObjectScreen(v, onClose = { viewing = null })
    }
}
