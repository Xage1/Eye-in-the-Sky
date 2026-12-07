package ke.eyesky.app

private val ISS_WORD = Regex("\\bISS\\b")
private val HST_WORD = Regex("\\bHST\\b")

/**
 * Which NASA model (assets/models/<name>.eym) is shown for a satellite, judged from its name.
 * Only the ISS and Hubble are the real craft; every other satellite gets a representative model of its kind.
 */
fun satModelFor(title: String): String {
    val t = title.uppercase()
    fun has(vararg k: String) = k.any { t.contains(it) }
    return when {
        ISS_WORD.containsMatchIn(t) || has("ZARYA", "INTERNATIONAL SPACE STATION") -> "iss"
        HST_WORD.containsMatchIn(t) || has("HUBBLE") -> "hubble"
        has("TDRS") -> "tdrs"
        has("CUBESAT", "CUBE", "FLOCK", "LEMUR", "DOVE", "SWARM") -> "cubesat"
        has("TERRA", "AQUA", "LANDSAT", "SUOMI", "NOAA", "SENTINEL", "WORLDVIEW", "PLEIADES", "RESURS", "KANOPUS", "CARTOSAT", "RESOURCESAT") -> "eosat"
        else -> "goes"   // big three-axis satellite with a solar array: a fair stand-in for the many comsats
    }
}

fun satBodySpec(title: String): BodySpec {
    val m = satModelFor(title)
    return BodySpec(if (m == "iss") "iss" else "sat:$m", null, 0f, 7f, 25f, null, kind = 5f)
}
