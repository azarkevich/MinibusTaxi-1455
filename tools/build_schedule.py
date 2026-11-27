"""Build schedule.json for the Chertyazh - Velikiy Les marshrutka.

Исходные данные — data/source/timetable.json: расшифровка фотографий
(времена по остановкам, номера карт, meta). Здесь только проверки и
сборка: id, перегоны, координаты из tools/stop_coords.json (OSM) и
tools/stop_overrides.json, запись в data/schedule.json и копия в assets.
"""

import json
import re
import statistics
import sys
from pathlib import Path

# Русские названия остановок в отчёте не должны ронять скрипт в консоли
# Windows с однобайтовой кодировкой (cp1252/cp866).
for _stream in (sys.stdout, sys.stderr):
    if hasattr(_stream, "reconfigure"):
        _stream.reconfigure(errors="replace")

PROJECT = Path(__file__).resolve().parent.parent
DATA_DIR = PROJECT / "data"
SOURCE = DATA_DIR / "source" / "timetable.json"
OUT = DATA_DIR / "schedule.json"
APP_ASSETS = PROJECT / "app" / "src" / "main" / "assets"

TOOLS = Path(__file__).resolve().parent
GEO_PATH = TOOLS / "stop_coords.json"
OVERRIDES_PATH = TOOLS / "stop_overrides.json"
OSM_DUMP = TOOLS / "osm_bus_stops.json"

TIME_RE = re.compile(r"^\d{1,2}:\d{2}$")

TRANSLIT = {
    "а": "a", "б": "b", "в": "v", "г": "g", "д": "d", "е": "e", "ё": "e",
    "ж": "zh", "з": "z", "и": "i", "й": "y", "к": "k", "л": "l", "м": "m",
    "н": "n", "о": "o", "п": "p", "р": "r", "с": "s", "т": "t", "у": "u",
    "ф": "f", "х": "h", "ц": "c", "ч": "ch", "ш": "sh", "щ": "sch",
    "ъ": "", "ы": "y", "ь": "", "э": "e", "ю": "yu", "я": "ya",
}

GEO = json.loads(GEO_PATH.read_text(encoding="utf-8")) if GEO_PATH.exists() else {}
HAND_EDITED = (
    json.loads(OVERRIDES_PATH.read_text(encoding="utf-8")).get("stops", {})
    if OVERRIDES_PATH.exists() else {}
)


class SourceError(Exception):
    """Ошибка в data/source/timetable.json: сборка не выполняется."""


def slug(name: str) -> str:
    s = name.lower()
    s = "".join(TRANSLIT.get(ch, ch) for ch in s)
    s = re.sub(r"[^a-z0-9]+", "-", s).strip("-")
    return s


def to_min(hhmm: str) -> int:
    h, m = hhmm.split(":")
    return int(h) * 60 + int(m)


def to_hhmm(hhmm: str) -> str:
    """Normalize '6:50' -> '06:50' so plain string sort == chronological sort."""
    return f"{to_min(hhmm) // 60:02d}:{to_min(hhmm) % 60:02d}"


def _coords(sid: str, did: str) -> dict:
    """Точка остановки в этом направлении: ручная правка > OSM > ничего."""
    manual = HAND_EDITED.get(sid, {}).get(did)
    if manual:
        # координату поправили руками — ссылку на OSM-ноду больше не указываем
        return {"lat": manual["lat"], "lon": manual["lon"], "source": "manual"}
    p = GEO.get(sid, {}).get("points", {}).get(did)
    if not p:
        return {}
    return {"lat": p["lat"], "lon": p["lon"], "osm": p["osm"]}


