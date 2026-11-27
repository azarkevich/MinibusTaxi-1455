"""Подготовить файлы расписания для Firebase Hosting.

Читает data/schedule.json и кладёт в firebase/hosting/ два файла:

  schedule.json  — сам файл, байт в байт как в data/;
  version.json   — манифест, который приложение проверяет при запуске:
                   {"hash": "<sha256>", "updated": "...", "file": "schedule.json"}.

Версии-числа нет: идентичность содержимого — это sha256 файла. Приложение
считает хэш своей копии и скачивает файл, только если хэши различаются.

Стандартная библиотека, без зависимостей.
"""

import hashlib
import json
import sys
from pathlib import Path

# Консоль Windows с однобайтовой кодировкой не должна ронять печать.
for _stream in (sys.stdout, sys.stderr):
    if hasattr(_stream, "reconfigure"):
        _stream.reconfigure(errors="replace")

PROJECT = Path(__file__).resolve().parent.parent
DATA = PROJECT / "data" / "schedule.json"
OUT_DIR = PROJECT / "firebase" / "hosting"
MANIFEST = OUT_DIR / "version.json"
SCHEDULE = OUT_DIR / "schedule.json"


def main() -> int:
    doc = json.loads(DATA.read_text(encoding="utf-8"))
    updated = (doc.get("meta") or {}).get("updated")
    if not isinstance(updated, str) or not updated.strip():
        print(
            f"{DATA}: нет meta.updated. Дата правки расписания задаётся "
            "в data/source/timetable.json (meta.updated) и переносится сюда "
            "при сборке.",
            file=sys.stderr,
        )
        return 1

    payload = DATA.read_bytes()
    digest = hashlib.sha256(payload).hexdigest()

    OUT_DIR.mkdir(parents=True, exist_ok=True)
    SCHEDULE.write_bytes(payload)
    manifest = {
        "hash": digest,
        "updated": updated,
        "file": SCHEDULE.name,
    }
    MANIFEST.write_text(
        json.dumps(manifest, ensure_ascii=False, indent=2) + "\n", encoding="utf-8"
    )

    print(f"hash:    {digest}")
    print(f"updated: {updated}")
    print(f"written: {SCHEDULE}")
    print(f"written: {MANIFEST}")
    print("\nдальше: firebase deploy --only hosting")
    return 0


if __name__ == "__main__":
    sys.exit(main())
