"""Generate tools/map_check.html: Leaflet + OSM, stops of both directions.

Open the file in a browser (needs internet for map tiles). Regenerate after
any change to schedule.json.
"""

import json
from pathlib import Path

TOOLS = Path(__file__).parent
SCHEDULE = TOOLS.parent / "data" / "schedule.json"
OUT = TOOLS / "map_check.html"

COLORS = {
    "chertyazh-to-velikiy-les": "#1f5fa8",
    "velikiy-les-to-chertyazh": "#d97706",
}


def m(t):
    h, mm = t.split(":")
    return int(h) * 60 + int(mm)


def hav(a, b):
    import math
    p1, p2 = math.radians(a["lat"]), math.radians(b["lat"])
    h = math.sin((p2 - p1) / 2) ** 2 + math.cos(p1) * math.cos(p2) * math.sin(
        math.radians(b["lon"] - a["lon"]) / 2) ** 2
    return 2 * 6371000 * math.asin(math.sqrt(h))


def build():
    d = json.loads(SCHEDULE.read_text(encoding="utf-8"))
    out = []
    for dr in d["directions"]:
        stops = [s for s in dr["stops"] if "lat" in s]
        first = dr["trips"][0]
        times = first["times"]
        legs = []
        for i in range(len(dr["stops"])):
            if i == 0:
                legs.append(None)
                continue
            a, b = dr["stops"][i - 1], dr["stops"][i]
            if "lat" in a and "lat" in b:
                dist = hav(a, b)
                dt = m(times[i]) - m(times[i - 1])
                legs.append({"m": round(dist), "min": dt,
                             "kmh": round(dist / 1000 / (dt / 60)) if dt else None})
            else:
                legs.append(None)
        out.append({
            "id": dr["id"],
            "name": dr["name"],
            "color": COLORS.get(dr["id"], "#444"),
            "stops": [{
                "n": i + 1,
                "name": s["name"],
                "lat": s["lat"],
                "lon": s["lon"],
                "osm": s.get("osm"),
                "first": times[i],
                "leg": legs[i],
                "trips": len(dr["trips"]),
            } for i, s in enumerate(dr["stops"])],
            "tripsTotal": len(dr["trips"]),
        })
    return {"title": d["meta"]["title"], "snapshot": d["meta"].get("geocoding", {}).get("overpassSnapshot"),
            "directions": out}


