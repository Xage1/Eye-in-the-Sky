package ke.eyesky.app

/** Discovery history and facts for each moon. Orbit and size numbers come from MoonOrbits. */
class MoonInfo(
    val discovered: String,
    val discoverer: String,
    val nameOrigin: String,
    val story: String,
    val extra: List<Pair<String, String>> = emptyList()
)

object MoonInfos {
    private const val GAL = "Galileo saw them on 7 January 1610 as small 'stars' lined up beside Jupiter. Over the next nights " +
        "they moved, and he realised they were circling Jupiter. It was a blow to the idea that everything orbits Earth. " +
        "The German astronomer Simon Marius claimed to have seen them independently around the end of 1609, and in 1614 he " +
        "published the names we use today, a suggestion made by Johannes Kepler."

    val all: Map<String, MoonInfo> = mapOf(
        "Phobos" to MoonInfo(
            "18 August 1877", "Asaph Hall (U.S. Naval Observatory, Washington)",
            "Phobos is the Greek personification of fear, a son of Ares (Mars). The name was suggested by Henry Madan, a schoolmaster at Eton College.",
            "Hall found both Martian moons during a close opposition of Mars, after weeks of searching and almost giving up. " +
                "Phobos is so close to Mars that it rises in the west and sets in the east, twice a day. Its orbit is slowly shrinking, " +
                "and in tens of millions of years it will either crash into Mars or break up into a ring.",
            listOf("Tidally locked" to "yes", "Largest crater" to "Stickney, about 9 km wide")
        ),
        "Deimos" to MoonInfo(
            "12 August 1877", "Asaph Hall (U.S. Naval Observatory, Washington)",
            "Deimos is the Greek personification of dread, brother of Phobos.",
            "Hall spotted Deimos six days before Phobos. Seen from Mars it looks like a bright star, and it takes about 2.7 Martian days to cross the sky. " +
                "Its surface looks smoother than Phobos because loose dust has filled in many craters.",
            listOf("Tidally locked" to "yes")
        ),
        "Amalthea" to MoonInfo(
            "9 September 1892", "Edward Emerson Barnard (Lick Observatory, California)",
            "Amalthea was the nurse who fed the infant Zeus (Jupiter) with goat's milk in Greek myth. The name was only made official in 1975.",
            "Amalthea was the last moon in the solar system found by looking through an eyepiece, before photography took over. " +
                "It is a lumpy, reddish, potato-shaped moon orbiting inside Io's orbit, so close to Jupiter that it circles it in under 12 hours.",
            listOf("Shape" to "irregular, about 250 x 146 x 128 km")
        ),
        "Io" to MoonInfo(
            "7 January 1610", "Galileo Galilei (also claimed by Simon Marius)",
            "Io was a priestess of Hera whom Zeus loved and turned into a heifer to hide her from his wife.",
            GAL + " Io is squeezed and stretched by Jupiter's gravity and its neighbours, which heats the inside and powers hundreds of volcanoes.",
            listOf("Volcanoes" to "over 400 active, the most volcanic body known", "Resonance" to "Io, Europa and Ganymede orbit in a 1 : 2 : 4 pattern (Laplace resonance)")
        ),
        "Europa" to MoonInfo(
            "7 January 1610", "Galileo Galilei (also claimed by Simon Marius)",
            "Europa was a Phoenician princess carried off by Zeus in the form of a white bull.",
            GAL + " Beneath its cracked ice shell, Europa hides a global salty ocean with more water than all of Earth's oceans, which makes it a top target in the search for life.",
            listOf("Mission" to "NASA's Europa Clipper launched in October 2024 and is due to arrive in 2030", "Tidally locked" to "yes")
        ),
        "Ganymede" to MoonInfo(
            "7 January 1610", "Galileo Galilei (also claimed by Simon Marius)",
            "Ganymede was a Trojan prince taken to Olympus by Zeus to serve as cupbearer to the gods.",
            GAL + " Ganymede is the largest moon in the solar system, bigger than the planet Mercury, and the only moon known to have its own magnetic field.",
            listOf("Mission" to "ESA's JUICE probe launched in 2023 and is due to reach Jupiter in 2031", "Tidally locked" to "yes")
        ),
        "Callisto" to MoonInfo(
            "7 January 1610", "Galileo Galilei (also claimed by Simon Marius)",
            "Callisto was a nymph and follower of Artemis, changed into a bear in Greek myth.",
            GAL + " Callisto has one of the oldest, most heavily cratered surfaces we know, little changed for about four billion years. " +
                "It may hide a deep salty ocean.",
            listOf("Tidally locked" to "yes", "Biggest impact" to "Valhalla, a multi-ring basin about 3,800 km across")
        ),
        "Mimas" to MoonInfo(
            "17 September 1789", "William Herschel (Slough, England)",
            "Mimas was one of the giants (Titans) in Greek myth. John Herschel proposed the names of Saturn's moons in 1847.",
            "Herschel found Mimas with his huge 40-foot telescope. Its enormous Herschel crater, about a third of the moon's width, gives it a Death Star look. " +
                "Mimas also shapes Saturn's rings: its gravity helps keep the Cassini Division clear.",
            listOf("Largest crater" to "Herschel, about 130 km wide")
        ),
        "Enceladus" to MoonInfo(
            "28 August 1789", "William Herschel (Slough, England)",
            "Enceladus was a giant in Greek myth who battled Athena.",
            "For two centuries Enceladus looked like a bright, dull ball. Then in 2005 the Cassini spacecraft found geysers of water ice and vapour " +
                "shooting out of cracks near its south pole, the 'tiger stripes'. They come from a hidden ocean and feed Saturn's E ring.",
            listOf("Reflectivity" to "nearly 100%, the whitest body in the solar system", "Ocean" to "global, under an ice shell")
        ),
        "Tethys" to MoonInfo(
            "21 March 1684", "Giovanni Domenico Cassini (Paris Observatory)",
            "Tethys was a Titaness, wife of Oceanus.",
            "Cassini named his four Saturn moons 'Sidera Lodoicea' (Louis's stars) to flatter King Louis XIV. Tethys is almost pure water ice and has a giant canyon, " +
                "Ithaca Chasma, running most of the way round it. It shares its orbit with two tiny moons, Telesto and Calypso.",
            listOf("Largest crater" to "Odysseus, about 400 km wide", "Density" to "0.98 g/cm³, less than water")
        ),
        "Telesto" to MoonInfo(
            "1980", "Bradford Smith, Harold Reitsema, Stephen Larson and John Fountain",
            "Telesto was a sea nymph (an Oceanid) in Greek myth.",
            "Found from ground-based telescopes and later confirmed by Voyager 1. Telesto is a 'Trojan' moon: it shares Tethys's orbit, " +
                "staying about 60 degrees ahead of it, held in place by gravity at a stable point called L4.",
            listOf("Companion of" to "Tethys, 60° ahead")
        ),
        "Calypso" to MoonInfo(
            "1980", "Dan Pascu, P. Kenneth Seidelmann, William Baum and Douglas Currie",
            "Calypso is the nymph in Homer's Odyssey who kept Odysseus on her island for years.",
            "Calypso is Telesto's partner: another tiny 'Trojan' moon sharing Tethys's orbit, but trailing about 60 degrees behind it, at the stable point L5. " +
                "It is only about 20 km across and its shape is irregular.",
            listOf("Companion of" to "Tethys, 60° behind")
        ),
        "Dione" to MoonInfo(
            "30 March 1684", "Giovanni Domenico Cassini (Paris Observatory)",
            "Dione was a Titaness, in some myths the mother of Aphrodite.",
            "Dione's bright 'wispy' streaks seen by Voyager turned out to be huge ice cliffs. Cassini found hints of a subsurface ocean. " +
                "It has two small companions on its orbit, Helene ahead and Polydeuces.",
            listOf("Tidally locked" to "yes")
        ),
        "Helene" to MoonInfo(
            "1 March 1980", "Pierre Laques and Jean Lecacheux (Pic du Midi Observatory, France)",
            "Helene is Helen of Troy, the cause of the Trojan War.",
            "Helene shares Dione's orbit, riding about 60 degrees ahead of it at the stable point L4. Cassini images show a smooth surface where fine dust has settled.",
            listOf("Companion of" to "Dione, 60° ahead")
        ),
        "Rhea" to MoonInfo(
            "23 December 1672", "Giovanni Domenico Cassini (Paris Observatory)",
            "Rhea was a Titaness, mother of Zeus.",
            "Rhea is Saturn's second-largest moon and looks like a dirty snowball covered with craters. " +
                "A few Cassini observations hinted at a thin ring around it, but this was never confirmed.",
            listOf("Tidally locked" to "yes")
        ),
        "Titan" to MoonInfo(
            "25 March 1655", "Christiaan Huygens (The Hague)",
            "Huygens simply called it Saturn's moon. John Herschel named it Titan in 1847, after the Titans of Greek myth.",
            "Huygens found Titan with a homemade telescope. It is the second-largest moon in the solar system and the only one with a thick atmosphere, " +
                "mostly nitrogen, with clouds, rain and lakes of liquid methane and ethane. In 2005 the Huygens probe landed on it, the farthest landing ever made.",
            listOf("Atmosphere" to "pressure about 1.5 times Earth's at the surface", "Next mission" to "NASA's Dragonfly rotorcraft, planned to launch in 2028")
        ),
        "Hyperion" to MoonInfo(
            "16 September 1848", "William Cranch Bond and George Phillips Bond (Harvard), and independently William Lassell",
            "Hyperion was a Titan, father of the Sun god Helios.",
            "Hyperion looks like a giant sponge. It is irregular, porous and tumbles chaotically instead of spinning steadily, " +
                "so no one can predict which way it will face. It sits in a resonance with Titan.",
            listOf("Rotation" to "chaotic", "Size" to "about 360 x 266 x 205 km")
        ),
        "Iapetus" to MoonInfo(
            "25 October 1671", "Giovanni Domenico Cassini (Paris Observatory)",
            "Iapetus was a Titan, father of Prometheus and Atlas.",
            "Cassini noticed that Iapetus could only be seen on one side of Saturn, and he worked out that one half is dark and the other bright. " +
                "Spacecraft later confirmed it: a dark leading side and an icy white trailing side. It also has a mountain ridge around its equator, " +
                "giving it a walnut shape.",
            listOf("Equatorial ridge" to "about 1,300 km long, in places up to 20 km high")
        ),
        "Puck" to MoonInfo(
            "30 December 1985", "Stephen Synnott (from Voyager 2 images)",
            "Puck is the mischievous sprite in Shakespeare's A Midsummer Night's Dream.",
            "Puck was spotted in pictures from the Voyager 2 flyby of Uranus in January 1986. It is the largest of Uranus's inner moons and one of the " +
                "darkest objects around.",
            emptyList()
        ),
        "Miranda" to MoonInfo(
            "16 February 1948", "Gerard Kuiper (McDonald Observatory, Texas)",
            "Miranda is the heroine of Shakespeare's The Tempest. Uranus's moons are named after Shakespeare and Alexander Pope characters.",
            "Kuiper found Miranda 97 years after the previous Uranian moon. Voyager 2 showed a patchwork world with huge cliffs and strange oval 'coronae', " +
                "as if it had been broken apart and put back together.",
            listOf("Verona Rupes" to "a cliff about 20 km high, possibly the tallest in the solar system")
        ),
        "Ariel" to MoonInfo(
            "24 October 1851", "William Lassell (Liverpool, England)",
            "Ariel is the airy spirit in Shakespeare's The Tempest, also a sylph in Pope's The Rape of the Lock.",
            "Lassell found Ariel and Umbriel on the same night. Ariel has the brightest and youngest-looking surface of Uranus's moons, " +
                "cut by long canyons and smooth valleys.",
            emptyList()
        ),
        "Umbriel" to MoonInfo(
            "24 October 1851", "William Lassell (Liverpool, England)",
            "Umbriel is a gloomy sprite in Alexander Pope's The Rape of the Lock.",
            "Umbriel is the darkest of Uranus's large moons. One feature stands out: Wunda, a bright ring on the floor of a crater, " +
                "which may be a patch of frost.",
            emptyList()
        ),
        "Titania" to MoonInfo(
            "11 January 1787", "William Herschel (Slough, England)",
            "Titania is the queen of the fairies in Shakespeare's A Midsummer Night's Dream. John Herschel proposed the names in 1852.",
            "Herschel found Titania and Oberon only six years after he discovered Uranus itself. Titania is Uranus's largest moon, " +
                "with long canyons and fault scarps, such as Messina Chasmata.",
            emptyList()
        ),
        "Oberon" to MoonInfo(
            "11 January 1787", "William Herschel (Slough, England)",
            "Oberon is the king of the fairies in Shakespeare's A Midsummer Night's Dream.",
            "Oberon is the outermost of Uranus's five large moons. Its old surface is covered in craters, some with dark material on their floors, " +
                "and one mountain stands out on its limb.",
            emptyList()
        ),
        "Proteus" to MoonInfo(
            "1989", "Stephen Synnott and Bradford Smith (from Voyager 2 images)",
            "Proteus is the shape-shifting sea god of Greek myth.",
            "Proteus is the second-largest moon of Neptune, and one of the largest objects that is not round: any bigger and gravity would have pulled it into a sphere. " +
                "It is very dark, reflecting only about 10% of the light that hits it.",
            listOf("Shape" to "irregular, not round")
        ),
        "Triton" to MoonInfo(
            "10 October 1846", "William Lassell (Liverpool, England)",
            "Triton is the son of Poseidon (Neptune), a sea god with a conch shell. The name was suggested by Camille Flammarion in 1880.",
            "Lassell found Triton just 17 days after Neptune itself was found. Triton orbits Neptune backwards, which is strong evidence that it was captured from the Kuiper Belt, " +
                "a former dwarf planet like Pluto. When Voyager 2 flew past in 1989, it saw geysers of nitrogen on the surface. " +
                "Triton is slowly spiralling in, and in billions of years Neptune's gravity should tear it apart.",
            listOf("Surface temperature" to "about -235 °C, one of the coldest known", "Orbit" to "retrograde (backwards)")
        )
    )
}
