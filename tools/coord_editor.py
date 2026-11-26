"""Interactive stop-coordinate editor.

Serves a Leaflet page on 127.0.0.1. Every marker is draggable: dropping it
POSTs the new coordinates, which land in tools/stop_overrides.json.
Run tools/build_schedule.py afterwards to push them into schedule.json
and the app assets.

Stops of each direction are joined by a polyline in travel order (solid blue
one way, dashed orange the other), so it is visible which stop follows which;
the line follows a marker while it is dragged.

Usage:  python tools/coord_editor.py [port]
"""

import json
import sys
import webbrowser
from datetime import datetime
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
from pathlib import Path

TOOLS = Path(__file__).parent
PROJECT = TOOLS.parent
SCHEDULE = PROJECT / "data" / "schedule.json"
OVERRIDES = TOOLS / "stop_overrides.json"

COLORS = ["#1f5fa8", "#d97706"]


def load_points(state):
    """Точки для страницы: координаты из schedule.json с наложенными правками.

    `base` — координата из schedule.json без правки: на неё возвращает кнопка
    «сбросить». `order` — место остановки в направлении, по нему строится
    порядок линии и подписи.
    """
    sched = json.loads(SCHEDULE.read_text(encoding="utf-8"))
    points = []
    for di, direction in enumerate(sched["directions"]):
        stops = direction["stops"]
        for order, stop in enumerate(stops, 1):
            if stop.get("lat") is None or stop.get("lon") is None:
                continue
            override = state["stops"].get(stop["id"], {}).get(direction["id"])
            points.append({
                "key": f"{stop['id']}|{direction['id']}",
                "name": stop["name"],
                "dirId": direction["id"],
                "dirName": direction["name"],
                "di": di,
                "order": order,
                "total": len(stops),
                "lat": override["lat"] if override else stop["lat"],
                "lon": override["lon"] if override else stop["lon"],
                "base": [stop["lat"], stop["lon"]],
                "color": COLORS[di % len(COLORS)],
            })
    return points


def load_overrides():
    if OVERRIDES.exists():
        return json.loads(OVERRIDES.read_text(encoding="utf-8"))
    return {"editedAt": None, "stops": {}}


def save_overrides(state):
    state["editedAt"] = datetime.now().isoformat(timespec="seconds")
    tmp = OVERRIDES.with_suffix(".tmp")
    tmp.write_text(json.dumps(state, ensure_ascii=False, indent=1), encoding="utf-8")
    tmp.replace(OVERRIDES)


def count_overrides(state):
    return sum(len(v) for v in state["stops"].values())


