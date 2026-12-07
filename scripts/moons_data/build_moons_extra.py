"""Builds moons_extra.json from JPL elem.html / phys.html (Planetary Satellite Mean Elements / Physical Parameters)."""
import re, json, math, sys, html
from parse import panels, tables, txt

ELEM, PHYS, OUT = sys.argv[1], sys.argv[2], sys.argv[3]
EPS = math.radians(23.4392911)
POLES = {  # RA, Dec of the pole, degrees: IAU 2015 (Archinal et al. 2018); for Uranus the pole JPL uses (direction of the orbital angular momentum)
    "Mars": (317.269, 54.432), "Jupiter": (268.057, 64.495), "Saturn": (40.589, 83.537),
    "Uranus": (77.311, 15.175), "Neptune": (299.36, 43.46)}
J2 = {"Mars": (0.001960, 3396.2), "Jupiter": (0.014736, 71492.0), "Saturn": (0.016298, 60268.0),
      "Uranus": (0.003343, 25559.0), "Neptune": (0.003411, 24764.0)}

def vsub(a, b): return [a[i]-b[i] for i in range(3)]
def cross(a, b): return [a[1]*b[2]-a[2]*b[1], a[2]*b[0]-a[0]*b[2], a[0]*b[1]-a[1]*b[0]]
def norm(a):
    n = math.sqrt(sum(x*x for x in a)); return [x/n for x in a]
def pole_vec(ra, dec):
    r, d = math.radians(ra), math.radians(dec)
    return [math.cos(d)*math.cos(r), math.cos(d)*math.sin(r), math.sin(d)]
def frame_axes(pole):
    z = norm(pole); x = norm(cross([0, 0, 1], z)); y = cross(z, x)
    return x, y, z   # rows: native axes in ICRF coordinates
def matmul(A, B): return [[sum(A[i][k]*B[k][j] for k in range(3)) for j in range(3)] for i in range(3)]

ECL_POLE = [0.0, -math.sin(EPS), math.cos(EPS)]

def jd_of(epoch):
    m = re.match(r'(\d+)-(\d+)-(\d+(?:\.\d+)?)', epoch)
    y, mo, d = int(m.group(1)), int(m.group(2)), float(m.group(3))
    a = (14-mo)//12; yy = y+4800-a; mm = mo+12*a-3
    jdn = int(d) + (153*mm+2)//5 + 365*yy + yy//4 - yy//100 + yy//400 - 32045
    return jdn - 0.5 + (d - int(d))

def num(x):
    try: return float(x.replace('−', '-'))
    except Exception: return None

# ---- GM and radii from phys.html
phys = open(PHYS, encoding='utf-8').read()
GM, RAD = {}, {}
for planet, p in panels(phys):
    m = re.search(r'Planet GM:</b>\s*([\d.]+)', p)
    if m: GM[planet] = float(m.group(1))
    for pt, hdr, rows in tables(p):
        ri = next((i for i, h in enumerate(hdr) if 'Mean Radius' in h), None)
        if ri is None: continue
        for r in rows:
            if len(r) > ri:
                v = re.match(r'\s*([\d.]+)', r[ri])
                if v: RAD[(planet, r[0])] = float(v.group(1))

elem = open(ELEM, encoding='utf-8').read()
moons = {}
for planet, p in panels(elem):
    if planet not in POLES: continue
    pp = pole_vec(*POLES[planet]); Fp = frame_axes(pp)
    for pt, hdr, rows in tables(p):
        frame = 'ecliptic' if 'ecliptic' in pt else ('equatorial' if 'equatorial' in pt else 'laplace')
        ep = re.search(r'Epoch:\s*(\S+)', pt); epoch_jd = jd_of(ep.group(1))
        col = {h.split(' ')[0]: i for i, h in enumerate(hdr)}
        for r in rows:
            g = lambda k: num(r[col[k]]) if k in col and col[k] < len(r) else None
            name = r[0]; code = int(r[1])
            a, e, w, M, i_, node, P = g('a'), g('e'), g('ω'), g('M'), g('i'), g('node'), g('P')
            pa, pn = g('Papsis') or 0.0, g('Pnode') or 0.0
            if None in (a, e, w, M, i_, node, P): continue
            if frame == 'ecliptic': npole = ECL_POLE
            elif frame == 'equatorial': npole = pp
            else:
                ra, dec = g('R.A.'), g('Dec.')
                npole = pole_vec(ra, dec) if ra is not None else pp
            Fn = frame_axes(npole)
            # T maps native-frame vectors to the planet-equatorial frame: v_p = Fp * Fn^T * v_n
            T = [[sum(Fp[i][k]*Fn[j][k] for k in range(3)) for j in range(3)] for i in range(3)]
            tilt = g('Tilt') or 0.0
            # rates and sign choice
            gm = GM[planet]; j2, rref = J2[planet]
            n_prior = math.degrees(math.sqrt(gm / a**3) * (1 + 0.75*j2*(rref/a)**2)) * 86400.0
            nP = 360.0 / P
            wd = 360.0/(pa*365.25) if pa > 0 else 0.0
            od = 360.0/(pn*365.25) if pn > 0 else 0.0
            # P is documented as the sidereal period, but some ephemerides (e.g. JUP365, SAT415 rocks)
            # give an anomalistic period. Use the sidereal reading unless Kepler+J2 clearly favours the other.
            THR = {"Mars": 0.0015, "Jupiter": 0.0015, "Saturn": 0.0028, "Uranus": 0.0010, "Neptune": 0.0010}[planet]
            e_sid = abs(nP - n_prior) / n_prior
            anos = []
            for s1 in (1, -1):
                for s2 in (1, -1):
                    nl = nP + s1*wd + s2*od
                    anos.append((abs(nl - n_prior) / n_prior, s1, s2, nl))
            anos.sort()
            e_ano = anos[0]
            if (wd > 0 or od > 0) and e_sid - e_ano[0] > THR:
                mode = 'ano'; best_nl = e_ano[3]; w_rate, o_rate, m_rate = e_ano[1]*wd, e_ano[2]*od, nP
                alt_nl, alt_err, chosen_err = nP, e_sid, e_ano[0]
            else:
                mode = 'sid'; best_nl = nP
                s1 = 1; s2 = -1 if i_ < 90 else 1
                w_rate, o_rate = s1*wd, s2*od
                m_rate = nP - w_rate - o_rate
                alt_nl, alt_err, chosen_err = e_ano[3], e_ano[0], e_sid
            plausible = (alt_err <= chosen_err + THR) and (wd > 0 or od > 0)
            unc = abs(alt_nl - best_nl) * 3652.5 if plausible else 0.0   # degrees over 10 years
            best = (0, 0, 0, best_nl, mode)
            key = (planet, code)
            rec = dict(p=planet.lower(), n=name, c=code, fr=frame[0], ej=round(epoch_jd-2451545.0, 3),
                       a=a, e=e, w=w, m=M, i=i_, o=node, P=P, wd=w_rate, od=o_rate, mr=m_rate,
                       r=RAD.get((planet, name), 0.0), tilt=tilt, unc=round(unc, 1),
                       T=[round(x, 7) for row in T for x in row], nl=best[3], nprior=n_prior, mode=best[4])
            if key not in moons or rec['ej'] > moons[key]['ej']: moons[key] = rec
print(len(moons), 'moons;', {pl: sum(1 for k in moons if k[0] == pl) for pl in POLES})
json.dump(list(moons.values()), open(OUT, 'w'), separators=(',', ':'))
