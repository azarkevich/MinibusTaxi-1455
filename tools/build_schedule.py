"""Build schedule.json for the Chertyazh - Velikiy Les marshrutka from the
two photographed timetable tables.

Transcription is kept in one place (RAW_* below), everything else
(ids, validation, JSON layout) is derived.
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
OUT = DATA_DIR / "schedule.json"
APP_ASSETS = PROJECT / "app" / "src" / "main" / "assets"

# --- handwritten transcription -------------------------------------------------
# "<stop>|<HH:MM> <HH:MM> ..." — one line per stop, columns aligned with HEADER.

A_HEADER = "1 3 1 3 1 3 1 3 1 3 1 3 1 3 1"   # Chertyaz -> Velikiy Les
A_ROWS = """
Чертяж|6:50 7:50 8:45 9:50 10:50 11:55 13:00 14:00 15:00 16:00 16:55 18:00 19:05 20:05 21:05
Центральная|6:51 7:51 8:46 9:51 10:51 11:56 13:01 14:01 15:01 16:01 16:56 18:01 19:06 20:06 21:06
Поворот на Вербицкие|6:54 7:54 8:49 9:54 10:54 11:59 13:04 14:04 15:04 16:04 16:59 18:04 19:09 20:09 21:09
Зеленый Бор|6:57 7:57 8:52 9:57 10:57 12:02 13:07 14:07 15:07 16:07 17:02 18:07 19:12 20:12 21:12
аг. Лесной|6:59 7:59 8:54 9:59 10:59 12:04 13:09 14:09 15:09 16:09 17:04 18:09 19:14 20:14 21:14
Березовая Роща|7:00 8:00 8:55 10:00 11:00 12:05 13:10 14:10 15:10 16:10 17:05 18:10 19:15 20:15 21:15
Районная больница|7:01 8:01 8:56 10:01 11:01 12:06 13:11 14:11 15:11 16:11 17:06 18:11 19:16 20:16 21:16
Учебное хозяйство|7:02 8:02 8:57 10:02 11:02 12:07 13:12 14:12 15:12 16:12 17:07 18:12 19:17 20:17 21:17
Боровляны-6|7:03 8:03 8:58 10:03 11:03 12:08 13:13 14:13 15:13 16:13 17:08 18:13 19:18 20:18 21:18
Боровляны-2|7:04 8:04 8:59 10:04 11:04 12:09 13:14 14:14 15:14 16:14 17:09 18:14 19:19 20:19 21:19
Боровая|7:06 8:06 9:01 10:06 11:06 12:11 13:16 14:16 15:16 16:16 17:11 18:16 19:21 20:21 21:21
Экспоцентр|7:07 8:07 9:02 10:07 11:07 12:12 13:17 14:17 15:17 16:17 17:12 18:17 19:22 20:22 21:22
Карбышева|7:08 8:08 9:03 10:08 11:08 12:13 13:18 14:18 15:18 16:18 17:13 18:18 19:23 20:23 21:23
Логойский тракт|7:09 8:09 9:04 10:09 11:09 12:14 13:19 14:19 15:19 16:19 17:14 18:19 19:24 20:24 21:24
Широкая|7:10 8:10 9:05 10:10 11:10 12:15 13:20 14:20 15:20 16:20 17:15 18:20 19:25 20:25 21:25
Полиграфическая|7:11 8:11 9:06 10:11 11:11 12:16 13:21 14:21 15:21 16:21 17:16 18:21 19:26 20:26 21:26
Севастопольская|7:12 8:12 9:07 10:12 11:12 12:17 13:22 14:22 15:22 16:22 17:17 18:22 19:27 20:27 21:27
Якуба Коласа|7:14 8:14 9:09 10:14 11:14 12:19 13:24 14:24 15:24 16:24 17:19 18:24 19:29 20:29 21:29
Кнорина|7:15 8:15 9:10 10:15 11:15 12:20 13:25 14:25 15:25 16:25 17:20 18:25 19:30 20:30 21:30
Короленко|7:16 8:16 9:11 10:16 11:16 12:21 13:26 14:26 15:26 16:26 17:21 18:26 19:31 20:31 21:31
Кедышко|7:19 8:19 9:14 10:19 11:19 12:24 13:29 14:29 15:29 16:29 17:24 18:29 19:34 20:34 21:34
ст.м. Московская|7:20 8:20 9:15 10:20 11:20 12:25 13:30 14:30 15:30 16:30 17:25 18:30 19:35 20:35 21:35
Обсерватория|7:21 8:21 9:16 10:21 11:21 12:26 13:31 14:31 15:31 16:31 17:26 18:31 19:36 20:36 21:36
Национальная Библиотека|7:22 8:22 9:17 10:22 11:22 12:27 13:32 14:32 15:32 16:32 17:27 18:32 19:37 20:37 21:37
Ст. м Восток|7:23 8:23 9:18 10:23 11:23 12:28 13:33 14:33 15:33 16:33 17:28 18:33 19:38 20:38 21:38
Ст м Борисовский тракт|7:24 8:24 9:19 10:24 11:24 12:29 13:34 14:34 15:34 16:34 17:29 18:34 19:39 20:39 21:39
Ст.м Уручье|7:26 8:26 9:21 10:26 11:26 12:31 13:36 14:36 15:36 16:36 17:31 18:36 19:41 20:41 21:41
Острошицкая|7:27 8:27 9:22 10:27 11:27 12:32 13:37 14:37 15:37 16:37 17:32 18:37 19:42 20:42 21:42
Рынок "Уручье-3"|7:29 8:29 9:24 10:29 11:29 12:34 13:39 14:39 15:39 16:39 17:34 18:39 19:44 20:44 21:44
Почтовая|7:30 8:30 9:25 10:30 11:30 12:35 13:40 14:40 15:40 16:40 17:35 18:40 19:45 20:45 21:45
Дом офицеров|7:31 8:31 9:26 10:31 11:31 12:36 13:41 14:41 15:41 16:41 17:36 18:41 19:46 20:46 21:46
Пономарева|7:32 8:32 9:27 10:32 11:32 12:37 13:42 14:42 15:42 16:42 17:37 18:42 19:47 20:47 21:47
50 лет Победы|7:33 8:33 9:28 10:33 11:33 12:38 13:43 14:43 15:43 16:43 17:38 18:43 19:48 20:48 21:48
Курсанта Гвишиани|7:34 8:34 9:29 10:34 11:34 12:39 13:44 14:44 15:44 16:44 17:39 18:44 19:49 20:49 21:49
Танковая|7:35 8:35 9:30 10:35 11:35 12:40 13:45 14:45 15:45 16:45 17:40 18:45 19:50 20:50 21:50
Рогачевская|7:37 8:37 9:32 10:37 11:37 12:42 13:47 14:47 15:47 16:47 17:42 18:47 19:52 20:52 21:52
Великий Лес|7:39 8:39 9:34 10:39 11:39 12:44 13:49 14:49 15:49 16:49 17:44 18:49 19:54 20:54 21:54
"""

B_HEADER = "3 1 3 1 3 1 3 1 3 1 3 1 3 1 3"   # Velikiy Les -> Chertyaz
B_ROWS = """
Великий Лес|6:45 7:45 8:45 9:45 11:00 12:00 12:50 14:00 15:00 16:00 17:00 17:55 19:10 20:10 21:10
Пономарева|6:46 7:46 8:46 9:46 11:01 12:01 12:51 14:01 15:01 16:01 17:01 17:56 19:11 20:11 21:11
Водолазского|6:47 7:47 8:47 9:47 11:02 12:02 12:52 14:02 15:02 16:02 17:02 17:57 19:12 20:12 21:12
Почтовая|6:49 7:49 8:49 9:49 11:04 12:04 12:54 14:04 15:04 16:04 17:04 17:59 19:14 20:14 21:14
Рынок "Уручье-3"|6:50 7:50 8:50 9:50 11:05 12:05 12:55 14:05 15:05 16:05 17:05 18:00 19:15 20:15 21:15
Острошицкая|6:52 7:52 8:52 9:52 11:07 12:07 12:57 14:07 15:07 16:07 17:07 18:02 19:17 20:17 21:17
Ст.м Уручье|6:53 7:53 8:53 9:53 11:08 12:08 12:58 14:08 15:08 16:08 17:08 18:03 19:18 20:18 21:18
Ст м Борисовский тракт|6:56 7:56 8:56 9:56 11:11 12:11 13:01 14:11 15:11 16:11 17:11 18:06 19:21 20:21 21:21
Ст. м Восток|6:58 7:58 8:58 9:58 11:13 12:13 13:03 14:13 15:13 16:13 17:13 18:08 19:23 20:23 21:23
Национальная Библиотека|6:59 7:59 8:59 9:59 11:14 12:14 13:04 14:14 15:14 16:14 17:14 18:09 19:24 20:24 21:24
Обсерватория|7:00 8:00 9:00 10:00 11:15 12:15 13:05 14:15 15:15 16:15 17:15 18:10 19:25 20:25 21:25
ст.м. Московская|7:02 8:02 9:02 10:02 11:17 12:17 13:07 14:17 15:17 16:17 17:17 18:12 19:27 20:27 21:27
Кедышко|7:03 8:03 9:03 10:03 11:18 12:18 13:08 14:18 15:18 16:18 17:18 18:13 19:28 20:28 21:28
Короленко|7:04 8:04 9:04 10:04 11:19 12:19 13:09 14:19 15:19 16:19 17:19 18:14 19:29 20:29 21:29
Кнорина|7:05 8:05 9:05 10:05 11:20 12:20 13:10 14:20 15:20 16:20 17:20 18:15 19:30 20:30 21:30
Якуба Коласа|7:07 8:07 9:07 10:07 11:22 12:22 13:12 14:22 15:22 16:22 17:22 18:17 19:32 20:32 21:32
Севастопольская|7:08 8:08 9:08 10:08 11:23 12:23 13:13 14:23 15:23 16:23 17:23 18:18 19:33 20:33 21:33
Полиграфическая|7:09 8:09 9:09 10:09 11:24 12:24 13:14 14:24 15:24 16:24 17:24 18:19 19:34 20:34 21:34
Калиновского|7:10 8:10 9:10 10:10 11:25 12:25 13:15 14:25 15:25 16:25 17:25 18:20 19:35 20:35 21:35
Карбышева|7:11 8:11 9:11 10:11 11:26 12:26 13:16 14:26 15:26 16:26 17:26 18:21 19:36 20:36 21:36
Экспоцентр|7:12 8:12 9:12 10:12 11:27 12:27 13:17 14:27 15:27 16:27 17:27 18:22 19:37 20:37 21:37
Боровая|7:13 8:13 9:13 10:13 11:28 12:28 13:18 14:28 15:28 16:28 17:28 18:23 19:38 20:38 21:38
Боровляны-2|7:15 8:15 9:15 10:15 11:30 12:30 13:20 14:30 15:30 16:30 17:30 18:25 19:40 20:40 21:40
Боровляны-6|7:16 8:16 9:16 10:16 11:31 12:31 13:21 14:31 15:31 16:31 17:31 18:26 19:41 20:41 21:41
Учебное хозяйство|7:17 8:17 9:17 10:17 11:32 12:32 13:22 14:32 15:32 16:32 17:32 18:27 19:42 20:42 21:42
Районная больница|7:18 8:18 9:18 10:18 11:33 12:33 13:23 14:33 15:33 16:33 17:33 18:28 19:43 20:43 21:43
Госпиталь инвалидов ВОВ|7:20 8:20 9:20 10:20 11:35 12:35 13:25 14:35 15:35 16:35 17:35 18:30 19:45 20:45 21:45
Областная больница|7:21 8:21 9:21 10:21 11:36 12:36 13:26 14:36 15:36 16:36 17:36 18:31 19:46 20:46 21:46
аг. Лесной|7:22 8:22 9:22 10:22 11:37 12:37 13:27 14:37 15:37 16:37 17:37 18:32 19:47 20:47 21:47
Зеленый Бор|7:25 8:25 9:25 10:25 11:40 12:40 13:30 14:40 15:40 16:40 17:40 18:35 19:50 20:50 21:50
Центральная|7:34 8:34 9:34 10:34 11:49 12:49 13:39 14:49 15:49 16:49 17:49 18:44 19:59 20:59 21:59
Чертяж|7:35 8:35 9:35 10:35 11:50 12:50 13:40 14:50 15:50 16:50 17:50 18:45 20:00 21:00 22:00
"""

SRC_A = "viber_image_2026-04-26_14-14-43-292.jpg"
SRC_B = "viber_image_2026-04-26_14-14-43-511.jpg"

# Версия содержимого расписания. Повышать на 1 при каждой правке таблицы:
# приложение сравнивает её с version.json на Firebase Hosting и скачивает
# большой файл, только если там версия выше. После повышения — пересобрать
# (этот скрипт) и опубликовать (tools/publish_schedule.py).
REVISION = 1

# --- helpers -------------------------------------------------------------------

TRANSLIT = {
    "а": "a", "б": "b", "в": "v", "г": "g", "д": "d", "е": "e", "ё": "e",
    "ж": "zh", "з": "z", "и": "i", "й": "y", "к": "k", "л": "l", "м": "m",
    "н": "n", "о": "o", "п": "p", "р": "r", "с": "s", "т": "t", "у": "u",
    "ф": "f", "х": "h", "ц": "c", "ч": "ch", "ш": "sh", "щ": "sch",
    "ъ": "", "ы": "y", "ь": "", "э": "e", "ю": "yu", "я": "ya",
}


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


TOOLS = Path(__file__).resolve().parent
GEO_PATH = TOOLS / "stop_coords.json"
OVERRIDES_PATH = TOOLS / "stop_overrides.json"
OSM_DUMP = TOOLS / "osm_bus_stops.json"
GEO = json.loads(GEO_PATH.read_text(encoding="utf-8")) if GEO_PATH.exists() else {}
HAND_EDITED = (
    json.loads(OVERRIDES_PATH.read_text(encoding="utf-8")).get("stops", {})
    if OVERRIDES_PATH.exists() else {}
)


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


def parse(rows_text: str):
    rows = []
    for line in rows_text.strip().splitlines():
        line = line.strip()
        if not line:
            continue
        name, times = line.split("|")
        rows.append((name.strip(), times.split()))
    return rows


def parse_header(h: str):
    return h.split()


def build_direction(did, name, rows_text, header, src, problems):
    rows = parse(rows_text)
    variants = parse_header(header)
    stop_names = [r[0] for r in rows]

    for stop, times in rows:
        if len(times) != len(variants):
            problems.append(f"{did}: '{stop}' has {len(times)} times, expected {len(variants)}")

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
    leg_report = []
    for k in range(1, len(rows)):
        durs = [to_min(t["times"][k]) - to_min(t["times"][k - 1]) for t in trips]
        med = statistics.median(durs)
        lo, hi = min(durs), max(durs)
        bad = [t["times"][0] for t, d in zip(trips, durs) if abs(d - med) > 1]
        leg_report.append((f"{stop_names[k-1]} -> {stop_names[k]}", med, lo, hi, bad))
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
    }, variants, leg_report


def main():
    problems = []
    dir_a, var_a, legs_a = build_direction(
        "chertyazh-to-velikiy-les", "Чертяж → Великий Лес", A_ROWS, A_HEADER, SRC_A, problems)
    dir_b, var_b, legs_b = build_direction(
        "velikiy-les-to-chertyazh", "Великий Лес → Чертяж", B_ROWS, B_HEADER, SRC_B, problems)

    # global stop registry, keeping first-seen order; report stops unique to a direction
    stops = {}
    for d in (dir_a, dir_b):
        for s in d["stops"]:
            if s["id"] in stops:
                continue
            entry = {"id": s["id"], "name": s["name"]}
            for dd in (dir_a, dir_b):                       # canonical point = first direction
                matched = None
                for st in dd["stops"]:
                    if st["id"] == s["id"] and "lat" in st:
                        matched = st
                        break
                if matched is None:
                    continue
                for k in ("lat", "lon", "osm", "source"):
                    if k in matched:
                        entry[k] = matched[k]
                if "osm" in matched:
                    gp = GEO.get(s["id"], {}).get("points", {}).get(dd["id"], {})
                    entry["osmName"] = gp.get("osmName")
                    entry["osmRef"] = gp.get("osmRef")
                break
            stops[s["id"]] = entry
    only_a = {s["name"] for s in dir_a["stops"]} - {s["name"] for s in dir_b["stops"]}
    only_b = {s["name"] for s in dir_b["stops"]} - {s["name"] for s in dir_a["stops"]}

    doc = {
        "schemaVersion": 1,
        "revision": REVISION,
        "meta": {
            "title": "Маршрутка Чертяж — Великий Лес (Минск / Боровляны)",
            "recognizedFrom": [SRC_A, SRC_B],
            "recognizedAt": "2026-11-26",
            "timeFormat": "HH:MM, локальное время, 24h",
            "days": None,
            "notes": [
                "'1' и '3' — это номера карт (машин), работающих на маршруте",
            ],
            "directionNote": {
                "onlyInChertyazhToVelikiyLes": sorted(only_a),
                "onlyInVelikiyLesToChertyazh": sorted(only_b),
            },
        },
        "stops": stops,
        "directions": [dir_a, dir_b],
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
    print(f"stops: {len(stops)}   directions: 2")
    for d in (dir_a, dir_b):
        v1 = [t for t in d["trips"] if t["variant"] == "1"]
        v3 = [t for t in d["trips"] if t["variant"] == "3"]
        print(f"\n{d['name']}: {len(d['trips'])} rejsov, {len(d['stops'])} ostanovok")
        print(f"  variant 1: {len(v1)} rejsov, {v1[0]['departure']}..{v1[-1]['departure']}, "
              f"{d['stops'][0]['name']}->{d['stops'][-1]['name']} "
              f"{min(t['durationMinutes'] for t in v1)}-{max(t['durationMinutes'] for t in v1)} min")
        print(f"  variant 3: {len(v3)} rejsov, {v3[0]['departure']}..{v3[-1]['departure']}, "
              f"{min(t['durationMinutes'] for t in v3)}-{max(t['durationMinutes'] for t in v3)} min")
    print(f"\nonly in A: {sorted(only_a)}")
    print(f"only in B: {sorted(only_b)}")

    if problems:
        print("\nPROBLEMS:")
        for p in problems:
            print("  ", p)
    else:
        print("\nno consistency problems found")
    print(f"\nwritten: {OUT}")


if __name__ == "__main__":
    sys.exit(main())