HTML = """<!doctype html>
<html lang="ru">
<head>
<meta charset="utf-8">
<meta name="viewport" content="width=device-width, initial-scale=1">
<title>Редактор координат — MinibusTaxi-1455</title>
<link rel="stylesheet" href="https://unpkg.com/leaflet@1.9.4/dist/leaflet.css">
<style>
  html, body { margin: 0; height: 100%; font: 14px/1.4 system-ui, -apple-system, Segoe UI, Roboto, sans-serif; }
  #map { position: absolute; inset: 0; }
  #panel {
    position: absolute; z-index: 1000; top: 12px; left: 12px; width: 300px; max-height: 80%;
    overflow: auto; background: rgba(255,255,255,.96); border-radius: 10px; padding: 12px 14px;
    box-shadow: 0 2px 14px rgba(0,0,0,.2);
  }
  #panel h1 { font-size: 15px; margin: 0 0 6px; }
  #panel p { margin: 6px 0; color: #333; font-size: 13px; }
  #status { margin-top: 8px; font-size: 12px; color: #555; min-height: 16px; }
  #status.ok { color: #15803d; }
  #status.err { color: #b91c1c; }
  .edited { border-top: 1px solid #e5e7eb; margin-top: 10px; padding-top: 8px; font-size: 12px; }
  .edited b { font-size: 12px; }
  .edited div { display: flex; gap: 6px; padding: 2px 0; }
  .edited .nm { flex: 1; }
  .edited button { border: 0; background: none; color: #b91c1c; cursor: pointer; font-size: 12px; }
  .dot {
    width: 18px; height: 18px; border-radius: 50%; background: #fff;
    border: 3px solid var(--c); box-sizing: border-box; cursor: grab;
    box-shadow: 0 1px 4px rgba(0,0,0,.35);
  }
  .dot:hover { transform: scale(1.15); }
  .chk { display: flex; align-items: center; gap: 6px; margin: 8px 0 0; font-size: 13px; cursor: pointer; }
  .chk input { margin: 0; }
  .legend { border-top: 1px solid #e5e7eb; margin-top: 10px; padding-top: 8px; font-size: 12px; }
  .legend div { display: flex; align-items: center; gap: 6px; padding: 1px 0; }
  .legend .sw { width: 22px; height: 0; border-top: 3px solid var(--c); flex: none; }
  .legend .sw.dash { border-top-style: dashed; }
  .legend .nm { flex: 1; }
  .legend .muted { color: #888; }
  .leaflet-tooltip.num {
    background: none; border: 0; box-shadow: none; padding: 0; white-space: nowrap;
    font: 700 11px/1 system-ui, -apple-system, Segoe UI, Roboto, sans-serif;
    text-shadow: 0 0 2px #fff, 0 0 2px #fff, 0 0 3px #fff, 0 0 3px #fff;
  }
  .leaflet-tooltip.num::before { display: none; }
  .leaflet-popup-content { margin: 10px 12px; font-size: 13px; }
  .pop b { font-size: 14px; }
  .pop .coords { color: #666; font-size: 12px; }
  .pop button { margin-top: 6px; border: 1px solid #d1d5db; background: #f9fafb;
                border-radius: 6px; padding: 3px 8px; font-size: 12px; cursor: pointer; }
</style>
</head>
<body>
<div id="map"></div>
<div id="panel">
  <h1>Редактор координат</h1>
  <p>Перетащите маркер туда, где остановка на самом деле. Отпустите — координата
     сразу сохранится в <code>tools/stop_overrides.json</code>.</p>
  <p>Линия соединяет остановки по порядку следования и повторяет за маркером,
     пока вы его тащите. Если остановка есть в обе стороны, правьте каждый
     маркер отдельно.</p>
  <div class="legend" id="legend"></div>
  <label class="chk"><input type="checkbox" id="nums"> Номера остановок</label>
  <div id="status">изменено точек: <b id="count">0</b></div>
  <div class="edited" id="edited" hidden>
    <b>Изменённые</b>
    <div id="list"></div>
  </div>
</div>
<script src="https://unpkg.com/leaflet@1.9.4/dist/leaflet.js"></script>
<script>
const POINTS = __POINTS__;
const EDITED_NOW = new Set(__EDITED__);

const map = L.map('map', { zoomControl: true });
L.tileLayer('https://tile.openstreetmap.de/{z}/{x}/{y}.png', {
  maxZoom: 19,
  attribution: '&copy; <a href="https://www.openstreetmap.org/copyright">OpenStreetMap</a> contributors'
}).addTo(map);

// Остановки по направлениям, в порядке следования. Линия рисуется по этому
// порядку: соседние точки соединяются, поэтому видно, какая за какой идёт.
const DIRS = {};
POINTS.forEach(p => {
  const list = DIRS[p.dirId] || (DIRS[p.dirId] = []);
  p.lineIdx = list.length;
  list.push(p);
});

const lines = {};
Object.values(DIRS).forEach(list => {
  const first = list[0];
  lines[first.dirId] = L.polyline(list.map(p => [p.lat, p.lon]), {
    color: first.color,
    weight: 4,
    opacity: .9,
    dashArray: first.di === 1 ? '9 7' : null,
    lineJoin: 'round',
    interactive: false
  }).addTo(map);
});

// Легенда: цвет и стиль линии для каждого направления.
const legend = document.getElementById('legend');
Object.values(DIRS).forEach(list => {
  const first = list[0];
  const row = document.createElement('div');
  const sw = document.createElement('span');
  sw.className = first.di === 1 ? 'sw dash' : 'sw';
  sw.style.setProperty('--c', first.color);
  const name = document.createElement('span');
  name.className = 'nm';
  name.textContent = first.dirName;
  const count = document.createElement('span');
  count.className = 'muted';
  count.textContent = list.length + ' ост.';
  row.append(sw, name, count);
  legend.appendChild(row);
});

const markers = {};

function popupHtml(p) {
  return '<div class="pop"><b>' + p.name + '</b><br>' +
    '<span class="coords">' + p.dirName + ' · остановка ' + p.order + ' из ' + p.total + '</span><br>' +
    '<span class="coords coords-val">' + p.lat.toFixed(5) + ', ' + p.lon.toFixed(5) + '</span>' +
    '</div>';
}

// Переставляем вершину линии вслед за маркером.
function movePoint(p, lat, lon) {
  p.lat = lat;
  p.lon = lon;
  const pts = lines[p.dirId].getLatLngs();
  pts[p.lineIdx] = L.latLng(lat, lon);
  lines[p.dirId].setLatLngs(pts);
}

function setStatus(text, cls) {
  const el = document.getElementById('status');
  el.className = cls || '';
  el.querySelector('#count').textContent = EDITED_NOW.size;
  if (text) {
    const span = document.getElementById('msg') || document.createElement('span');
    span.id = 'msg';
    span.textContent = ' · ' + text;
    el.appendChild(span);
  }
}

function renderEdited() {
  const box = document.getElementById('edited');
  const list = document.getElementById('list');
  list.innerHTML = '';
  box.hidden = EDITED_NOW.size === 0;
  POINTS.filter(p => EDITED_NOW.has(p.key)).forEach(p => {
    const row = document.createElement('div');
    row.innerHTML = '<span class="nm">' + p.name + ' <span style="color:#888">(' +
      (p.dirId.indexOf('chertyazh-to') === 0 ? 'туда' : 'обратно') + ')</span></span>';
    const btn = document.createElement('button');
    btn.textContent = 'сбросить';
    btn.onclick = () => resetPoint(p).then(() => {
      const lat = p.base[0], lon = p.base[1];
      movePoint(p, lat, lon);
      markers[p.key].setLatLng([lat, lon]);
      EDITED_NOW.delete(p.key);
      renderEdited();
      setStatus('сброшено', 'ok');
    });
    row.appendChild(btn);
    list.appendChild(row);
  });
}

async function post(payload) {
  const r = await fetch('/save', {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify(payload)
  });
  if (!r.ok) throw new Error('HTTP ' + r.status);
  return r.json();
}

function savePoint(key, lat, lon) {
  return post({ key, lat, lon });
}

function resetPoint(p) {
  return post({ key: p.key, reset: true });
}

POINTS.forEach(p => {
  const icon = L.divIcon({
    className: '',
    html: '<div class="dot" style="--c:' + p.color + '"></div>',
    iconSize: [18, 18],
    iconAnchor: [9, 9]
  });
  const m = L.marker([p.lat, p.lon], { icon, draggable: true, title: p.name })
    .addTo(map)
    .bindPopup(() => popupHtml(p));
  markers[p.key] = m;

  // Пока маркер тащат, линия тянется за ним — сразу видно, где он в последовательности.
  m.on('drag', () => {
    const ll = m.getLatLng();
    movePoint(p, ll.lat, ll.lng);
  });

  m.on('dragend', async () => {
    const ll = m.getLatLng();
    const lat = Math.round(ll.lat * 1e6) / 1e6;
    const lon = Math.round(ll.lng * 1e6) / 1e6;
    m.setLatLng([lat, lon]);
    movePoint(p, lat, lon);
    try {
      await savePoint(p.key, lat, lon);
      EDITED_NOW.add(p.key);
      renderEdited();
      setStatus('сохранено', 'ok');
    } catch (e) {
      setStatus('не сохранилось: ' + e.message, 'err');
    }
  });
});

// Номера остановок в направлении: "туда" подписывается справа, "обратно" слева,
// чтобы у пары противоположных остановок подписи не наезжали друг на друга.
const numsBox = document.getElementById('nums');
function syncNumbers() {
  const wanted = numsBox.checked;
  POINTS.forEach(p => {
    const m = markers[p.key];
    if (wanted && !m.getTooltip()) {
      m.bindTooltip(
        '<span style="color:' + p.color + '">' + p.order + '</span>',
        {
          permanent: true, className: 'num', interactive: false,
          direction: p.di === 0 ? 'right' : 'left',
          offset: p.di === 0 ? [11, 0] : [-11, 0]
        }
      );
    } else if (!wanted && m.getTooltip()) {
      m.unbindTooltip();
    }
  });
}
numsBox.addEventListener('change', syncNumbers);

map.fitBounds(POINTS.map(p => [p.lat, p.lon]), { padding: [40, 40] });
setStatus('');
renderEdited();
syncNumbers();
</script>
</body>
</html>
"""


