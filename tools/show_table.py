"""Показать data/source/timetable.json таблицей — для сверки с фотографией.

Только чтение, ничего не пишет. Стандартная библиотека, без зависимостей.
"""

import json
import sys
from pathlib import Path

# Консоль Windows с однобайтовой кодировкой не должна ронять печать.
for _stream in (sys.stdout, sys.stderr):
    if hasattr(_stream, "reconfigure"):
        _stream.reconfigure(errors="replace")

SOURCE = Path(__file__).resolve().parent.parent / "data" / "source" / "timetable.json"


def main() -> int:
    doc = json.loads(SOURCE.read_text(encoding="utf-8"))
    meta = doc.get("meta", {})

    print(meta.get("title", ""))
    print(f"обновлено: {meta.get('updated')}")

    for direction in doc["directions"]:
        print()
        print(direction["name"])
        if direction.get("source"):
            print(f"  источник: {direction['source']}")

        width = max(len(s["name"]) for s in direction["stops"]) + 2
        print(" " * width + " ".join(f"{v:>5}" for v in direction["variants"]))
        for stop in direction["stops"]:
            times = " ".join(f"{t:>5}" for t in stop["times"])
            print(f"{stop['name']:<{width}}{times}")
    return 0


if __name__ == "__main__":
    sys.exit(main())