def validate_source(doc: dict) -> None:
    """Проверить структуру источника целиком, прежде чем что-то собирать."""
    problems = []

    if doc.get("schemaVersion") != 1:
        problems.append("schemaVersion: ожидается 1")

    meta = doc.get("meta")
    if not isinstance(meta, dict):
        problems.append("meta: ожидается объект")
        meta = {}
    for key in ("title", "recognizedAt", "updated", "timeFormat"):
        value = meta.get(key)
        if not isinstance(value, str) or not value.strip():
            problems.append(f"meta.{key}: нужна непустая строка")
    if meta.get("days") is not None and not isinstance(meta.get("days"), str):
        problems.append("meta.days: строка или null")
    notes = meta.get("notes")
    if not isinstance(notes, list) or not all(isinstance(n, str) for n in notes):
        problems.append("meta.notes: список строк")

    directions = doc.get("directions")
    if not isinstance(directions, list) or not directions:
        problems.append("directions: нужен непустой список")
        directions = []

    seen_ids = set()
    slug_owner: dict[str, str] = {}
    for index, direction in enumerate(directions):
        where = f"directions[{index}]"
        if not isinstance(direction, dict):
            problems.append(f"{where}: ожидается объект")
            continue

        did = direction.get("id")
        if not isinstance(did, str) or not did.strip():
            problems.append(f"{where}.id: нужна непустая строка")
        elif did in seen_ids:
            problems.append(f"{where}.id: повторяется ({did})")
        else:
            seen_ids.add(did)

        for key in ("name", "source"):
            if not isinstance(direction.get(key), str) or not direction.get(key, "").strip():
                problems.append(f"{where}.{key}: нужна непустая строка")

        variants = direction.get("variants")
        if not isinstance(variants, list) or not variants or not all(
            isinstance(v, str) and v.strip() for v in variants
        ):
            problems.append(f"{where}.variants: нужен непустой список строк")
            variants = []

        stops = direction.get("stops")
        if not isinstance(stops, list) or not stops:
            problems.append(f"{where}.stops: нужен непустой список")
            continue

        names = []
        for stop_index, stop in enumerate(stops):
            sw = f"{where}.stops[{stop_index}]"
            if not isinstance(stop, dict):
                problems.append(f"{sw}: ожидается объект")
                continue
            name = stop.get("name")
            if not isinstance(name, str) or not name.strip():
                problems.append(f"{sw}.name: нужна непустая строка")
                continue
            name = name.strip()
            names.append(name)

            times = stop.get("times")
            if not isinstance(times, list) or not times or not all(
                isinstance(t, str) and TIME_RE.match(t.strip()) for t in times
            ):
                problems.append(f"{sw} ({name}).times: список времён вида 6:50")
                continue
            if variants and len(times) != len(variants):
                problems.append(
                    f"{sw} ({name}): {len(times)} времён, а карт в variants — {len(variants)}"
                )

            sid = slug(name)
            other = slug_owner.get(sid)
            if other is not None and other != name:
                problems.append(
                    f"{sw}: «{name}» и «{other}» дают одинаковый id «{sid}» — "
                    "переименуй одну из остановок"
                )
            slug_owner[sid] = name

        if len(set(names)) != len(names):
            problems.append(f"{where}: повторяющиеся названия остановок")

    if problems:
        raise SourceError(f"ошибки в {SOURCE}:\n  " + "\n  ".join(problems))


def load_source() -> dict:
    if not SOURCE.exists():
        raise SourceError(f"нет файла {SOURCE}")
    try:
        doc = json.loads(SOURCE.read_text(encoding="utf-8"))
    except json.JSONDecodeError as e:
        raise SourceError(f"{SOURCE}: невалидный JSON: {e}") from e
    if not isinstance(doc, dict):
        raise SourceError(f"{SOURCE}: ожидается объект JSON")
    validate_source(doc)
    return doc


def build_direction(direction: dict, problems: list) -> dict:
    did = direction["id"]
    name = direction["name"]
    src = direction["source"]
    variants = [v.strip() for v in direction["variants"]]
    rows = [
        (s["name"].strip(), [t.strip() for t in s["times"]])
        for s in direction["stops"]
    ]
    stop_names = [r[0] for r in rows]

    n = len(variants)
    # trips: transpose rows -> columns
    trips = []
    for j in range(n):
        times = [to_hhmm(rows[i][1][j]) for i in range(len(rows))]
        mins = [to_min(t) for t in times]
        # monotonicity
        for k in range(1, len(mins)):
            if mins[k] <= mins[k - 1]:
                problems.append(
                    f"{did}: trip {times[0]} not increasing at "
                    f"{stop_names[k - 1]} {times[k - 1]} -> {stop_names[k]} {times[k]}"
                )
        trips.append({
            "id": f"{variants[j]}-{times[0].replace(':', '')}",
            "variant": variants[j],
            "departure": times[0],
            "arrival": times[-1],
            "durationMinutes": mins[-1] - mins[0],
            "times": times,
        })

    # per-leg consistency across trips (catches transcription typos)
    for k in range(1, len(rows)):
        durs = [to_min(t["times"][k]) - to_min(t["times"][k - 1]) for t in trips]
        med = statistics.median(durs)
        lo, hi = min(durs), max(durs)
        bad = [t["times"][0] for t, d in zip(trips, durs) if abs(d - med) > 1]
        if bad:
            problems.append(
                f"{did}: leg '{stop_names[k-1]} -> {stop_names[k]}' median {med} min, "
                f"outliers {lo}..{hi} in trips {bad}"
            )

    trips_sorted = sorted(trips, key=lambda t: to_min(t["departure"]))
    return {
        "id": did,
        "name": name,
        "source": src,
        "stops": [{"id": slug(s), "name": s, **_coords(slug(s), did)} for s in stop_names],
        "trips": trips_sorted,
    }


