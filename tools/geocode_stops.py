"""Pick OSM stop points for the Chertyazh schedule and produce stop_coords.json.

Two-stage selection:
  1. "where"  - dynamic programming over the whole stop sequence minimises total
                chain length, so namesakes (Широкая in Uruchye, ДС Карбышева depot,
                СТ Зялёны Бор) lose to the point that actually sits on the route.
  2. "which side" - per direction, of the stop points at the chosen location,
                take the one on the right-hand side of travel, as vehicles do.

Every choice is printed with the implied speed from the timetable, so a wrong
coordinate shows up as an impossible speed (e.g. 3 km in 1 minute).
"""

import json
import math
import re
import unicodedata
from pathlib import Path

TOOLS = Path(__file__).parent
OSM = TOOLS / "osm_bus_stops.json"
SCHEDULE = TOOLS.parent / "data" / "schedule.json"
OUT = TOOLS / "stop_coords.json"

METRO = re.compile(r"\b(ст\s*\.?\s*м\.?|станц\w+\s+метро|метро)\b")
DEPOT = re.compile(r"^(дс|ст|ап)\b")   # ДС=депо, СТ=садовое товарищество, АП=автопарк

# OSM spells these differently; map our name -> extra searchable aliases.
ALIASES = {
    "Танковая": ["Танковый"],
    "Зеленый Бор": ["Зялёны Бор"],
    "аг. Лесной": ["Агрогородок Лесной"],
}


def norm(s):
    s = s.lower().replace("ё", "е")
    s = METRO.sub(" ", s)
    s = unicodedata.normalize("NFKD", s)
    s = re.sub(r"[«»\"'`]", " ", s)
    s = re.sub(r"[^\w\s]", " ", s)
    return re.sub(r"\s+", " ", s).strip()


def nums(s):
    return tuple(re.findall(r"\d+", s))


def similar(a, b):
    if a == b:
        return 1.0
    # "Боровляны-2" must not match "Боровляны-6" just because the strings are close
    if nums(a) and nums(b) and nums(a) != nums(b):
        return 0.0
    from difflib import SequenceMatcher
    return SequenceMatcher(None, a, b).ratio()


def hav(a, b):
    lat1, lon1, lat2, lon2 = map(math.radians, (a[0], a[1], b[0], b[1]))
    h = math.sin((lat2 - lat1) / 2) ** 2 + math.cos(lat1) * math.cos(lat2) * math.sin((lon2 - lon1) / 2) ** 2
    return 2 * 6371000 * math.asin(math.sqrt(h))


def xy(lat, lon, lat0):
    """Local metres, x=east, y=north."""
    return ((lon) * 111320 * math.cos(math.radians(lat0)), (lat) * 110540)


def load_points():
    data = json.loads(OSM.read_text(encoding="utf-8"))
    pts = []
    for el in data["elements"]:
        t = el.get("tags", {})
        kind = t.get("public_transport") or t.get("highway") or ""
        if kind not in ("platform", "stop_position", "bus_stop"):
            continue
        names = [t.get(k) for k in ("name", "name:ru", "name:be", "official_name") if t.get(k)]
        if not names:
            continue
        lat = el.get("lat") or (el.get("center") or {}).get("lat")
        lon = el.get("lon") or (el.get("center") or {}).get("lon")
        if lat is None:
            continue
        ref = t.get("ref", "")
        pts.append({
            "id": f"{el['type']}/{el['id']}", "lat": lat, "lon": lon,
            "kind": "stop_position" if kind == "stop_position" else ("bus_stop" if kind == "bus_stop" else "platform"),
            "name": names[0], "norms": [norm(n) for n in names],
            "ref": ref if ref not in ("", "?") else "",
        })
    return pts


def cluster(pts):
    """One cluster = one physical stop point (platform + its stop_position)."""
    groups, by_ref = [], {}
    for p in pts:                                   # points with a stop code keep their code
        if p["ref"]:
            g = by_ref.get(p["ref"])
            if g is None:
                g = {"ref": p["ref"], "members": []}
                by_ref[p["ref"]] = g
                groups.append(g)
            g["members"].append(p)
    for p in pts:                                   # platforms without a code join the nearest one
        if p["ref"]:
            continue
        near = None
        for g in groups:
            c = g["members"][0]
            d = hav((c["lat"], c["lon"]), (p["lat"], p["lon"]))
            if d <= 12 and any(similar(n, m) > 0.95 for n in p["norms"] for m in c["norms"]):
                if near is None or d < near[0]:
                    near = (d, g)
        if near:
            near[1]["members"].append(p)
        else:
            groups.append({"ref": "", "members": [p]})
    out = []
    for g in groups:
        n = len(g["members"])
        out.append({
            "lat": sum(m["lat"] for m in g["members"]) / n,
            "lon": sum(m["lon"] for m in g["members"]) / n,
            "members": g["members"],
            "name": g["members"][0]["name"],
            "ref": g["ref"],
        })
    return out


def candidates_for(stop_name, clusters):
    ours = {norm(stop_name)} | {norm(a) for a in ALIASES.get(stop_name, [])}
    good, depots = [], []
    for c in clusters:
        best = max(similar(o, n) for o in ours for n in c["members"][0]["norms"])
        if best < 0.85:
            continue
        # "ДС Карбышева" is a bus depot, "СТ Зялёны Бор" a garden co-op: keep only
        # as a fallback when nothing else fits.
        if any(DEPOT.match(n) for n in c["members"][0]["norms"]):
            depots.append((best, c))
        else:
            good.append((best, c))
    use = good or depots
    use.sort(key=lambda x: -x[0])
    return [c for s, c in use]