def build_page(points, state):
    edited = [f"{sid}|{did}" for sid, dirs in state["stops"].items() for did in dirs]
    html = (HTML
            .replace("__POINTS__", json.dumps(points, ensure_ascii=False))
            .replace("__EDITED__", json.dumps(edited, ensure_ascii=False)))
    return html.encode("utf-8")


def make_handler(state):
    class Handler(BaseHTTPRequestHandler):
        def log_message(self, fmt, *args):
            sys.stderr.write("%s - %s\n" % (self.address_string(), fmt % args))

        def do_GET(self):
            if self.path in ("/", "/index.html"):
                # Собираем страницу на каждый запрос: после F5 маркеры и линии
                # стоят там, куда их перетащили, а не там, где были при запуске.
                page = build_page(load_points(state), state)
                self.send_response(200)
                self.send_header("Content-Type", "text/html; charset=utf-8")
                self.send_header("Content-Length", str(len(page)))
                self.end_headers()
                self.wfile.write(page)
            elif self.path == "/favicon.ico":
                self.send_response(204)
                self.end_headers()
            else:
                self.send_error(404)

        def do_POST(self):
            if self.path != "/save":
                self.send_error(404)
                return
            key = "?"
            try:
                length = int(self.headers.get("Content-Length", 0))
                payload = json.loads(self.rfile.read(length) or b"{}")
                key = payload["key"]
                stop_id, dir_id = key.split("|", 1)

                if payload.get("reset"):
                    state["stops"].get(stop_id, {}).pop(dir_id, None)
                    if not state["stops"].get(stop_id):
                        state["stops"].pop(stop_id, None)
                else:
                    lat, lon = float(payload["lat"]), float(payload["lon"])
                    if not (-90 <= lat <= 90 and -180 <= lon <= 180):
                        raise ValueError("координаты вне допустимого диапазона")
                    state["stops"].setdefault(stop_id, {})[dir_id] = {
                        "lat": round(lat, 6), "lon": round(lon, 6)
                    }
                save_overrides(state)
                status, body = 200, {"ok": True, "total": count_overrides(state)}
            except Exception as e:  # noqa: BLE001 - редактор, важнее не упасть
                status, body = 400, {"ok": False, "error": str(e)}

            # Ответ отправляется уже после try: иначе сбой внутри (например, на
            # печати в консоль) уходил бы вторым ответом на тот же запрос.
            data = json.dumps(body).encode()
            self.send_response(status)
            self.send_header("Content-Type", "application/json")
            self.send_header("Content-Length", str(len(data)))
            self.end_headers()
            self.wfile.write(data)
            print(f"  {'сохранено' if status == 200 else 'ошибка'}: {key}")

    return Handler


def main():
    # Русский текст в логе не должен ронять редактор, если вывод перенаправлен
    # в файл с узкой кодировкой (Windows: cp1251/cp1252).
    if hasattr(sys.stdout, "reconfigure"):
        sys.stdout.reconfigure(encoding="utf-8", errors="replace")
    port = int(sys.argv[1]) if len(sys.argv) > 1 else 8765
    state = load_overrides()

    server = None
    for candidate in range(port, port + 10):
        try:
            server = ThreadingHTTPServer(("127.0.0.1", candidate), make_handler(state))
            port = candidate
            break
        except OSError:
            continue
    if server is None:
        sys.exit("не удалось занять порт")

    url = f"http://127.0.0.1:{port}/"
    print(f"Редактор координат: {url}")
    print(f"Точек на карте: {len(load_points(state))}; уже изменено: {count_overrides(state)}")
    print(f"Файл правок: {OVERRIDES}")
    print("Остановите: Ctrl+C (или TaskStop, если запущено фоновым процессом)")
    webbrowser.open(url)
    try:
        server.serve_forever()
    except KeyboardInterrupt:
        print("\nостановлено")


if __name__ == "__main__":
    main()
