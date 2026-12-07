# Eye in the Sky (EyeSky)

> An Android astronomy app that shows you the real sky around you, lets you spin every planet, moon, satellite, nebula and galaxy in 3D, and, for Premium users, lets you search for anything and view it from a place on Earth where it is actually visible.

Package `ke.eyesky.app` · Kotlin · Jetpack Compose · custom OpenGL ES 2.0 renderer · FastAPI backend

---

## Screenshots

| Live sky map | Camera AR | Southern sky |
|:--:|:--:|:--:|
| <img src="docs/screenshots/01-star-map.jpg" width="220"> | <img src="docs/screenshots/02-camera-ar.jpg" width="220"> | <img src="docs/screenshots/13-southern-sky.jpg" width="220"> |
| Stars, planets, Sun and constellation lines for where you stand | The same sky over the camera feed | Works anywhere on Earth |

| Saturn and its moons | Jupiter, outer moons on | Io |
|:--:|:--:|:--:|
| <img src="docs/screenshots/03-saturn-moons.jpg" width="220"> | <img src="docs/screenshots/04-jupiter-outer-moons.jpg" width="220"> | <img src="docs/screenshots/05-io.jpg" width="220"> |
| Moons orbit live; tap one to open it | Tiny irregular moons shown on a toggle | Every moon has its own 3D view and card |

| Titan and its discovery story | Mars | Sky conditions |
|:--:|:--:|:--:|
| <img src="docs/screenshots/06-titan-discovery.jpg" width="220"> | <img src="docs/screenshots/07-mars.jpg" width="220"> | <img src="docs/screenshots/12-sky-conditions.jpg" width="220"> |
| Who found it, when, and how it got its name | Phobos and Deimos orbiting | Cloud cover, humidity and a 0-100 visibility score |

| Satellite with a real NASA model | Deep-sky objects over the sky | Premium search locks on |
|:--:|:--:|:--:|
| <img src="docs/screenshots/08-satellite-nasa-model.jpg" width="220"> | <img src="docs/screenshots/11-deep-sky-ar.jpg" width="220"> | <img src="docs/screenshots/09-search-lock-andromeda.jpg" width="220"> |
| Real spacecraft models, not blobs | Nebulae, galaxies and clusters from OpenNGC | Search "Andromeda", fly to a dark site, the ring locks on |

| Viewing from a virtual location |
|:--:|
| <img src="docs/screenshots/10-virtual-location-orion.jpg" width="220"> |
| The Great Orion Nebula seen from the Mojave Desert while you sit anywhere else |

---

## Table of Contents