HTML = """<!doctype html>
<html lang="ru">
<head>
<meta charset="utf-8">
<meta name="viewport" content="width=device-width, initial-scale=1">
<title>Проверка остановок — Чертяж / Великий Лес</title>
<link rel="stylesheet" href="https://unpkg.com/leaflet@1.9.4/dist/leaflet.css">
<style>
  html, body { margin: 0; height: 100%; font: 14px/1.4 system-ui, -apple-system, Segoe UI, Roboto, sans-serif; }
  #map { position: absolute; inset: 0; }
  #panel {
    position: absolute; z-index: 1000; bottom: 22px; left: 12px; max-width: 330px;
    background: rgba(255,255,255,.95); border-radius: 10px; padding: 12px 14px;
    box-shadow: 0 2px 12px rgba(0,0,0,.18);
  }
  #panel h1 { font-size: 15px; margin: 0 0 6px; }
  #panel .meta { color: #666; font-size: 12px; }
  #panel .hint { color: #444; font-size: 12px; margin-top: 6px; }
  .leaflet-popup-content { margin: 10px 12px; }
  .pop b { font-size: 14px; }
  .pop table { border-collapse: collapse; margin-top: 6px; font-size: 12px; }
  .pop td { padding: 1px 6px 1px 0; }
  .pop td.k { color: #666; }
  .bad { color: #b91c1c; font-weight: 600; }
</style>
</head>
<body>
<div id="map"></div>
<div id="panel">
  <h1>Остановки маршрута</h1>
  <div class="meta" id="meta"></div>
  <div class="hint">Клик по точке — номер остановки, время первого рейса и перегон.
    Пунктир — обратное направление. Подложку и направления можно переключать справа сверху.</div>
</div>
<script src="https://unpkg.com/leaflet@1.9.4/dist/leaflet.js"></script>
<script>
const DATA = __DATA__;

const map = L.map('map', { zoomControl: true });

// Подложки. Основной сервер OSM отдаёт 403 страницам, открытым с file://,
// поэтому по умолчанию используется немецкое зеркало.
const base = {
  'OSM (зеркало DE)': L.tileLayer('https://tile.openstreetmap.de/{z}/{x}/{y}.png', {
    maxZoom: 19,
    attribution: '&copy; <a href="https://www.openstreetmap.org/copyright">OpenStreetMap</a> contributors'
  }),
  'OpenStreetMap': L.tileLayer('https://tile.openstreetmap.org/{z}/{x}/{y}.png', {
    maxZoom: 19,
    attribution: '&copy; <a href="https://www.openstreetmap.org/copyright">OpenStreetMap</a> contributors'
  }),
  'Carto Voyager': L.tileLayer('https://basemaps.cartocdn.com/rastertiles/voyager/{z}/{x}/{y}.png', {
    maxZoom: 19,
    attribution: '&copy; OpenStreetMap contributors &copy; CARTO'
  })
};
base['OSM (зеркало DE)'].addTo(map);

document.getElementById('meta').textContent = 'данные OSM: ' + (DATA.snapshot || 'н/д');

const all = [];
const overlays = {};

DATA.directions.forEach(function (dir, di) {
  const pts = dir.stops.filter(s => s.lat != null);
  const layer = L.layerGroup();
  L.polyline(pts.map(s => [s.lat, s.lon]), {
    color: dir.color, weight: 3, opacity: .85,
    dashArray: di === 1 ? '8 6' : null
  }).addTo(layer);

  dir.stops.forEach(function (s) {
    if (s.lat == null) return;
    const isFirst = s.n === 1, isLast = s.n === dir.stops.length;
    const mk = L.circleMarker([s.lat, s.lon], {
      radius: isFirst || isLast ? 8 : 6,
      color: dir.color, weight: 2.5, fillColor: '#fff', fillOpacity: 1
    });
    let leg = '';
    if (s.leg) {
      const bad = s.leg.kmh != null && (s.leg.kmh > 70 || s.leg.kmh < 3);
      leg = '<tr><td class="k">перегон</td><td' + (bad ? ' class="bad"' : '') + '>' +
            (s.leg.m / 1000).toFixed(2) + ' км, ' + s.leg.min + ' мин' +
            (s.leg.kmh != null ? ', ' + s.leg.kmh + ' км/ч' : '') + '</td></tr>';
    }
    mk.bindPopup(
      '<div class="pop"><b>' + s.name + '</b><br>' +
      '<span style="color:#666">' + (di === 0 ? 'Чертяж → Великий Лес' : 'Великий Лес → Чертяж') +
      ' · остановка ' + s.n + ' из ' + dir.stops.length + '</span>' +
      '<table><tr><td class="k">первый рейс</td><td>' + s.first + '</td></tr>' + leg +
      '<tr><td class="k">координаты</td><td>' + s.lat.toFixed(5) + ', ' + s.lon.toFixed(5) + '</td></tr>' +
      '<tr><td class="k">OSM</td><td>' + (s.osm || '—') + '</td></tr></table></div>'
    );
    mk.bindTooltip(s.n + '. ' + s.name, { direction: 'top', offset: [0, -6] });
    mk.addTo(layer);
    all.push([s.lat, s.lon]);
  });

  layer.addTo(map);
  overlays['<span style="color:' + dir.color + '">■</span> ' + dir.name +
           ' <span style="color:#888">(' + dir.tripsTotal + ' рейсов)</span>'] = layer;
});

L.control.layers(base, overlays, { collapsed: false, position: 'topright' }).addTo(map);
map.fitBounds(all, { padding: [40, 40] });
</script>
</body>
</html>
"""


def main():
    data = build()
    html = HTML.replace("__DATA__", json.dumps(data, ensure_ascii=False))
    OUT.write_text(html, encoding="utf-8")
    n = sum(len(d["stops"]) for d in data["directions"])
    print(f"written {OUT} ({len(html)} chars, {n} stop entries)")


if __name__ == "__main__":
    main()
