#!/usr/bin/env python3
"""Split a UTF-8, one-word-per-line dictionary into files by word length."""

import argparse
import re
from collections import defaultdict
from pathlib import Path


ROOT = Path(__file__).resolve().parents[1]
MIN_LENGTH = 4
MAX_LENGTH = 9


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
        if not MIN_LENGTH <= len(word) <= MAX_LENGTH:
            print(f"Пропущена строка {line_number}: {word!r} (длина вне диапазона {MIN_LENGTH}–{MAX_LENGTH})")
            continue
        if word not in seen:
            grouped[len(word)].append(word)
            seen.add(word)

    output_dir.mkdir(parents=True, exist_ok=True)
    for existing_file in output_dir.iterdir():
        match = re.fullmatch(r"(\d+)letters\.txt", existing_file.name)
        if match and not MIN_LENGTH <= int(match.group(1)) <= MAX_LENGTH:
            existing_file.unlink()
    for length, words in sorted(grouped.items()):
        target = output_dir / f"{length}letters.txt"
        target.write_text("\n".join(words) + "\n", encoding="utf-8")

    return {length: len(words) for length, words in sorted(grouped.items())}


def main() -> None:
    parser = argparse.ArgumentParser(
        description=f"Разложить русский словарь по длине слов ({MIN_LENGTH}–{MAX_LENGTH})")
    parser.add_argument("source", nargs="?", type=Path,
                        default=ROOT / "src/main/resources/dictionary.txt",
                        help="исходный UTF-8 файл, по одному слову на строку")
    parser.add_argument("--output-dir", type=Path,
                        default=ROOT / "src/main/resources/dictionaries",
                        help="папка для файлов 4letters.txt … 9letters.txt")
    args = parser.parse_args()

    counts = split_dictionary(args.source, args.output_dir)
    print(f"Создано файлов: {len(counts)}")
    for length, count in counts.items():
        print(f"{length} букв: {count} слов")


if __name__ == "__main__":
    main()