def build_stop_registry(directions: list[dict]) -> dict:
    """Общий справочник остановок в порядке первого появления.

    Канонической точкой считается первое направление, где у остановки есть
    координаты (у разных направлений — разные стороны дороги).
    """
    stops: dict[str, dict] = {}
    for direction in directions:
        for stop in direction["stops"]:
            if stop["id"] in stops:
                continue
            entry = {"id": stop["id"], "name": stop["name"]}
            for candidate in directions:
                matched = next(
                    (s for s in candidate["stops"] if s["id"] == stop["id"] and "lat" in s),
                    None,
                )
                if matched is None:
                    continue
                for key in ("lat", "lon", "osm", "source"):
                    if key in matched:
                        entry[key] = matched[key]
                if "osm" in matched:
                    point = GEO.get(stop["id"], {}).get("points", {}).get(candidate["id"], {})
                    entry["osmName"] = point.get("osmName")
                    entry["osmRef"] = point.get("osmRef")
                break
            stops[stop["id"]] = entry
    return stops


def unique_stops_per_direction(directions: list[dict]) -> dict[str, list[str]]:
    name_sets = {d["id"]: {s["name"] for s in d["stops"]} for d in directions}
    result = {}
    for did, names in name_sets.items():
        others = set().union(*(n for other, n in name_sets.items() if other != did))
        result[did] = sorted(names - others)
    return result


def main() -> int:
    try:
        source = load_source()
    except SourceError as e:
        print(e, file=sys.stderr)
        return 1

    problems: list[str] = []
    directions = [build_direction(d, problems) for d in source["directions"]]
    stops = build_stop_registry(directions)
    only_in = unique_stops_per_direction(directions)

    meta_in = source["meta"]
    doc = {
        "schemaVersion": 1,
        "meta": {
            "title": meta_in["title"],
            "recognizedFrom": [d["source"] for d in source["directions"]],
            "recognizedAt": meta_in["recognizedAt"],
            "updated": meta_in["updated"],
            "timeFormat": meta_in["timeFormat"],
            "days": meta_in["days"],
            "notes": list(meta_in["notes"]),
            "directionNote": {"onlyIn": only_in},
        },
        "stops": stops,
        "directions": directions,
    }

    if GEO:
        snapshot = None
        if OSM_DUMP.exists():
            snapshot = json.loads(OSM_DUMP.read_text(encoding="utf-8")).get("osm3s", {}).get("timestamp_osm_base")
        missing = [s["name"] for s in stops.values() if "lat" not in s]
        doc["meta"]["geocoding"] = {
            "source": "OpenStreetMap",
            "license": "© OpenStreetMap contributors, ODbL 1.0",
            "overpassSnapshot": snapshot,
            "method": "остановки найдены в OSM сопоставлением названий и выбором точки, "
                      "лежащей на траектории маршрута (динамическое программирование по всей "
                      "последовательности), затем — точка нужной стороны дороги для каждого "
                      "направления",
            "caveat": "координаты — точки остановок OSM (платформа/stop_position); "
                      "расхождение между сторонами дороги обычно 20–100 м, поэтому для "
                      "поиска ближайшей остановки годится любая из них",
            "stopsWithoutCoordinates": missing,
        }
        if HAND_EDITED:
            doc["meta"]["geocoding"]["manualCorrections"] = sum(len(v) for v in HAND_EDITED.values())
            doc["meta"]["geocoding"]["manualCorrectionsNote"] = (
                "часть точек поправлена вручную в редакторе координат; у них не заполняется "
                "поле osm, потому что координата больше не совпадает с OSM-нодой"
            )

    text = json.dumps(doc, ensure_ascii=False, indent=2) + "\n"
    OUT.write_text(text, encoding="utf-8")
    if APP_ASSETS.is_dir():
        (APP_ASSETS / "schedule.json").write_text(text, encoding="utf-8")

    # --- report ---------------------------------------------------------------
    print(f"stops: {len(stops)}   directions: {len(directions)}")
    for d in directions:
        print(f"\n{d['name']}: {len(d['trips'])} rejsov, {len(d['stops'])} ostanovok")
        for variant in sorted({t["variant"] for t in d["trips"]}):
            trips = [t for t in d["trips"] if t["variant"] == variant]
            print(
                f"  variant {variant}: {len(trips)} rejsov, "
                f"{trips[0]['departure']}..{trips[-1]['departure']}, "
                f"{d['stops'][0]['name']}->{d['stops'][-1]['name']} "
                f"{min(t['durationMinutes'] for t in trips)}-"
                f"{max(t['durationMinutes'] for t in trips)} min"
            )
    for did, names in only_in.items():
        print(f"\nonly in {did}: {names}")

    if problems:
        print("\nPROBLEMS:")
        for p in problems:
            print("  ", p)
    else:
        print("\nno consistency problems found")
    print(f"\nwritten: {OUT}")


if __name__ == "__main__":
    sys.exit(main())
