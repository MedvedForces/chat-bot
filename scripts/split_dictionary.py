#!/usr/bin/env python3
"""Split a UTF-8, one-word-per-line dictionary into files by word length."""

import argparse
import re
from collections import defaultdict
from pathlib import Path


ROOT = Path(__file__).resolve().parents[1]


def split_dictionary(source: Path, output_dir: Path) -> dict[int, int]:
    grouped: dict[int, list[str]] = defaultdict(list)
    seen: set[str] = set()

    for line_number, line in enumerate(source.read_text(encoding="utf-8-sig").splitlines(), 1):
        word = line.strip().lower()
        if not word:
            continue
        if not re.fullmatch(r"[а-яё]+", word):
            print(f"Пропущена строка {line_number}: {word!r}")
            continue
        if word not in seen:
            grouped[len(word)].append(word)
            seen.add(word)

    output_dir.mkdir(parents=True, exist_ok=True)
    for length, words in sorted(grouped.items()):
        target = output_dir / f"{length}letters.txt"
        target.write_text("\n".join(words) + "\n", encoding="utf-8")

    return {length: len(words) for length, words in sorted(grouped.items())}


def main() -> None:
    parser = argparse.ArgumentParser(description="Разложить русский словарь по длине слов")
    parser.add_argument("source", nargs="?", type=Path,
                        default=ROOT / "src/main/resources/dictionary.txt",
                        help="исходный UTF-8 файл, по одному слову на строку")
    parser.add_argument("--output-dir", type=Path,
                        default=ROOT / "src/main/resources/dictionaries",
                        help="папка для файлов вида 5letters.txt")
    args = parser.parse_args()

    counts = split_dictionary(args.source, args.output_dir)
    print(f"Создано файлов: {len(counts)}")
    for length, count in counts.items():
        print(f"{length} букв: {count} слов")


if __name__ == "__main__":
    main()
