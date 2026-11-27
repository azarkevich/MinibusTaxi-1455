"""Подготовить файлы расписания для Firebase Hosting.

Читает data/schedule.json и кладёт в firebase/hosting/ два файла:

  schedule.json  — сам файл, байт в байт как в data/;
  version.json   — «маленький» манифест, который приложение проверяет
                   при запуске: {"version": N, "updated": "...", "sha256": ...}.

Приложение скачивает schedule.json, только если version больше сохранённой,
и сверяет sha256 из манифеста. После запуска скрипта — `firebase deploy
--only hosting` (см. README).

Стандартная библиотека, без зависимостей.
"""

import hashlib
import json
import sys
from datetime import date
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
    revision = doc.get("revision")
    if not isinstance(revision, int) or revision < 1:
        print(
            f"{DATA}: нет целого revision >= 1. "
            "Он задаётся константой REVISION в tools/build_schedule.py — "
            "пересобери расписание после правки.",
            file=sys.stderr,
        )
        return 1

    payload = DATA.read_bytes()
    digest = hashlib.sha256(payload).hexdigest()

    OUT_DIR.mkdir(parents=True, exist_ok=True)
    SCHEDULE.write_bytes(payload)
    manifest = {
        "version": revision,
        "updated": date.today().isoformat(),
        "sha256": digest,
        # имя файла, которое приложение скачает при смене версии
        "file": SCHEDULE.name,
    }
    MANIFEST.write_text(
        json.dumps(manifest, ensure_ascii=False, indent=2) + "\n", encoding="utf-8"
    )

    print(f"version: {revision}")
    print(f"sha256:  {digest}")
    print(f"written: {SCHEDULE}")
    print(f"written: {MANIFEST}")
    print("\nдальше: firebase deploy --only hosting")
    return 0


if __name__ == "__main__":
    sys.exit(main())