def pick_locations(stops, cand_map):
    """DP: choose one candidate cluster per stop minimising total chain length."""
    INF = float("inf")
    n = len(stops)
    cost = [[0.0] * len(cand_map[stops[0]])]
    back = [[-1] * len(cand_map[stops[0]])]
    for i in range(1, n):
        prev = cand_map[stops[i - 1]]
        cur = cand_map[stops[i]]
        row = [INF] * len(cur)
        ptr = [-1] * len(cur)
        for j, cj in enumerate(cur):
            for k, ck in enumerate(prev):
                if cost[i - 1][k] == INF:
                    continue
                d = hav((ck["lat"], ck["lon"]), (cj["lat"], cj["lon"]))
                if d > 5000:          # no leg between adjacent stops is this long
                    continue
                v = cost[i - 1][k] + d
                if v < row[j]:
                    row[j] = v
                    ptr[j] = k
        cost.append(row)
        back.append(ptr)
    best_j = min(range(len(cost[-1])), key=lambda j: cost[-1][j])
    chosen = [None] * n
    j = best_j
    for i in range(n - 1, -1, -1):
        chosen[i] = cand_map[stops[i]][j]
        j = back[i][j]
    return chosen


def pick_side(i, chosen, clusters_at_location, heading_from, heading_to):
    """Pick the point on the right-hand side of travel at chosen location i."""
    c = chosen[i]
    if i == 0:
        nxt = chosen[i + 1]
        v = (nxt["lat"] - c["lat"], nxt["lon"] - c["lon"])
    elif i == len(chosen) - 1:
        prv = chosen[i - 1]
        v = (c["lat"] - prv["lat"], c["lon"] - prv["lon"])
    else:
        v = (chosen[i + 1]["lat"] - chosen[i - 1]["lat"], chosen[i + 1]["lon"] - chosen[i - 1]["lon"])
    lat0 = c["lat"]
    vx, vy = v[1] * math.cos(math.radians(lat0)), v[0]
    ln = math.hypot(vx, vy) or 1.0
    vx, vy = vx / ln, vy / ln
    rx, ry = vy, -vx                      # right-hand side of travel

    best = None
    for g in clusters_at_location:
        cx, cy = xy(g["lat"], g["lon"], lat0)
        ox, oy = cx - xy(c["lat"], c["lon"], lat0)[0], cy - xy(c["lat"], c["lon"], lat0)[1]
        side = ox * rx + oy * ry
        for m in g["members"]:
            mx, my = xy(m["lat"], m["lon"], lat0)
            mox, moy = mx - xy(c["lat"], c["lon"], lat0)[0], my - xy(c["lat"], c["lon"], lat0)[1]
            mside = mox * rx + moy * ry
            pref = {"platform": 2, "bus_stop": 1}.get(m["kind"], 0)
            key = (round(mside, 1), pref)
            if best is None or key > best[0]:
                best = (key, m, g, mside)
    return best[1], best[2], best[3]


def main():
    pts = load_points()
    clusters = cluster(pts)
    sched = json.loads(SCHEDULE.read_text(encoding="utf-8"))

    result, problems = {}, []
    for d in sched["directions"]:
        names = [s["name"] for s in d["stops"]]
        cand_map = {}
        for nm in names:
            cands = candidates_for(nm, clusters)
            if not cands:
                problems.append(f"{d['id']}: no OSM candidate for '{nm}'")
                cands = []
            cand_map[nm] = cands
        chosen = pick_locations(names, cand_map)

        for i, nm in enumerate(names):
            c = chosen[i]
            # location neighbourhood: points within 150 m of the chosen cluster
            near = [g for g in cand_map[nm]
                    if hav((g["lat"], g["lon"]), (c["lat"], c["lon"])) < 150] or [c]
            point, group, side = pick_side(i, chosen, near, None, None)
            sid = d["stops"][i]["id"]
            result.setdefault(sid, {"name": nm, "points": {}})["points"][d["id"]] = {
                "lat": round(point["lat"], 6),
                "lon": round(point["lon"], 6),
                "osm": point["id"],
                "osmName": point["name"],
                "osmRef": point["ref"] or group["ref"] or None,
                "kind": point["kind"],
                "side": "R" if side > 0 else "L",
            }

    # ---- validation against the timetable -----------------------------------
    print("=" * 100)
    for d in sched["directions"]:
        trips = d["trips"]
        print(f"\n### {d['name']}")
        prev = None
        bad = 0
        for i, s in enumerate(d["stops"]):
            p = result[s["id"]]["points"][d["id"]]
            leg = ""
            if prev:
                dist_km = hav((prev["lat"], prev["lon"]), (p["lat"], p["lon"])) / 1000
                # timetable: identical offsets in every trip, take the first trip
                mins = (int(trips[0]["times"][i][:2]) * 60 + int(trips[0]["times"][i][3:])) - \
                       (int(trips[0]["times"][i - 1][:2]) * 60 + int(trips[0]["times"][i - 1][3:]))
                speed = dist_km / (mins / 60)
                flag = ""
                if speed > 70 or speed < 3:
                    flag = "  <<<< CHECK"
                    bad += 1
                leg = f"{dist_km:5.2f} km {mins:2d} min {speed:5.1f} km/h{flag}"
            print(f"  {s['name'][:30]:<30} {p['lat']:.5f},{p['lon']:.5f} "
                  f"[{p['side']}] {p['osmName'][:22]:<22} {p['osm']:<16} {leg}")
            prev = p
        print(f"  suspicious legs: {bad}")

    OUT.write_text(json.dumps(result, ensure_ascii=False, indent=1), encoding="utf-8")
    print("\nwritten:", OUT)
    if problems:
        print("problems:")
        for p in problems:
            print("  ", p)


if __name__ == "__main__":
    main()