- [Overview](#overview)
- [Features](#features)
- [Free and Premium](#free-and-premium)
- [Tech Stack](#tech-stack)
- [Architecture](#architecture)
- [Project Structure](#project-structure)
- [Getting Started](#getting-started)
- [How the sky is drawn](#how-the-sky-is-drawn)
- [3D models and procedural shapes](#3d-models-and-procedural-shapes)
- [Premium search and virtual location](#premium-search-and-virtual-location)
- [API Reference](#api-reference)
- [External APIs & Data Sources](#external-apis--data-sources)
- [Database Schema](#database-schema)
- [Credits and licences](#credits-and-licences)
- [Roadmap](#roadmap)
- [Known Issues](#known-issues)
- [Contributing](#contributing)
- [License](#license)

---

## Overview

EyeSky puts the sky in your pocket. Point the phone and the sky follows it, using the rotation sensor, your GPS position and the current time. Tap any star, planet, moon, satellite, nebula or galaxy for a card with real data, then open it in 3D and spin it with a finger.

Most of the rendering is done on the phone. The backend supplies what a phone cannot compute cheaply (satellite orbits from fresh TLEs, live weather, accounts and subscriptions) and the app does the rest itself, including star positions, planet motion, moon orbits and projection.

---

## Features

### Sky
- **Live sky** that follows the phone (sensor fusion), in **map view** or over the **camera** (AR)
- Thousands of stars from the HYG / Yale catalogues with names, constellation lines and constellation names
- Planets, the Sun and the Moon, with live distance, light-travel time, apparent size, magnitude and illuminated fraction
- **Satellites and the ISS** above your horizon, from CelesTrak TLEs
- **Sky conditions**: cloud cover, humidity, wind, horizon visibility and a 0-100 visibility score
- **Deep sky**: about 730 nebulae, galaxies and clusters (106 of the 110 Messier objects) drawn as soft glows, with a **Milky Way** band
- Works at any latitude, with magnetic declination handled for the real position

### 3D viewers (everything is tappable)
- **Planets and the Sun** with real textures, atmosphere glow and Saturn's rings
- **454 moons** across all planets: orbit system view with live motion (1 h/s, 6 h/s, 1 d/s), a toggle for the many tiny outer moons, and a card for each with size, orbit, **discovery date, discoverer and name origin**
- **Satellites with real NASA models**: ISS, Hubble, TDRS, Terra, GOES and a CubeSat. Satellites without their own model use a GOES-style default
- **Spacecraft gallery**: open the ISS, Hubble and others any time, even when they are below your horizon
- **Deep-sky 3D**: every nebula, cluster and galaxy opens as a spinnable 3D impression (spiral arms and bulge, globular cores, glowing nebulae, planetary shells, supernova remnants)
- Stars open as procedural 3D suns coloured from their B-V index

### Learn
- Astronomy 101 lessons and an About screen
- Facts and a short story on every object card

### Premium
- **Search anything** (planets, stars, satellites, nebulae, galaxies), then the app finds a place on Earth where it is high and the sky is dark, moves the sky there, and a **target ring locks on** with an edge arrow pointing the way
- JWST deep-space explorer (backend ready, app screen planned)

---

## Free and Premium

| | Free | Premium |
|---|:--:|:--:|
| Live sky, map and camera view | yes | yes |
| Planets, moons, satellites and ISS in 3D | yes | yes |
| Deep-sky objects, Milky Way and their 3D views | yes | yes |
| Spacecraft gallery | yes | yes |
| Sky conditions | yes | yes |
| **Search + virtual viewing location + target lock** | | yes |
| JWST imagery (backend) | | yes |

Plans are stored on the backend (`free`, `pro`, `premium`). Checkout is wired on the server (M-Pesa, Paystack, Stripe) but the in-app payment screen is not built yet; free users see "In-app upgrades are coming soon". For testing, set your own row in `user_subscriptions` to `plan = 'premium'`, `status = 'active'`.

---

## Tech Stack

| Layer | Technology |
|---|---|
| Android UI | Kotlin, Jetpack Compose, Material 3 |
| Rendering | Compose Canvas (sky), custom **OpenGL ES 2.0** (3D viewers, planets, moons, satellites, deep-sky point clouds) |
| Sensors / camera | Android rotation-vector sensor, CameraX, Fused Location |
| Networking | OkHttp, `org.json` |
| 3D assets | Custom compact mesh format `EYM1` (converted from NASA GLB models), procedural shaders |
| Backend API | Python 3.11, FastAPI, Uvicorn |
| Database | PostgreSQL on **Neon**, SQLAlchemy, Alembic |
| Cache | Redis on **Upstash** |
| Hosting | Backend on **Wispbyte**, reachable through an **ngrok** static domain |
| Jobs | Celery + Beat in full mode; `lite_main.py` / `lite_scheduler.py` run the same jobs in-process for small hosts |
| Astronomy / imaging | astropy, astroquery (MAST), numpy |
| Payments | M-Pesa Daraja, Paystack, Stripe |

---

## Architecture

```
 Phone (Kotlin / Compose / OpenGL ES 2.0)
   |  sensors + GPS + time -> sky maths on the device
   |  3D viewers, deep-sky, search, virtual location
   |
   |  HTTPS (JWT)
   v
 ngrok static domain -> FastAPI on Wispbyte
   |-- Neon Postgres   (users, subscriptions, lessons, events, locations, JWST requests)
   |-- Upstash Redis   (TLE cache, task state)
   |-- CelesTrak       (satellite TLEs, refreshed every 6 h)
   |-- OpenWeather     (sky conditions)
   |-- MAST            (JWST imagery, Premium)
```

The `/skyinfo/dome` endpoint returns the whole sky for any latitude and longitude as altitude/azimuth, which is what lets the app show the sky from a **virtual location**.

---

## Project Structure

```
Eye-in-the-Sky/
|-- android/
|   |-- app/src/main/
|   |   |-- java/ke/eyesky/app/
|   |   |   |-- MainActivity.kt      # navigation, home screen, login
|   |   |   |-- Sky.kt               # live sky, map/camera views, taps, menu
|   |   |   |-- DeepSky.kt           # OpenNGC catalogue, glows, Milky Way, target ring
|   |   |   |-- SkySearch.kt         # Premium search, dark-site travel offers
|   |   |   |-- DeepView3D.kt        # procedural 3D nebulae, clusters, galaxies
|   |   |   |-- Gallery.kt           # Spacecraft gallery
|   |   |   |-- ObjectScreen.kt      # object cards + 3D viewer host
|   |   |   |-- Viewer3D.kt          # OpenGL renderer: planets, moons, satellites
|   |   |   |-- EymModel.kt          # loader for the EYM1 mesh format
|   |   |   |-- SatModels.kt         # which satellite uses which model
|   |   |   |-- Moons.kt, MoonOrbits.kt, MoonInfo.kt   # 454 moons, orbits, discovery data
|   |   |   |-- ConLines.kt, Weather.kt, Lessons.kt, Splash.kt, Theme.kt, Api.kt
|   |   |-- assets/
|   |   |   |-- deepsky.json                 # 732 deep-sky objects (OpenNGC)
|   |   |   |-- models/*.eym                 # NASA satellite models, compact format
|   |   |   |-- moons_extra.json, moons_discovery.json
|   |   |   |-- constellation_lines.json, lessons.json, licenses.txt
|   |   |   |-- textures/                    # not in git, fetched by the scripts below
|   |-- fetch_textures.ps1, fetch_moon_textures.ps1, build_install.ps1
|   |-- scripts/sat_models/glb2eym.py        # NASA GLB -> EYM1 converter
|   |-- CREDITS.md
|
|-- backend/
|   |-- app/
|   |   |-- routers/        # auth, skyinfo, jwst, payments, lessons, quiz, location, ...
|   |   |-- services/       # dome, scene, satellite, object_info, sat_info, jwst, mpesa, paystack
|   |   |-- tasks/          # TLE refresh, event alerts, visibility scores, JWST, subscriptions
|   |   |-- models/, schemas/, utils/
|   |   |-- main.py, lite_main.py, lite_scheduler.py, worker.py
|   |-- alembic/            # migrations
|   |-- scripts/            # seeding utilities
|
|-- scripts/                # patch scripts, Wispbyte bundle helpers, moon data builders
|-- docs/screenshots/       # images used in this README
|-- docker-compose.yml
|-- README.md
```

---

## Getting Started

### Prerequisites

- **Android Studio** (or the Gradle wrapper with a JDK 17) and a **physical Android phone** (API 24+). The sky needs real sensors.
- **Python 3.11+** for the backend and the patch scripts
- A Neon (or any PostgreSQL) database and a Redis instance

### Build the app

```powershell
cd android
# one-time: download the planet and moon textures (they are not stored in git)
.\fetch_textures.ps1
.\fetch_moon_textures.ps1

.\gradlew.bat assembleRelease
adb install -r app\build\outputs\apk\release\app-release.apk
```

Release signing reads `android/keystore.properties` (see `keystore.properties.example`). The server address is set in `app/build.gradle.kts` (`DEFAULT_SERVER`).

### Backend (Docker, recommended for local work)

```bash
git clone https://github.com/Xage1/Eye-in-the-Sky.git
cd Eye-in-the-Sky
cp backend/.env.example backend/.env     # then fill in your own values
docker compose up --build
```

API `http://localhost:8000` · Swagger `http://localhost:8000/docs`

```bash
docker exec eyesky_api alembic upgrade head
docker exec eyesky_api python scripts/seed_solar_events.py
```

### Backend (bare metal)

```bash
cd backend
python -m venv venv && source venv/bin/activate     # Windows: venv\Scripts\activate
pip install -r requirements.txt
alembic upgrade head
uvicorn app.main:app --reload --port 8000
```

### Hosting on Wispbyte

`scripts/make_wispbyte_bundle.ps1` and `scripts/make_wispbyte_env.ps1` package the lite backend (`scripts/wispbyte_main.py`) and its environment for Wispbyte. Expose it with an ngrok static domain and put that URL in `DEFAULT_SERVER`.

### Environment Variables

The real variables read by the backend (see `backend/app/utils/`, `app/worker.py`, `docker-compose.yml`):

```env
# Database
POSTGRES_USER=postgres
POSTGRES_PASSWORD=change-me
POSTGRES_DB=eye_db
DATABASE_URL=postgresql+asyncpg://postgres:your_password@postgres:5432/eye_db
DATABASE_URL_SYNC=postgresql://postgres:your_password@postgres:5432/eye_db

# Redis (Celery broker + result backend)
REDIS_URL=redis://redis:6379/0

# JWT Auth
SECRET_KEY=change-me
ALGORITHM=HS256
ACCESS_TOKEN_EXPIRE_MINUTES=60

# Payments
MPESA_CONSUMER_KEY=
MPESA_CONSUMER_SECRET=
MPESA_SHORTCODE=
MPESA_PASSKEY=
MPESA_CALLBACK_URL=
MPESA_ENV=sandbox
PAYSTACK_SECRET_KEY=
PAYSTACK_PUBLIC_KEY=
PAYSTACK_CALLBACK_URL=

# External data APIs
ASTRONOMY_API_KEY=change-me
WEATHER_API_KEY=change-me
N2YO_API_KEY=
NASA_API_KEY=
OPEN_NOTIFY_ISS_URL=http://api.open-notify.org/iss-now.json
CELESTRAK_URL=https://celestrak.org/NORAD/elements/gp.php?GROUP=active&FORMAT=tle

ADMIN_EMAILS=
```

> `WEATHER_API_KEY` is currently consumed by two different implementations (`app/controllers/skyController.py` + `app/utils/astronomy.py` expect an OpenWeather key; `app/utils/weather.py`, used by `/events/night-sky`, expects a weatherapi.com key). See [Known Issues](#known-issues).

---

## How the sky is drawn

The phone does the astronomy:

1. The rotation-vector sensor gives the device orientation; GPS gives latitude/longitude; the clock gives UTC.
2. Greenwich sidereal time and the longitude give the local sidereal time. Hour angle = LST - right ascension.
3. `sin(alt) = sin(dec) sin(lat) + cos(dec) cos(lat) cos(HA)` turns each star's RA/Dec into altitude/azimuth.
4. Alt/az becomes a unit vector, which is projected either with an equidistant map projection or with a camera pinhole projection that matches the phone camera.
5. Magnetic declination (from the real GPS position) corrects the compass to true north.

Planets, the Moon, satellites and the ISS arrive from the backend as alt/az for the chosen position, so the same renderer works for any place on Earth.

---

## 3D models and procedural shapes

- **Planets and moons**: textured spheres for the planets and the large moons, procedural shaders (craters, ice, volcanic surfaces) for the rest
- **Satellites**: NASA 3D Resources models (ISS, Hubble, TDRS, Terra, GOES, CubeSat) converted by `android/scripts/sat_models/glb2eym.py` into `EYM1`, a compact format of interleaved position, normal and colour (36 bytes per vertex, 16-bit indices). Total about 6.5 MB
- **Deep sky**: nothing is photographed or measured in 3D, so `DeepView3D.kt` builds an **artist's impression** from each object's type, size and catalogue data: spiral arms with bulge, star-forming knots and a per-galaxy tilt, ellipticals, irregulars, globular clusters with a dense core, open clusters, emission and reflection nebulae with filaments, planetary-nebula shells, supernova-remnant arcs and dark-nebula voids. Famous objects (M31, M51, M104, M87, M82 ...) get hand-picked tilts and types. The app labels these as impressions

---

## Premium search and virtual location

1. Open **Search ✦** on the sky screen and type anything: a planet, a star, "Orion Nebula", "NGC 7000", a satellite that is above you.
2. If the object is above your horizon, the app locks on: a gold ring and an arrow guide you to it, with the distance in degrees.
3. If it is below your horizon, it offers places on Earth where it rises high in a dark sky (a list of 20 dark-sky sites, a global grid as a fallback, and the point directly beneath it).
4. Choose a place and the sky is redrawn **as seen from there**. Your compass keeps using your real position. Tap **Return to my location** to go back.

Virtual locations are held in memory only; they are never saved to your account.

---

## API Reference

Full interactive reference: `/docs` (Swagger) once the API is running.

| Method | Endpoint | Auth | Description |
|---|---|---|---|
| `POST` | `/auth/signup` | -- | Create a new user account |
| `POST` | `/auth/login` | -- | Authenticate and receive a JWT |
| `GET` | `/auth/me` | user | Current user profile |
| `PATCH` | `/auth/me` | user | Update current user profile |
| `POST` | `/auth/change-password` | user | Change password |
| `POST` | `/auth/deactivate` | user | Deactivate own account |
| `GET` | `/auth/admin/users` | admin | List all users |
| `PATCH` | `/auth/admin/users/{user_id}/role` | admin | Change a user's role |
| `GET` | `/skyinfo/moon-phase` | user | Current moon phase (pure calculation, no API key) |
| `GET` | `/skyinfo/visibility` | user | Stargazing visibility score for a lat/lon (OpenWeather) |
| `GET` | `/skyinfo/rise-set` | user | Star/planet rise & set times (AstronomyAPI) |
| `GET` | `/skyinfo/scene` | user | Full AR sky scene (master frame endpoint) |
| `GET` | `/skyinfo/planets` | user | Planet positions for an observer location |
| `GET` | `/skyinfo/iss` | user | Live ISS position + visibility flag |
| `GET` | `/skyinfo/events` | user | Upcoming celestial events (live AstronomyAPI) |
| `GET` | `/skyinfo/star/{name}` | user | Tap-to-learn star detail |
| `GET` | `/skyinfo/dome` | user | Whole sky (stars, planets, Sun, Moon, satellites, ISS) as alt/az for any lat/lon, for on-device rendering |
| `GET` | `/skyinfo/object/{key}` | user | Live data and facts for a planet, the Sun or the Moon |
| `GET` | `/skyinfo/object/star/{hr}` | user | Star detail by Yale Bright Star number |
| `GET` | `/skyinfo/satinfo` | user | Identity and orbit details for one satellite |
| `GET` | `/events/` | user | Celestial events list |
| `GET` | `/events/night-sky` | user | Combined astronomy events + weather visibility for a lat/lon |
| `GET` | `/notifications` | user | List current user's in-app notifications |
| `GET` | `/notifications/unread-count` | user | Unread notification badge count |
| `PATCH` | `/notifications/read-all` | user | Mark all notifications read |
| `PATCH` | `/notifications/{id}/read` | user | Mark one notification read |
| `POST` | `/location/store` | user | Save a reverse-geocoded location |
| `GET` | `/location/history` | user | List saved locations (with cached visibility score) |
| `GET` | `/sky/satellites/visible` | user | Satellites currently visible from a location |
| `GET` | `/sky/focus` | user | Focused sky view for a direction/location |
| `GET` | `/starmap/` | user | Star map data for a lat/lon |
| `GET` | `/constellations/` | user | All constellations with mythology |
| `GET` | `/lessons/` | user | List astronomy lessons |
| `GET` | `/lessons/{id}` | user | Single lesson with full content |
| `GET` | `/lessons/by-category/{category}` | user | Lessons filtered by category |
| `GET` | `/quiz/` | user | Quiz questions |
| `POST` | `/quiz/submit` | user | Submit quiz answers and receive a score |
| `GET` | `/quiz/history` | user | Past quiz submissions |
| `GET` | `/watchlist/` | user | User's star watchlist |
| `POST` | `/watchlist/` | user | Add an object to the watchlist |
| `GET` | `/user/settings/` | user | Current notification/UI preferences |
| `PATCH` | `/user/settings/` | user | Update preferences |
| `POST` | `/jwst/search` | Pro/Premium | Free-text search for JWST imagery of a target |
| `POST` | `/jwst/images` | Pro/Premium | Request a MAST product be downloaded and processed |
| `GET` | `/jwst/images/{id}` | Pro/Premium | Poll a request's status |
| `GET` | `/jwst/images` | Pro/Premium | List current user's JWST requests |
| `GET` | `/payments/plans` | -- | Available subscription plans |
| `GET` | `/payments/subscription` | user | Current subscription status |
| `GET` | `/payments/transactions` | user | Payment history |
| `POST` | `/payments/checkout` | user | Start a Stripe/Paystack checkout |
| `POST` | `/payments/verify` | user | Verify a completed payment |
| `POST` | `/payments/webhook` | -- | Stripe webhook receiver |
| `POST` | `/payments/mpesa/stk-push` | user | Initiate an M-Pesa STK push |
| `POST` | `/payments/mpesa/callback` | -- | M-Pesa callback receiver |
| `POST` | `/payments/cancel` | user | Cancel current subscription |

> `satellites.py` and `sky_routes.py` both register under the `/sky` prefix, and `celestial.py` and `events.py` both register under `/events` -- intentional, each router owns different sub-paths, documented above.

---

## External APIs & Data Sources

| Service | Purpose | Cost |
|---|---|---|
| [CelesTrak](https://celestrak.org) | TLE orbital data for 20,000+ satellites | Free |
| [MAST Archive](https://mast.stsci.edu/) (via `astroquery`) | Public James Webb Space Telescope mosaic imagery | Free |
| [AstronomyAPI](https://astronomyapi.com) | Constellation/body positions, rise-set times, live events | Free tier |
| [OpenWeather](https://openweathermap.org/api) | Cloud cover for stargazing visibility scores | Free tier |
| [Open Notify](http://open-notify.org) | ISS real-time position | Free |
| [N2YO](https://www.n2yo.com/api/) | Satellite tracking | Free tier |
| [NASA APIs](https://api.nasa.gov) | Reserved for future use (APOD, NEO, etc.) | Free |
| [OpenStreetMap Nominatim](https://nominatim.org/) | Reverse geocoding for saved locations | Free (rate-limited) |
| Stripe / M-Pesa Daraja / Paystack | Subscription payments | Transaction fees apply |
| [OpenNGC](https://github.com/mattiaverga/OpenNGC) | Nebulae, galaxies and clusters (bundled as `deepsky.json`) | Free, CC BY-SA 4.0 |
| [NASA 3D Resources](https://nasa3d.arc.nasa.gov/) | Spacecraft models | Free |

---

## Database Schema

All tables managed via Alembic migrations in `backend/alembic/versions/`.

| Table | Purpose |
|---|---|
| `users` | User accounts and hashed credentials |
| `user_settings` | Per-user preferences, including `notifications_enabled` |
| `user_subscriptions` | Free / Pro / Premium plan and billing status |
| `transactions` | Payment history (Stripe, M-Pesa, Paystack) |
| `lessons` | Astronomy 101 lesson content |
| `quiz_questions` / `quiz_answers` | Quiz question bank |
| `quiz_submissions` | User quiz attempts and scores |
| `location_entries` | Saved observing locations: lat/lon, reverse-geocoded city/country, cached `visibility_score` |
| `star_watchlist` | User-saved stars and constellations |
| `astronomer_quotes` | Quote bank |
| `solar_events` | Meteor showers and eclipses: timing, ZHR, radiant, visibility latitude range |
| `notifications` | In-app alert feed, one row per (user, solar_event) pair, idempotent |
| `jwst_requests` | JWST search-to-preview pipeline state per user request |

Run `alembic upgrade head` to apply all migrations.
Run `alembic downgrade -1` to roll back one step.

---

## Credits and licences

See `android/CREDITS.md` and the in-app About screen. In short:

- Moon maps: NASA Scientific Visualization Studio, CGI Moon Kit
- Sun and planet textures: Solar System Scope, CC BY 4.0
- Stars: HYG Database, CC BY-SA 4.0; Yale Bright Star Catalogue
- Deep-sky catalogue: OpenNGC (Mattia Verga and contributors), CC BY-SA 4.0
- Spacecraft models: NASA 3D Resources
- Satellite orbits: CelesTrak

---

## Roadmap

### Done
- [x] Live sky on the phone: map and camera views, constellation lines, planets, Sun, Moon
- [x] Satellites and the ISS from live TLEs
- [x] 3D viewers for planets, the Sun, stars and **all 454 moons**, with discovery data and a clean label layout
- [x] Real NASA spacecraft models, a default satellite look and the Spacecraft gallery
- [x] Deep-sky catalogue (732 objects), Milky Way band and a 3D view for every object
- [x] Premium search, virtual viewing location and target lock
- [x] Sky conditions and visibility score
- [x] Backend: auth, subscriptions, notifications, events, JWST pipeline, payments (server side)

### Next
- [ ] Google Play launch: developer account, closed test, store listing
- [ ] In-app payments screen (Google Play Billing)
- [ ] Time scrubber ("when can I see it?") and best-season hints in search
- [ ] Real Hubble and Webb images with credits on deep-sky cards
- [ ] Real textures for the small moons, a higher-resolution Io map
- [ ] ISS next-pass screen, push notifications for events, favourites
- [ ] Swahili localisation, night (red) mode, offline lessons

---

## Known Issues

| Issue | Status |
|---|---|
| Satellites below the horizon cannot be searched; use the Spacecraft gallery to view the ISS, Hubble and others any time | By design |
| 3D deep-sky shapes are impressions, not measured maps | By design |
| Four Messier objects (M24, M40, M73, M102) are missing from the OpenNGC data used | Open |
| Some satellites share the generic default model | Open |
| `backend/requirements.txt` is saved as UTF-16, so git shows it as binary | Needs fix |
| Two `get_visibility_forecast` implementations exist (`utils/astronomy.py`, `utils/weather.py`) | Needs consolidation |

---

## Contributing

1. Fork the repository
2. Create a branch: `git checkout -b feature/your-feature-name`
3. Commit with a clear message
4. Push and open a Pull Request against `main`

---

## License

MIT. See [LICENSE](LICENSE).
