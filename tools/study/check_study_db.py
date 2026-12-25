#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""Valida o banco de estudo offline do Palavra Viva.

Verifica:
- esquema exato (tabelas/índices, sem tabelas ou índices extras) e
  PRAGMA user_version = 1;
- page_size = 4096, journal_mode = DELETE, ausência de -wal/-shm,
  integrity_check = ok;
- todos os bookId válidos e todo capítulo/versículo existente no texto
  bíblico do app (commentaries, questions, cross references);
- referências cruzadas no formato compacto e todas resolvendo na Bíblia;
- ausência de resíduos de marcação (rc://, figs_, "**", "](", \"\\n\");
- ausência de corpos/textos obrigatórios vazios.

Imprime as contagens por fonte e por livro e sai com código diferente de zero
se alguma verificação falhar.

Uso:
    python3 tools/study/check_study_db.py [--db CAMINHO] [--bible-dir DIR]
"""

from __future__ import annotations

import argparse
import json
import re
import sqlite3
import sys
from pathlib import Path

EXPECTED_SCHEMA = {
    ("table", "StudySource"): "CREATE TABLE `StudySource` (`sourceId` TEXT NOT NULL, `title` TEXT NOT NULL, `author` TEXT NOT NULL, `license` TEXT NOT NULL, `url` TEXT NOT NULL, `kind` TEXT NOT NULL, PRIMARY KEY(`sourceId`))",
    ("table", "Commentary"): "CREATE TABLE `Commentary` (`id` INTEGER NOT NULL, `sourceId` TEXT NOT NULL, `bookId` TEXT NOT NULL, `chapter` INTEGER NOT NULL, `verseStart` INTEGER NOT NULL, `verseEnd` INTEGER NOT NULL, `label` TEXT NOT NULL, `quote` TEXT, `body` TEXT NOT NULL, `searchText` TEXT NOT NULL, PRIMARY KEY(`id`))",
    ("index", "index_Commentary_bookId_chapter"): "CREATE INDEX `index_Commentary_bookId_chapter` ON `Commentary` (`bookId`, `chapter`)",
    ("table", "StudyQuestion"): "CREATE TABLE `StudyQuestion` (`id` INTEGER NOT NULL, `bookId` TEXT NOT NULL, `chapter` INTEGER NOT NULL, `verse` INTEGER NOT NULL, `question` TEXT NOT NULL, `answer` TEXT NOT NULL, PRIMARY KEY(`id`))",
    ("index", "index_StudyQuestion_bookId_chapter"): "CREATE INDEX `index_StudyQuestion_bookId_chapter` ON `StudyQuestion` (`bookId`, `chapter`)",
    ("table", "CrossReference"): "CREATE TABLE `CrossReference` (`bookId` TEXT NOT NULL, `chapter` INTEGER NOT NULL, `verse` INTEGER NOT NULL, `refs` TEXT NOT NULL, PRIMARY KEY(`bookId`, `chapter`, `verse`))",
    ("table", "DictionaryEntry"): "CREATE TABLE `DictionaryEntry` (`entryKey` TEXT NOT NULL, `sourceId` TEXT NOT NULL, `term` TEXT NOT NULL, `category` TEXT NOT NULL, `originalWord` TEXT, `summary` TEXT NOT NULL, `body` TEXT NOT NULL, `aliases` TEXT NOT NULL, `searchText` TEXT NOT NULL, PRIMARY KEY(`entryKey`))",
}

EXPECTED_SOURCES = {
    "tyndale": "COMMENTARY",
    "tn": "COMMENTARY",
    "tq": "QUESTION",
    "tw": "DICTIONARY",
    "openbible": "CROSSREF",
    "glossario": "DICTIONARY",
}

LEFTOVER_PATTERNS = [
    ("rc://", re.compile(r"rc://")),
    ("figs_", re.compile(r"figs_")),
    ("**", re.compile(r"\*\*")),
    ("](", re.compile(r"\]\(")),
    ("\\n literal", re.compile(r"\\n")),
]

REF_ITEM_RE = re.compile(r"^([a-z0-9]+):(\d+):(\d+)(?:-(\d+))?$")


def norm_sql(sql: str) -> str:
    return re.sub(r"\s+", " ", (sql or "").strip()).rstrip(";")


def load_bible(bible_dir: Path):
    index = json.loads((bible_dir / "index.json").read_text(encoding="utf-8"))
    order = []
    names = {}
    verses = {}
    for b in index["books"]:
        bid = b["bookId"]
        order.append(bid)
        names[bid] = b["name"]
        data = json.loads((bible_dir / f"{bid}.json").read_text(encoding="utf-8"))
        chmap = {}
        for ch in data["chapters"]:
            chmap[int(ch["number"])] = {int(v["number"]) for v in ch["verses"]}
        verses[bid] = chmap
    return order, names, verses


def main(argv=None):
    parser = argparse.ArgumentParser(description="Valida study.db do Palavra Viva.")
    parser.add_argument("--db", default=None, help="Caminho do study.db")
    parser.add_argument("--bible-dir", default=None, help="Diretório assets/bible")
    args = parser.parse_args(argv)

    repo_root = Path(__file__).resolve().parents[2]
    db_path = Path(args.db) if args.db else repo_root / "app" / "src" / "main" / "assets" / "study" / "study.db"
    bible_dir = Path(args.bible_dir) if args.bible_dir else repo_root / "app" / "src" / "main" / "assets" / "bible"

    errors: list[str] = []

    if not db_path.is_file():
        print(f"ERRO: banco não encontrado: {db_path}")
        return 1
    for suffix in ("-wal", "-shm"):
        if Path(str(db_path) + suffix).exists():
            errors.append(f"arquivo auxiliar presente: {db_path}{suffix}")

    order, names, bible = load_bible(bible_dir)
    book_set = set(order)
    order_index = {b: i for i, b in enumerate(order)}

    conn = sqlite3.connect(str(db_path))
    # Não precisa de row_factory; usamos índices.
    try:
        # PRAGMAs
        row = conn.execute("PRAGMA integrity_check").fetchall()
        if row != [("ok",)]:
            errors.append(f"integrity_check: {row}")
        uv = conn.execute("PRAGMA user_version").fetchone()[0]
        if uv != 1:
            errors.append(f"user_version esperado 1, encontrado {uv}")
        page_size = conn.execute("PRAGMA page_size").fetchone()[0]
        if page_size != 4096:
            errors.append(f"page_size esperado 4096, encontrado {page_size}")
        journal = conn.execute("PRAGMA journal_mode").fetchone()[0]
        if str(journal).lower() != "delete":
            errors.append(f"journal_mode esperado delete, encontrado {journal}")

        # Esquema exato
        actual = conn.execute(
            "SELECT type, name, tbl_name, sql FROM sqlite_master "
            "WHERE name NOT LIKE 'sqlite_%' ORDER BY type, name"
        ).fetchall()
        actual_map = {(t, n): norm_sql(s) for (t, n, tbl, s) in actual}
        expected_map = {k: norm_sql(v) for k, v in EXPECTED_SCHEMA.items()}
        if set(actual_map) != set(expected_map):
            errors.append(
                "objetos de esquema diferentes do esperado: "
                f"faltando={sorted(set(expected_map) - set(actual_map))}, "
                f"extras={sorted(set(actual_map) - set(expected_map))}"
            )
        for key in sorted(set(actual_map) & set(expected_map)):
            if actual_map[key] != expected_map[key]:
                errors.append(f"SQL divergente para {key[0]} {key[1]}: {actual_map[key]}")

        # Fontes
        sources = conn.execute(
            "SELECT sourceId, title, author, license, url, kind FROM StudySource"
        ).fetchall()
        source_ids = {r[0] for r in sources}
        if source_ids != set(EXPECTED_SOURCES):
            errors.append(
                f"StudySource inesperado: {sorted(source_ids)} "
                f"(esperado {sorted(EXPECTED_SOURCES)})"
            )
        for sid, title, author, lic, url, kind in sources:
            if not all(isinstance(x, str) and x.strip() for x in (sid, title, author, lic, url, kind)):
                errors.append(f"StudySource com campo vazio: {sid!r}")
            if EXPECTED_SOURCES.get(sid) and kind != EXPECTED_SOURCES[sid]:
                errors.append(f"StudySource {sid}: kind {kind!r}, esperado {EXPECTED_SOURCES[sid]!r}")
        source_kind = {r[0]: r[5] for r in sources}

        # Utilitários de checagem
        def check_leftovers(where: str, value):
            if value is None:
                return
            for label, rx in LEFTOVER_PATTERNS:
                if rx.search(value):
                    errors.append(f"resíduo {label!r} em {where}: {value[:160]!r}")
                    return

        def check_book_chapter(where: str, book_id, chapter):
            if book_id not in book_set:
                errors.append(f"bookId inválido em {where}: {book_id!r}")
                return False
            if chapter not in bible[book_id]:
                errors.append(f"capítulo inexistente em {where}: {book_id} {chapter}")
                return False
            return True

        # Commentary
        commentary = conn.execute(
            "SELECT id, sourceId, bookId, chapter, verseStart, verseEnd, label, quote, body, searchText "
            "FROM Commentary ORDER BY id"
        ).fetchall()
        commentary_by_source = {}
        commentary_by_book = {}
        for (cid, sid, book, ch, vs, ve, label, quote, body, search) in commentary:
            where = f"Commentary id={cid}"
            commentary_by_source[sid] = commentary_by_source.get(sid, 0) + 1
            commentary_by_book[book] = commentary_by_book.get(book, 0) + 1
            if sid not in source_ids:
                errors.append(f"{where}: sourceId inexistente {sid!r}")
            if label is None or not str(label).strip():
                errors.append(f"{where}: label vazio")
            if quote is not None and not str(quote).strip():
                errors.append(f"{where}: quote vazio (deveria ser NULL)")
            if body is None or not str(body).strip():
                errors.append(f"{where}: body vazio")
            if search is None or not str(search).strip():
                errors.append(f"{where}: searchText vazio")
            for fname, val in (("label", label), ("quote", quote), ("body", body), ("searchText", search)):
                check_leftovers(f"{where}.{fname}", val)
            if not check_book_chapter(where, book, ch):
                continue
            last_set = bible[book][ch]
            if not last_set:
                errors.append(f"{where}: capítulo sem versículos na Bíblia")
                continue
            last = max(last_set)
            if vs == 0:
                if ve != 0:
                    errors.append(f"{where}: verseStart=0 com verseEnd={ve}")
                continue
            if vs < 1 or ve < 1:
                errors.append(f"{where}: versículo não positivo ({vs}-{ve})")
                continue
            if vs not in last_set:
                errors.append(f"{where}: versículo inicial inexistente {book} {ch}:{vs}")
            if ve not in last_set:
                if ve > last:
                    errors.append(
                        f"{where}: verseEnd={ve} além do último versículo de {book} {ch} ({last})"
                    )
                else:
                    errors.append(f"{where}: versículo final inexistente {book} {ch}:{ve}")
            if ve < vs:
                errors.append(f"{where}: verseEnd={ve} < verseStart={vs}")

        # StudyQuestion
        questions = conn.execute(
            "SELECT id, bookId, chapter, verse, question, answer FROM StudyQuestion ORDER BY id"
        ).fetchall()
        questions_by_book = {}
        for (qid, book, ch, verse, question, answer) in questions:
            where = f"StudyQuestion id={qid}"
            questions_by_book[book] = questions_by_book.get(book, 0) + 1
            if not question or not str(question).strip():
                errors.append(f"{where}: question vazia")
            if not answer or not str(answer).strip():
                errors.append(f"{where}: answer vazio")
            check_leftovers(f"{where}.question", question)
            check_leftovers(f"{where}.answer", answer)
            if check_book_chapter(where, book, ch):
                if verse not in bible[book][ch]:
                    errors.append(f"{where}: versículo inexistente {book} {ch}:{verse}")

        # CrossReference
        xrefs = conn.execute(
            "SELECT bookId, chapter, verse, refs FROM CrossReference ORDER BY bookId, chapter, verse"
        ).fetchall()
        xrefs_by_book = {}
        total_targets = 0
        for (book, ch, verse, refs) in xrefs:
            where = f"CrossReference {book} {ch}:{verse}"
            xrefs_by_book[book] = xrefs_by_book.get(book, 0) + 1
            check_leftovers(f"{where}.refs", refs)
            if not refs or not str(refs).strip():
                errors.append(f"{where}: refs vazio")
                continue
            if check_book_chapter(where, book, ch):
                if verse not in bible[book][ch]:
                    errors.append(f"{where}: versículo fonte inexistente")
            parts = str(refs).split(";")
            if len(parts) > 15:
                errors.append(f"{where}: {len(parts)} destinos (máximo 15)")
            seen = set()
            for item in parts:
                if item in seen:
                    errors.append(f"{where}: destino duplicado {item}")
                seen.add(item)
                m = REF_ITEM_RE.fullmatch(item)
                if not m:
                    errors.append(f"{where}: ref inválida {item!r}")
                    continue
                tb, tch_s, tv1_s, tv2_s = m.groups()
                tch, tv1 = int(tch_s), int(tv1_s)
                tv2 = int(tv2_s) if tv2_s else tv1
                if tb not in book_set:
                    errors.append(f"{where}: livro destino inválido em {item}")
                    continue
                if tch not in bible[tb]:
                    errors.append(f"{where}: capítulo destino inexistente em {item}")
                    continue
                tset = bible[tb][tch]
                if tv1 not in tset:
                    errors.append(f"{where}: versículo destino inexistente em {item}")
                if tv2 < tv1:
                    errors.append(f"{where}: intervalo invertido em {item}")
                elif tv2 not in tset:
                    errors.append(f"{where}: versículo final destino inexistente em {item}")
                total_targets += 1

        # DictionaryEntry
        dictionary = conn.execute(
            "SELECT entryKey, sourceId, term, category, originalWord, summary, body, aliases, searchText "
            "FROM DictionaryEntry ORDER BY entryKey"
        ).fetchall()
        dict_by_source = {}
        for (key, sid, term, category, orig, summary, body, aliases, search) in dictionary:
            where = f"DictionaryEntry {key}"
            dict_by_source[sid] = dict_by_source.get(sid, 0) + 1
            if sid not in source_ids:
                errors.append(f"{where}: sourceId inexistente {sid!r}")
            if not key or not str(key).strip():
                errors.append(f"{where}: entryKey vazio")
            for fname, val, required in (
                ("term", term, True),
                ("category", category, True),
                ("summary", summary, True),
                ("body", body, True),
                ("searchText", search, True),
                ("aliases", aliases, False),
            ):
                if required and (val is None or not str(val).strip()):
                    errors.append(f"{where}: {fname} vazio")
                check_leftovers(f"{where}.{fname}", val)
            check_leftovers(f"{where}.originalWord", orig)
    finally:
        conn.close()

    # Contagens e saída
    print("=== Contagens por fonte ===")
    for (sid, title, author, lic, url, kind) in sorted(sources, key=lambda r: r[0]):
        if kind == "COMMENTARY":
            n = commentary_by_source.get(sid, 0)
            print(f"  {sid}: kind={kind} Commentary={n}")
        elif kind == "QUESTION":
            print(f"  {sid}: kind={kind} StudyQuestion={len(questions)}")
        elif kind == "CROSSREF":
            print(f"  {sid}: kind={kind} CrossReference={len(xrefs)} refs={total_targets}")
        elif kind == "DICTIONARY":
            n = dict_by_source.get(sid, 0)
            print(f"  {sid}: kind={kind} DictionaryEntry={n}")
    print("  Totais: "
          f"StudySource={len(sources)} Commentary={len(commentary)} "
          f"StudyQuestion={len(questions)} CrossReference={len(xrefs)} "
          f"DictionaryEntry={len(dictionary)}")

    print("=== Contagens por livro ===")
    print("  bookId  nome                 tyndale  tn  perguntas  refs")
    for bid in order:
        ty = sum(1 for r in commentary if r[2] == bid and r[1] == "tyndale")
        tn = sum(1 for r in commentary if r[2] == bid and r[1] == "tn")
        print(
            f"  {bid:<6} {names[bid]:<20} {ty:>7} {tn:>4} "
            f"{questions_by_book.get(bid, 0):>10} {xrefs_by_book.get(bid, 0):>5}"
        )

    if errors:
        print(f"\nFALHOU ({len(errors)} erro(s)):")
        for err in errors[:80]:
            print(" -", err)
        if len(errors) > 80:
            print(f" ... e mais {len(errors) - 80} erro(s)")
        return 1
    print("\nOK: todas as verificações passaram.")
    return 0


if __name__ == "__main__":
    sys.exit(main())
