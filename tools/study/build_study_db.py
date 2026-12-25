#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""Gera o banco SQLite offline de estudo do Palavra Viva.

Uso:
    python3 tools/study/build_study_db.py --src DIR --out app/src/main/assets/study/study.db

O script usa somente a biblioteca padrão do Python 3 e é determinístico: a
mesma entrada produz exatamente os mesmos bytes (sem datas/horários). O banco
é criado com page_size=4096, journal_mode=DELETE, VACUUM e user_version=1.

Fontes (layout esperado dentro de ``--src``)
--------------------------------------------
- ``src/BurritoTruck_pt_tsn/ingredients/*.tsv`` — Tyndale Study Notes in
  Portuguese (TSNPT), © Tyndale Open Resources 2022, CC BY-SA 4.0.
  Clone: https://git.door43.org/BurritoTruck/pt_tsn
  (LICENSE.md e metadata.json do próprio repositório trazem a atribuição e
  o aviso de marca registrada; o texto é convertido para o banco e a marca
  Tyndale House não é usada como marca do produto.)
- ``src/Door43-Catalog_pt-br_tn/<book>/<ch>/<v>.md`` — translationNotes
  pt-BR, Door43 World Missions Community, CC BY-SA 4.0.
  Clone: https://git.door43.org/Door43-Catalog/pt-br_tn
- ``src/Door43-Catalog_pt-br_tq/<book>/<ch>/<v>.md`` — translationQuestions
  pt-BR, Door43 World Missions Community, CC BY-SA 4.0.
  Clone: https://git.door43.org/Door43-Catalog/pt-br_tq
- ``src/Door43-Catalog_pt-br_tw/bible/{kt,names,other}/*.md`` —
  translationWords pt-BR, Door43 World Missions Community, CC BY-SA 4.0.
  Clone: https://git.door43.org/Door43-Catalog/pt-br_tw
- ``xref/cross_references.txt`` — OpenBible.info cross references, CC BY 4.0.
  https://www.openbible.info/labs/cross-references/
- ``app/src/main/assets/study/glossary.json`` (no repositório do app) —
  glossário próprio do Palavra Viva (104 termos). Pode ser sobrescrito com
  ``--glossary``.

O texto bíblico de ``app/src/main/assets/bible/<bookId>.json`` é usado apenas
para validar livros/capítulos/versículos e limitar referências cruzadas; o
catálogo de ids fica em ``app/src/main/assets/bible/index.json``.

Somente limpeza/conversão mecânica é feita; nenhum conteúdo é inventado,
traduzido ou resumido. O arquivo LICENSES.md do app documenta as alterações.
"""

from __future__ import annotations

import argparse
import collections
import csv
import html
import json
import os
import re
import sqlite3
import sys
import unicodedata
from pathlib import Path

# ---------------------------------------------------------------------------
# Catálogo bíblico e mapeamentos USFM -> ids do app
# ---------------------------------------------------------------------------

USFM_TO_BOOK = {
    "GEN": "gn", "EXO": "ex", "LEV": "lv", "NUM": "nm", "DEU": "dt",
    "JOS": "js", "JDG": "jz", "RUT": "rt", "1SA": "1sm", "2SA": "2sm",
    "1KI": "1rs", "2KI": "2rs", "1CH": "1cr", "2CH": "2cr", "EZR": "ed",
    "NEH": "ne", "EST": "et", "JOB": "job", "PSA": "sl", "PRO": "pv",
    "ECC": "ec", "SNG": "ct", "ISA": "is", "JER": "jr", "LAM": "lm",
    "EZK": "ez", "DAN": "dn", "HOS": "os", "JOL": "jl", "AMO": "am",
    "OBA": "ob", "JON": "jn", "MIC": "mq", "NAM": "na", "HAB": "hc",
    "ZEP": "sf", "HAG": "ag", "ZEC": "zc", "MAL": "ml", "MAT": "mt",
    "MRK": "mc", "LUK": "lc", "JHN": "jo", "ACT": "at", "ROM": "rm",
    "1CO": "1co", "2CO": "2co", "GAL": "gl", "EPH": "ef", "PHP": "fp",
    "COL": "cl", "1TH": "1ts", "2TH": "2ts", "1TI": "1tm", "2TI": "2tm",
    "TIT": "tt", "PHM": "fm", "HEB": "hb", "JAS": "tg", "1PE": "1pe",
    "2PE": "2pe", "1JN": "1jo", "2JN": "2jo", "3JN": "3jo", "JUD": "jd",
    "REV": "ap",
}

OPENBIBLE_TO_BOOK = {
    "Gen": "gn", "Exod": "ex", "Lev": "lv", "Num": "nm", "Deut": "dt",
    "Josh": "js", "Judg": "jz", "Ruth": "rt", "1Sam": "1sm", "2Sam": "2sm",
    "1Kgs": "1rs", "2Kgs": "2rs", "1Chr": "1cr", "2Chr": "2cr",
    "Ezra": "ed", "Neh": "ne", "Esth": "et", "Job": "job", "Ps": "sl",
    "Prov": "pv", "Eccl": "ec", "Song": "ct", "Isa": "is", "Jer": "jr",
    "Lam": "lm", "Ezek": "ez", "Dan": "dn", "Hos": "os", "Joel": "jl",
    "Amos": "am", "Obad": "ob", "Jonah": "jn", "Mic": "mq", "Nah": "na",
    "Hab": "hc", "Zeph": "sf", "Hag": "ag", "Zech": "zc", "Mal": "ml",
    "Matt": "mt", "Mark": "mc", "Luke": "lc", "John": "jo", "Acts": "at",
    "Rom": "rm", "1Cor": "1co", "2Cor": "2co", "Gal": "gl", "Eph": "ef",
    "Phil": "fp", "Col": "cl", "1Thess": "1ts", "2Thess": "2ts",
    "1Tim": "1tm", "2Tim": "2tm", "Titus": "tt", "Phlm": "fm", "Heb": "hb",
    "Jas": "tg", "1Pet": "1pe", "2Pet": "2pe", "1John": "1jo",
    "2John": "2jo", "3John": "3jo", "Jude": "jd", "Rev": "ap",
}

TW_CATEGORY = {
    "kt": "Conceitos",
    "names": "Nomes e lugares",
    "other": "Palavras",
}

# ---------------------------------------------------------------------------
# Esquema exato exigido pelo Room
# ---------------------------------------------------------------------------

SCHEMA_SQL = [
    """CREATE TABLE `StudySource` (`sourceId` TEXT NOT NULL, `title` TEXT NOT NULL, `author` TEXT NOT NULL, `license` TEXT NOT NULL, `url` TEXT NOT NULL, `kind` TEXT NOT NULL, PRIMARY KEY(`sourceId`))""",
    """CREATE TABLE `Commentary` (`id` INTEGER NOT NULL, `sourceId` TEXT NOT NULL, `bookId` TEXT NOT NULL, `chapter` INTEGER NOT NULL, `verseStart` INTEGER NOT NULL, `verseEnd` INTEGER NOT NULL, `label` TEXT NOT NULL, `quote` TEXT, `body` TEXT NOT NULL, `searchText` TEXT NOT NULL, PRIMARY KEY(`id`))""",
    """CREATE INDEX `index_Commentary_bookId_chapter` ON `Commentary` (`bookId`, `chapter`)""",
    """CREATE TABLE `StudyQuestion` (`id` INTEGER NOT NULL, `bookId` TEXT NOT NULL, `chapter` INTEGER NOT NULL, `verse` INTEGER NOT NULL, `question` TEXT NOT NULL, `answer` TEXT NOT NULL, PRIMARY KEY(`id`))""",
    """CREATE INDEX `index_StudyQuestion_bookId_chapter` ON `StudyQuestion` (`bookId`, `chapter`)""",
    """CREATE TABLE `CrossReference` (`bookId` TEXT NOT NULL, `chapter` INTEGER NOT NULL, `verse` INTEGER NOT NULL, `refs` TEXT NOT NULL, PRIMARY KEY(`bookId`, `chapter`, `verse`))""",
    """CREATE TABLE `DictionaryEntry` (`entryKey` TEXT NOT NULL, `sourceId` TEXT NOT NULL, `term` TEXT NOT NULL, `category` TEXT NOT NULL, `originalWord` TEXT, `summary` TEXT NOT NULL, `body` TEXT NOT NULL, `aliases` TEXT NOT NULL, `searchText` TEXT NOT NULL, PRIMARY KEY(`entryKey`))""",
]

SOURCES = [
    {
        "sourceId": "tyndale",
        "title": "Notas de estudo bíblico",
        "author": "The original work by Tyndale House (© Tyndale Open Resources 2022), adaptado",
        "license": "CC BY-SA 4.0",
        "url": "https://git.door43.org/BurritoTruck/pt_tsn",
        "kind": "COMMENTARY",
    },
    {
        "sourceId": "tn",
        "title": "Notas sobre o texto",
        "author": "Door43 World Missions Community (door43.org), adaptado",
        "license": "CC BY-SA 4.0",
        "url": "https://git.door43.org/Door43-Catalog/pt-br_tn",
        "kind": "COMMENTARY",
    },
    {
        "sourceId": "tq",
        "title": "Perguntas de estudo",
        "author": "Door43 World Missions Community (door43.org), adaptado",
        "license": "CC BY-SA 4.0",
        "url": "https://git.door43.org/Door43-Catalog/pt-br_tq",
        "kind": "QUESTION",
    },
    {
        "sourceId": "tw",
        "title": "Dicionário bíblico",
        "author": "Door43 World Missions Community (door43.org), adaptado",
        "license": "CC BY-SA 4.0",
        "url": "https://git.door43.org/Door43-Catalog/pt-br_tw",
        "kind": "DICTIONARY",
    },
    {
        "sourceId": "openbible",
        "title": "Referências cruzadas",
        "author": "OpenBible.info",
        "license": "CC BY 4.0",
        "url": "https://www.openbible.info/labs/cross-references/",
        "kind": "CROSSREF",
    },
    {
        "sourceId": "glossario",
        "title": "Glossário Palavra Viva",
        "author": "Palavra Viva",
        "license": "Obra própria do Palavra Viva",
        "url": "https://github.com/Mati-Pereira/palavra-viva",
        "kind": "DICTIONARY",
    },
]

# ---------------------------------------------------------------------------
# Normalização e limpeza
# ---------------------------------------------------------------------------

def normalize_search(text: str) -> str:
    """NFD sem diacríticos e em minúsculas, como o TextNormalizer do app."""
    nfd = unicodedata.normalize("NFD", text or "")
    stripped = "".join(ch for ch in nfd if unicodedata.category(ch) != "Mn")
    return stripped.lower().strip()


def strip_accents_lower(text: str) -> str:
    nfd = unicodedata.normalize("NFD", text or "")
    return "".join(ch for ch in nfd if unicodedata.category(ch) != "Mn").lower()


_EN_STOP = set(
    "the and of that with which this from was were are is to in for by or as "
    "be he his him their they you your not it has have been will would can "
    "could these those there what who how when an".split()
)
_PT_STOP = set(
    "que nao uma um com para por dos das como se ao mais mas foi sao ser tem "
    "seu sua entre pelo pela de e em do da os no na ele ela este esta isso "
    "tambem quando onde".split()
)


def looks_english(text: str) -> bool:
    """Detecta entradas de traduçãoWords que ficaram em inglês."""
    words = re.findall(r"[a-z]+", strip_accents_lower(text))
    if len(words) < 8:
        return False
    en = sum(1 for w in words if w in _EN_STOP)
    pt = sum(1 for w in words if w in _PT_STOP)
    if en < 4:
        return False
    return en / float(en + pt + 1) >= 0.30


# Link markdown [texto](url), autolinks rc:// e ponteiros de jargão.
_RE_RC_BRACKET = re.compile(r"\[\[?rc://[^\]]*\]\]?")
_RE_RC_BARE = re.compile(r"rc://[^\s)\]]+")
_RE_MDLINK = re.compile(r"\[([^\]\n]*)\]\s*\([^)\n]*\)")
_RE_POINTER = re.compile(
    r"\(\s*(?:(?:veja|ver|see)(?:\s+também|\s+also)?\s*:"
    r"|(?:veja|ver|see)\s+(?:o\s+link|a\s+nota|as\s+notas|also|metáfora|metonímia|sinédoque|eufemismo|udb)\b)"
    r"(?:[^()\n]|\([^()\n]*\))*(?:\)|(?=\n|$))",
    re.I,
)
_RE_PAREN_JARGON = re.compile(
    r"\((?:[^()\n]|\([^()\n]*\))*(?:figs|translate|guidelines|writing|bita|obe)_"
    r"(?:[A-Za-z0-9_-]+)?(?:[^()\n]|\([^()\n]*\))*(?:\)|(?=\n|$))",
    re.I,
)
_RE_JARGON_TOKEN = re.compile(
    r"(?:figs|translate|guidelines|writing|bita|obe)_[A-Za-z0-9_-]*", re.I
)
_RE_BOLD = re.compile(r"\*\*(.+?)\*\*", re.S)
_RE_VERSE_DOT = re.compile(r"(?<![\d.])(\d{1,3})\.(\d{1,3})(?![\d.])")
_RE_ITALIC_STAR = re.compile(r"(?<![\w*])\*(?![\s*])([^*\n]+?)\*(?![\w*])")
_RE_BULLET_LINE = re.compile(r"(?m)^[ \t]*(?:[*\-]|\.)[ \t]+")
_RE_EMPTY_PARENS = re.compile(r"\([ \t]*\)")
_RE_BULLET_INLINE = re.compile(r"(?<!\s)[ \t]*•[ \t]*")


def _bold_to_plain_tyndale(match: re.Match) -> str:
    inner = match.group(1)
    inner = _RE_VERSE_DOT.sub(r"\1:\2", inner)
    return inner


def clean_rich_text(raw: str, *, tyndale: bool = False) -> str:
    """Converte markdown/TSV em texto simples com parágrafos separados por \\n\\n."""
    if raw is None:
        return ""
    text = str(raw)
    text = text.replace("\r\n", "\n").replace("\r", "\n")
    # Espaços especiais e entidades HTML usadas na fonte.
    text = (
        text.replace("\xa0", " ")
        .replace("\u200b", "")
        .replace("\u200c", "")
        .replace("\u200d", "")
        .replace("\ufeff", "")
    )
    text = html.unescape(text)
    # Sequências literais \n (nos TSV) viram quebras reais.
    text = text.replace("\\n", "\n")

    # Links e ponteiros de tradução.
    text = _RE_RC_BRACKET.sub("", text)
    text = _RE_RC_BARE.sub("", text)
    text = _RE_MDLINK.sub(r"\1", text)
    # Pode haver links markdown com espaço entre ] e (; repetir uma vez cobre.
    text = _RE_MDLINK.sub(r"\1", text)
    text = _RE_POINTER.sub("", text)
    text = _RE_PAREN_JARGON.sub("", text)
    text = _RE_JARGON_TOKEN.sub("", text)
    text = _RE_POINTER.sub("", text)

    # Abreviações de notas de tradução ("T.A.:", "TA:", "(T.A.):", etc.).
    text = re.sub(
        r"Tradução\s+Alternativa\s*\(\s*T\.?\s*A\.?\s*\)\s*:?",
        "Tradução alternativa:",
        text,
        flags=re.I,
    )
    text = re.sub(
        r"\bT\.?\s*A\.?\s*\(\s*Tradução\s+Alternativa\s*\)\s*:?",
        "Tradução alternativa:",
        text,
        flags=re.I,
    )
    text = re.sub(
        r"([.!?:])\s*\(\s*T\.?\s*A\.?\s*\)\s*[:;]?\s*",
        r"\1 Tradução alternativa: ",
        text,
    )
    text = re.sub(
        r"([A-Za-zÀ-ú0-9])\s*\(\s*T\.?\s*A\.?\s*\)\s*[:;]?\s*",
        r"\1. Tradução alternativa: ",
        text,
    )
    text = re.sub(
        r"\(\s*T\.?\s*A\.?\s*\)\s*[:;]?\s*",
        "Tradução alternativa: ",
        text,
    )
    text = re.sub(r"^\s*[\]\)]*\bT\.?\s*A\.?\s*[\]\)]+\s*", "", text)
    text = re.sub(r"\s+\bT\.?\s*A\.?\s*[\]\)]+\s*$", "", text)
    text = re.sub(r"Tradução\s+Alternativa", "Tradução alternativa", text)
    text = re.sub(
        r"Tradução\s+alternativa\s*T\.?\s*A\.?\s*:?", "Tradução alternativa:", text, flags=re.I
    )
    text = re.sub(r"\bT\.?\s*A\.?\s*[:;]\s*", "Tradução alternativa: ", text, flags=re.I)
    text = re.sub(
        r"\bT\.?\s*A\.?\s*(?=(?:\'\')|[\"“])",
        "Tradução alternativa: ",
        text,
        flags=re.I,
    )
    # Etiquetas de versões usadas pelos tradutores, sem valor para o leitor.
    text = re.sub(r"\s*\(\s*(?:UDB|UBD|ULB)\s*\)", "", text)

    # Marcadores de título markdown que às vezes vazam no corpo ("## Veja também:").
    text = re.sub(r"(?m)^[ \t]*#{1,6}[ \t]+", "", text)
    # Placeholders não traduzidos da fonte: "(?)", "(??)", "(????)".
    text = re.sub(r"\(\?+\)", "", text)

    # Referências bíblicas em negrito dos TSV ("**Gn 5.3-32**") viram "Gn 5:3-32".
    if tyndale:
        text = _RE_BOLD.sub(_bold_to_plain_tyndale, text)
    # Remove negrito/itálicos markdown restantes (mantendo o texto).
    text = text.replace("**", "").replace("__", "")
    text = _RE_ITALIC_STAR.sub(r"\1", text)
    text = text.replace("'''", "''").replace("''", '"')

    # Listas da fonte: linhas "* item", "- item", ". item" -> "• item".
    text = _RE_BULLET_LINE.sub("• ", text)
    # Espaço da fonte depois do bullet (inclusive NBSP) e bullets inline dos TSV.
    text = re.sub(r"•[ \t\xa0]*", "• ", text)
    text = _RE_BULLET_INLINE.sub("\n• ", text)

    # Espaços antes de pontuação/fechamento e depois de abertura (inclusive aspas).
    text = re.sub(r"[ \t]+([.,;:!?)\]])", r"\1", text)
    text = re.sub(r"([(\[])[ \t]+", r"\1", text)
    text = re.sub(r'(["\u201c])[ \t]+', r"\1", text)
    text = re.sub(r'[ \t]+(["\u201d])', r"\1", text)
    text = re.sub(r"[ \t]{2,}", " ", text)
    text = _RE_EMPTY_PARENS.sub("", text)
    text = re.sub(r"[ \t]+\n", "\n", text)
    text = re.sub(r"\n[ \t]+", "\n", text)

    if tyndale:
        # "1:6 – 10" -> "1:6–10" (intervalo de versículos quebrado pelo bold da fonte)
        text = re.sub(r"(\d+:\d+)[ \t]*[–-][ \t]*(\d+)(?![\d:])", r"\1–\2", text)
        # Remove parênteses vazios resultantes de remoção de ponteiros.
        text = re.sub(r"\([ \t]*[;,]?[ \t]*\)", "", text)

    # Transforma linhas em blocos de parágrafo; bullets ficam como blocos "• ...".
    blocks: list[str] = []
    current: list[str] = []
    for line in text.split("\n"):
        s = line.strip()
        if not s:
            if current:
                blocks.append(" ".join(current))
                current = []
            continue
        if s.startswith("• "):
            if current:
                blocks.append(" ".join(current))
                current = []
            blocks.append(s)
        else:
            current.append(s)
    if current:
        blocks.append(" ".join(current))

    cleaned_blocks: list[str] = []
    for b in blocks:
        b = re.sub(r"[ \t]{2,}", " ", b).strip()
        b = re.sub(r"[ \t]+([.,;:!?)\]])", r"\1", b)
        b = re.sub(r"([(\[])[ \t]+", r"\1", b)
        b = _RE_EMPTY_PARENS.sub("", b).strip()
        # Sanitização final defensiva de resíduos de marcação.
        b = b.replace("**", "").replace("\\n", " ").replace("*", "")
        b = _space_double_quotes(b)
        b = re.sub(r"\s+", " ", b).strip()
        if b:
            cleaned_blocks.append(b)
    return "\n\n".join(cleaned_blocks)


def _space_double_quotes(text: str) -> str:
    """Coloca espaço fora de aspas duplas coladas em palavras ("sua"alma"")."""
    chars = list(text)
    positions = [i for i, c in enumerate(chars) if c == '"']
    if not positions:
        return text
    before = set()
    after = set()
    opening = True
    for pos in positions:
        if opening:
            if pos > 0 and not chars[pos - 1].isspace() and chars[pos - 1] not in "([{":
                before.add(pos)
        else:
            if (
                pos + 1 < len(chars)
                and not chars[pos + 1].isspace()
                and chars[pos + 1] not in ".,;:!?)]}"
            ):
                after.add(pos)
        opening = not opening
    out = []
    for i, c in enumerate(chars):
        if i in before:
            out.append(" ")
        out.append(c)
        if i in after:
            out.append(" ")
    return "".join(out)


def clean_single_line(raw: str) -> str:
    out = clean_rich_text(raw)
    if not out:
        return ""
    return re.sub(r"\s+", " ", out.replace("\n\n", " ")).strip()


# ---------------------------------------------------------------------------
# Bíblia do app
# ---------------------------------------------------------------------------

def load_bible(assets_dir: Path):
    index = json.loads((assets_dir / "index.json").read_text(encoding="utf-8"))
    order = {}
    names = {}
    testament = {}
    for i, b in enumerate(index["books"]):
        order[b["bookId"]] = i
        names[b["bookId"]] = b["name"]
        testament[b["bookId"]] = b["testament"]
    chapters: dict[str, dict[int, int]] = {}
    for b in index["books"]:
        bid = b["bookId"]
        data = json.loads((assets_dir / f"{bid}.json").read_text(encoding="utf-8"))
        chmap: dict[int, int] = {}
        for ch in data["chapters"]:
            verses = [int(v["number"]) for v in ch["verses"]]
            chmap[int(ch["number"])] = max(verses) if verses else 0
        chapters[bid] = chmap
    return order, names, testament, chapters


# ---------------------------------------------------------------------------
# Parser de referências do TSV
# ---------------------------------------------------------------------------

def parse_tsv_ref(ref: str):
    """Retorna (intro, start_ch, start_v, end_ch, end_v) ou None.

    Suporta ``intro``/``front``, ``ch:v``, ``ch:v-v``, ``ch:v-ch2:v2`` e
    listas com vírgulas (usando o mínimo/máximo sensato)."""
    s = (ref or "").strip()
    if not s:
        return None
    low = strip_accents_lower(s)
    if low in ("intro", "introduction", "front", "frontmatter", "front matter"):
        return ("intro", 0, 0, 0, 0)
    tokens = [t.strip() for t in re.split(r"[,;]", s) if t.strip()]
    if not tokens:
        return None
    # O primeiro token deveria ter capítulo:versículo.
    m = re.fullmatch(r"(\d+):([^:]+)", tokens[0])
    if not m:
        return None
    start_ch = int(m.group(1))
    rest = m.group(2).strip()
    # Separa início/fim do primeiro token (pode ser "16" ou "16-21" ou "16-2:3")
    m2 = re.fullmatch(r"(\d+)\s*[-–—]\s*(?:(\d+):)?(\d+)", rest)
    if m2:
        start_v = int(m2.group(1))
        if m2.group(2) is not None:
            end_ch = int(m2.group(2))
            end_v = int(m2.group(3))
        else:
            end_ch = start_ch
            end_v = int(m2.group(3))
    elif re.fullmatch(r"\d+", rest):
        start_v = end_v = int(rest)
        end_ch = start_ch
    else:
        return None
    # Tokens adicionais separados por vírgula: "1:10,12-14" ou "1:10, 2:1".
    for tok in tokens[1:]:
        mm = re.fullmatch(r"(?:(\d+):)?(\d+)(?:\s*[-–—]\s*(?:(\d+):)?(\d+))?", tok)
        if not mm:
            return None
        tch = int(mm.group(1)) if mm.group(1) else end_ch
        tv1 = int(mm.group(2))
        if mm.group(4) is not None:
            tech = int(mm.group(3)) if mm.group(3) else tch
            tv2 = int(mm.group(4))
        else:
            tech, tv2 = tch, tv1
        # Expande min/max global: se o trecho for anterior, pode ser outra lista.
        if (tch, tv1) < (start_ch, start_v):
            start_ch, start_v = tch, tv1
        if (tech, tv2) > (end_ch, end_v):
            end_ch, end_v = tech, tv2
    if (end_ch, end_v) < (start_ch, start_v):
        end_ch, end_v = start_ch, start_v
    return ("range", start_ch, start_v, end_ch, end_v)


def format_tsv_label(start_ch, start_v, end_ch, end_v):
    if start_ch == end_ch:
        if start_v == end_v:
            return str(start_v)
        return f"{start_v}–{end_v}"
    return f"{start_ch}:{start_v}–{end_ch}:{end_v}"


# ---------------------------------------------------------------------------
# Construção das linhas
# ---------------------------------------------------------------------------

def read_glossary(path: Path):
    data = json.loads(path.read_text(encoding="utf-8"))
    rows = []
    for item in data:
        key = str(item["termKey"]).strip()
        term = clean_single_line(str(item.get("term", "")))
        category = str(item.get("category", "")).strip()
        summary = clean_rich_text(str(item.get("summary", "")))
        body = clean_rich_text(str(item.get("historicalContext", "")))
        if not body:
            body = summary
        orig = item.get("originalWord")
        orig = str(orig).strip() if orig is not None and str(orig).strip() else None
        aliases = [str(a).strip() for a in (item.get("aliases") or []) if str(a).strip()]
        aliases_join = ",".join(aliases)
        search_text = normalize_search(" ".join([term, aliases_join, summary]))
        rows.append(
            (
                f"gl:{key}",
                "glossario",
                term,
                category,
                orig,
                summary,
                body,
                aliases_join,
                search_text,
            )
        )
    return rows


def build_tyndale(src_dir: Path, order, chapters, drops, adjustments, add_commentary):
    tsv_dir = src_dir / "src" / "BurritoTruck_pt_tsn" / "ingredients"
    if not tsv_dir.is_dir():
        raise SystemExit(f"Diretório não encontrado: {tsv_dir}")
    book_files = sorted(tsv_dir.glob("*.tsv"))
    for path in book_files:
        usfm = path.stem.upper()
        book_id = USFM_TO_BOOK.get(usfm)
        if not book_id:
            drops["tyndale_livro_desconhecido"] += 1
            continue
        with path.open("r", encoding="utf-8", newline="") as fh:
            reader = csv.DictReader(fh, delimiter="\t")
            rows = list(reader)
        if not rows:
            drops["tyndale_cabecalho_apenas"] += 1
            continue
        for raw in rows:
            ref = (raw.get("REF") or "").strip()
            parsed = parse_tsv_ref(ref)
            if not parsed:
                drops["tyndale_ref_invalida"] += 1
                continue
            kind, sch, sv, ech, ev = parsed
            body = clean_rich_text(raw.get("HREF") or "", tyndale=True)
            if not body:
                drops["tyndale_corpo_vazio"] += 1
                continue
            quote_raw = clean_single_line(raw.get("QUOTE") or "")
            quote = quote_raw or None
            if kind == "intro":
                chapters_to_emit = [(1, 0, 0)]
                label = "Introdução"
            else:
                if sch not in chapters.get(book_id, {}):
                    drops["tyndale_ref_invalida"] += 1
                    continue
                label = format_tsv_label(sch, sv, ech, ev)
                chapters_to_emit = []
                # escreve uma linha por capítulo coberto
                for ch in range(sch, ech + 1):
                    last = chapters[book_id].get(ch, 0)
                    if last <= 0:
                        drops["tyndale_ref_invalida"] += 1
                        continue
                    vs = sv if ch == sch else 1
                    ve = ev if ch == ech else last
                    if vs < 1:
                        vs = 1
                    if ve > last:
                        adjustments["tyndale_verseEnd_ajustado"] += 1
                        ve = last
                    if vs > last or ve < vs:
                        drops["tyndale_ref_invalida"] += 1
                        continue
                    chapters_to_emit.append((ch, vs, ve))
                if not chapters_to_emit:
                    continue
            for ch, vs, ve in chapters_to_emit:
                add_commentary("tyndale", book_id, ch, vs, ve, label, quote, body)


_TN_HEADING_RE = re.compile(r"(?m)^#\s+")
_TQ_HEADING_RE = re.compile(r"(?m)^#\s+")
_TN_GENERIC_RE = re.compile(r"^(?:informa|conex)", re.I)


def _is_generic_tn_heading(heading: str) -> bool:
    norm = strip_accents_lower(heading).strip()
    return bool(_TN_GENERIC_RE.match(norm))


def build_tn(src_dir: Path, order, chapters, drops, add_commentary):
    base = src_dir / "src" / "Door43-Catalog_pt-br_tn"
    if not base.is_dir():
        raise SystemExit(f"Diretório não encontrado: {base}")
    rows = []
    for book_dir in sorted(base.iterdir()):
        if not book_dir.is_dir() or len(book_dir.name) != 3:
            continue
        book_id = USFM_TO_BOOK.get(book_dir.name.upper())
        if not book_id:
            continue
        for ch_dir in sorted(book_dir.iterdir()):
            if not ch_dir.is_dir() or not ch_dir.name.isdigit():
                continue
            ch = int(ch_dir.name)
            for md in sorted(ch_dir.glob("*.md")):
                if not md.stem.isdigit():
                    continue
                verse = int(md.stem)
                text = md.read_text(encoding="utf-8")
                parts = _TN_HEADING_RE.split(text)
                if parts and not parts[0].strip():
                    parts = parts[1:]
                for sec_idx, part in enumerate(parts):
                    if not part.strip():
                        continue
                    line, sep, rest = part.partition("\n")
                    heading_raw = line.strip()
                    body_raw = rest if sep else ""
                    # "Informação geral" e afins situam a passagem, mas o
                    # título não é uma citação do versículo.
                    quote = "" if _is_generic_tn_heading(heading_raw) else clean_single_line(heading_raw)
                    body = clean_rich_text(body_raw)
                    if not body:
                        drops["tn_corpo_vazio"] += 1
                        continue
                    if quote and quote.startswith("(") and quote.endswith(")"):
                        # apenas ponteiros que não foram removidos por completo
                        if not clean_single_line(quote[1:-1]):
                            quote = ""
                    quote_val = quote or None
                    if book_id not in chapters or ch not in chapters[book_id] or not (1 <= verse <= chapters[book_id][ch]):
                        drops["tn_ref_invalida"] += 1
                        continue
                    rows.append(
                        (
                            order[book_id], ch, verse, sec_idx, book_id,
                            quote_val, body,
                        )
                    )
    rows.sort(key=lambda r: (r[0], r[1], r[2], r[3]))
    for (_, ch, verse, _, book_id, quote, body) in rows:
        add_commentary("tn", book_id, ch, verse, verse, str(verse), quote, body)


def build_tq(src_dir: Path, order, chapters, drops):
    base = src_dir / "src" / "Door43-Catalog_pt-br_tq"
    if not base.is_dir():
        raise SystemExit(f"Diretório não encontrado: {base}")
    rows = []
    for book_dir in sorted(base.iterdir()):
        if not book_dir.is_dir() or len(book_dir.name) != 3:
            continue
        book_id = USFM_TO_BOOK.get(book_dir.name.upper())
        if not book_id:
            continue
        for ch_dir in sorted(book_dir.iterdir()):
            if not ch_dir.is_dir() or not ch_dir.name.isdigit():
                continue
            ch = int(ch_dir.name)
            for md in sorted(ch_dir.glob("*.md")):
                if not md.stem.isdigit():
                    continue
                verse = int(md.stem)
                text = md.read_text(encoding="utf-8")
                parts = _TQ_HEADING_RE.split(text)
                if parts and not parts[0].strip():
                    parts = parts[1:]
                for sec_idx, part in enumerate(parts):
                    if not part.strip():
                        continue
                    line, sep, rest = part.partition("\n")
                    question = clean_single_line(line)
                    answer = clean_rich_text(rest if sep else "")
                    if not question or not answer:
                        drops["tq_vazia"] += 1
                        continue
                    if book_id not in chapters or ch not in chapters[book_id] or not (1 <= verse <= chapters[book_id][ch]):
                        drops["tq_ref_invalida"] += 1
                        continue
                    rows.append(
                        (
                            order[book_id], ch, verse, sec_idx,
                            book_id, ch, verse, question, answer,
                        )
                    )
    rows.sort(key=lambda r: (r[0], r[1], r[2], r[3]))
    return [
        (r[4], r[5], r[6], r[7], r[8])
        for r in rows
    ]


_RE_SUGGESTION = re.compile(
    r"(?im)(?:^[ \t]*(?:#+[ \t]*)?\*{0,2}[ \t]*sugest[a-zà-úç]*\s+"
    r"(?:(?:de|da|do|para|à|a)\s+)?tradu[a-zà-úç]*"
    r"|(?:^|[ \t]{2,})\*{0,2}[ \t]*sugest[a-zà-úç]*\s+"
    r"(?:(?:de|da|do|para|à|a)\s+)?tradu[a-zà-úç]*)"
    r"|^[ \t]*(?:#+[ \t]*)?\*{0,2}[ \t]*translation\s+suggestions?",
)


def _split_tw_headwords(heading: str):
    h = clean_single_line(heading)
    parts = [p.strip() for p in re.split(r"\s*,\s*|\s*;\s*|\s+ou\s+", h, flags=re.I) if p.strip()]
    if not parts:
        return "", []
    term = parts[0]
    aliases = []
    seen = {normalize_search(term)}
    for p in parts[1:]:
        k = normalize_search(p)
        if k and k not in seen:
            seen.add(k)
            aliases.append(p)
    return term, aliases


def _strip_trailing_word_data(blocks: list[str]) -> list[str]:
    """Remove blocos finais que sejam apenas dados de Strong/palavras-chave."""
    out = list(blocks)
    while out:
        b = out[-1].strip()
        low = b.lower()
        if not b:
            out.pop()
            continue
        if re.search(r"\bstrong(?:'s)?\b|\b[HG]\d{2,5}\b", b, re.I):
            out.pop()
            continue
        if re.match(r"^(?:palavras?[- ]chave|dados|concord[aâ]ncia|hebraico|grego)\s*:", low):
            out.pop()
            continue
        break
    return out


def build_tw(src_dir: Path, drops, english_skipped):
    base = src_dir / "src" / "Door43-Catalog_pt-br_tw" / "bible"
    if not base.is_dir():
        raise SystemExit(f"Diretório não encontrado: {base}")
    entries = []
    for cat in ("kt", "names", "other"):
        cat_dir = base / cat
        if not cat_dir.is_dir():
            continue
        category = TW_CATEGORY[cat]
        for md in sorted(cat_dir.glob("*.md")):
            raw = md.read_text(encoding="utf-8").replace("\r\n", "\n").replace("\r", "\n")
            lines = raw.split("\n")
            if not lines or not lines[0].startswith("#"):
                drops["tw_sem_texto"] += 1
                continue
            first = lines[0]
            heading_line = first[2:].strip() if first.startswith("# ") else first.lstrip("#").strip()
            body_text = "\n".join(lines[1:])
            # Caso corrompido em que o corpo inteiro veio na mesma linha do título.
            if len(heading_line) > 120:
                parts = re.split(r"[ ]{2,}", heading_line, maxsplit=1)
                if len(parts) == 2:
                    heading_line, inline_body = parts
                    body_text = inline_body + "\n" + body_text
            # Remove a seção de sugestões de tradução (com todas as variantes
            # de título, inclusive quando colada ao corpo ou com erros de digitação).
            m = _RE_SUGGESTION.search(body_text)
            if m:
                body_text = body_text[: m.start()]
            # Converte bullets inline remanescentes da fonte em linhas.
            body_text = re.sub(r"\s+\*[ \t]+", "\n* ", body_text)
            body_text = re.sub(r"\s+\.[ \t]+(?=[A-ZÀ-Ú])", "\n. ", body_text)
            # Bullets malformados da fonte: ".Texto" / '."Texto"' no início da linha.
            body_text = re.sub(r"(?m)^[ \t]*\.[ \t]*(?=[^\s])", "* ", body_text)
            # "Veja também: [..](..)": lista de termos em inglês, sem uso no app.
            body_text = re.sub(
                r"(?im)^[ \t]*:?[ \t]*\(?[ \t]*(?:veja também|ver também|see also)\s*:.*$",
                "",
                body_text,
            )
            body = clean_rich_text(body_text)
            blocks = [b for b in body.split("\n\n") if b.strip()]
            blocks = _strip_trailing_word_data(blocks)
            if not blocks:
                drops["tw_sem_texto"] += 1
                continue
            # Detecta resíduo em inglês no título+corpo limpo.
            term, aliases = _split_tw_headwords(heading_line)
            if not term:
                drops["tw_sem_texto"] += 1
                continue
            if looks_english(heading_line + "\n" + "\n\n".join(blocks)):
                drops["tw_ingles"] += 1
                english_skipped.append(str(md.relative_to(base)))
                continue
            term = term[0].upper() + term[1:]
            summary = blocks[0]
            if summary.startswith("• "):
                summary = summary[2:].strip()
            rest = blocks[1:]
            body_out = "\n\n".join(rest) if rest else summary
            if not summary or not body_out:
                drops["tw_sem_texto"] += 1
                continue
            aliases_join = ",".join(aliases)
            search_text = normalize_search(" ".join([term, aliases_join, summary]))
            entry_key = f"tw:{md.stem}"
            entries.append(
                (
                    entry_key,
                    "tw",
                    term,
                    category,
                    None,
                    summary,
                    body_out,
                    aliases_join,
                    search_text,
                )
            )
    return entries


# ---------------------------------------------------------------------------
# Referências cruzadas
# ---------------------------------------------------------------------------

def _parse_ob_verse(token: str):
    parts = token.strip().split(".")
    if len(parts) != 3:
        return None
    book, ch, v = parts
    if book not in OPENBIBLE_TO_BOOK:
        return None
    if not ch.isdigit() or not v.isdigit():
        return None
    return OPENBIBLE_TO_BOOK[book], int(ch), int(v)


def build_crossrefs(src_dir: Path, chapters, order, drops):
    path = src_dir / "xref" / "cross_references.txt"
    if not path.is_file():
        raise SystemExit(f"Arquivo não encontrado: {path}")
    # (book, chapter, verse) -> dict[target_tuple] = max_votes
    per_source: dict[tuple[str, int, int], dict[tuple[str, int, int, int], int]] = {}
    with path.open("r", encoding="utf-8") as fh:
        for line in fh:
            if not line or line.startswith("#") or line.startswith("From Verse"):
                continue
            parts = line.rstrip("\r\n").split("\t")
            if len(parts) != 3:
                drops["xref_linha_malformada"] += 1
                continue
            src_tok, toks, votes_s = parts
            try:
                votes = int(votes_s)
            except ValueError:
                drops["xref_linha_malformada"] += 1
                continue
            if votes <= 0:
                drops["xref_votos_nao_positivos"] += 1
                continue
            src = _parse_ob_verse(src_tok)
            if not src:
                drops["xref_origem_invalida"] += 1
                continue
            sb, sch, sv = src
            if sb not in chapters or sch not in chapters[sb] or not (1 <= sv <= chapters[sb][sch]):
                drops["xref_origem_ausente_biblia"] += 1
                continue
            if "-" in toks:
                start_s, end_s = toks.split("-", 1)
            else:
                start_s, end_s = toks, None
            start = _parse_ob_verse(start_s)
            if not start:
                drops["xref_destino_invalido"] += 1
                continue
            tb, tch, tv1 = start
            last = chapters.get(tb, {}).get(tch, 0)
            if last <= 0 or not (1 <= tv1 <= last):
                drops["xref_destino_ausente_biblia"] += 1
                continue
            tv2 = tv1
            if end_s:
                end = _parse_ob_verse(end_s)
                if end:
                    eb, ech, ev = end
                    if eb == tb and ech == tch and ev >= tv1:
                        tv2 = min(ev, last)
                        if ev > last:
                            drops["xref_destino_fim_ajustado"] += 1
                    # se cruzar capítulos/livros: mantém apenas o versículo inicial
                    else:
                        tv2 = tv1
                else:
                    # intervalo curto do tipo "Book.1.2-3" (sem livro no fim)
                    if end_s.strip().isdigit():
                        tv2 = min(int(end_s.strip()), last)
                    else:
                        drops["xref_destino_invalido"] += 1
                        continue
            target = (tb, tch, tv1, tv2)
            key = (sb, sch, sv)
            bucket = per_source.setdefault(key, {})
            prev = bucket.get(target)
            if prev is None or votes > prev:
                bucket[target] = votes

    rows = []
    for (sb, sch, sv), targets in per_source.items():
        ordered = sorted(
            targets.items(),
            key=lambda kv: (
                -kv[1],
                order[kv[0][0]],
                kv[0][1],
                kv[0][2],
                kv[0][3],
            ),
        )[:15]
        items = []
        for (tb, tch, tv1, tv2), _votes in ordered:
            if tv2 > tv1:
                items.append(f"{tb}:{tch}:{tv1}-{tv2}")
            else:
                items.append(f"{tb}:{tch}:{tv1}")
        rows.append((sb, sch, sv, ";".join(items)))
    rows.sort(key=lambda r: (order[r[0]], r[1], r[2]))
    return rows


# ---------------------------------------------------------------------------
# Banco
# ---------------------------------------------------------------------------

def create_db(out_path: Path):
    out_path.parent.mkdir(parents=True, exist_ok=True)
    for suffix in ("", "-wal", "-shm", "-journal"):
        p = Path(str(out_path) + suffix)
        if p.exists():
            p.unlink()
    conn = sqlite3.connect(str(out_path))
    conn.execute("PRAGMA page_size = 4096")
    conn.execute("PRAGMA journal_mode = DELETE")
    conn.execute("PRAGMA synchronous = OFF")
    conn.execute("BEGIN")
    for sql in SCHEMA_SQL:
        conn.execute(sql)
    conn.execute("PRAGMA user_version = 1")
    conn.commit()
    return conn


def populate(conn: sqlite3.Connection, data: dict):
    conn.executemany(
        "INSERT INTO `StudySource` (`sourceId`,`title`,`author`,`license`,`url`,`kind`) VALUES (?,?,?,?,?,?)",
        [(s["sourceId"], s["title"], s["author"], s["license"], s["url"], s["kind"]) for s in SOURCES],
    )
    conn.executemany(
        "INSERT INTO `Commentary` (`id`,`sourceId`,`bookId`,`chapter`,`verseStart`,`verseEnd`,`label`,`quote`,`body`,`searchText`) VALUES (?,?,?,?,?,?,?,?,?,?)",
        data["commentary"],
    )
    conn.executemany(
        "INSERT INTO `StudyQuestion` (`id`,`bookId`,`chapter`,`verse`,`question`,`answer`) VALUES (?,?,?,?,?,?)",
        data["questions"],
    )
    conn.executemany(
        "INSERT INTO `CrossReference` (`bookId`,`chapter`,`verse`,`refs`) VALUES (?,?,?,?)",
        data["crossrefs"],
    )
    conn.executemany(
        "INSERT INTO `DictionaryEntry` (`entryKey`,`sourceId`,`term`,`category`,`originalWord`,`summary`,`body`,`aliases`,`searchText`) VALUES (?,?,?,?,?,?,?,?,?)",
        data["dictionary"],
    )
    conn.commit()


def main(argv=None):
    parser = argparse.ArgumentParser(description="Gera study.db offline do Palavra Viva.")
    parser.add_argument("--src", required=True, help="Diretório com src/... e xref/cross_references.txt")
    parser.add_argument("--out", default="app/src/main/assets/study/study.db", help="Caminho do SQLite de saída")
    parser.add_argument("--glossary", default=None, help="Caminho do glossary.json (padrão: assets do app)")
    parser.add_argument("--bible-dir", default=None, help="Diretório app/src/main/assets/bible")
    args = parser.parse_args(argv)

    repo_root = Path(__file__).resolve().parents[2]
    src_dir = Path(args.src).resolve()
    out_path = Path(args.out)
    glossary_path = Path(args.glossary) if args.glossary else repo_root / "app" / "src" / "main" / "assets" / "study" / "glossary.json"
    bible_dir = Path(args.bible_dir) if args.bible_dir else repo_root / "app" / "src" / "main" / "assets" / "bible"

    order, names, testament, chapters = load_bible(bible_dir)
    drops = collections.Counter()
    adjustments = collections.Counter()
    english_skipped: list[str] = []

    commentary_raw = []
    seen_commentary_keys = set()

    def add_commentary(source_id, book_id, chapter, vs, ve, label, quote, body, orig_idx=None):
        search_text = normalize_search(" ".join([quote or "", body]))
        commentary_raw.append(
            (
                order[book_id], chapter, vs, ve, 0 if source_id == "tyndale" else 1,
                len(commentary_raw) if orig_idx is None else orig_idx,
                source_id, book_id, chapter, vs, ve, label, quote, body, search_text,
            )
        )

    build_tyndale(src_dir, order, chapters, drops, adjustments, add_commentary)
    build_tn(src_dir, order, chapters, drops, add_commentary)
    commentary_raw.sort(key=lambda r: (r[0], r[1], r[2], r[3], r[4], r[5]))
    commentary = []
    for i, r in enumerate(commentary_raw, start=1):
        _, _, _, _, _, _, source_id, book_id, ch, vs, ve, label, quote, body, search_text = r
        commentary.append((i, source_id, book_id, ch, vs, ve, label, quote, body, search_text))

    # Perguntas
    qrows = build_tq(src_dir, order, chapters, drops)
    questions = []
    for i, (book_id, ch, verse, question, answer) in enumerate(qrows, start=1):
        questions.append((i, book_id, ch, verse, question, answer))

    # Referências cruzadas
    xrefs = build_crossrefs(src_dir, chapters, order, drops)

    # Dicionário: tradução de palavras + glossário
    tw_entries = build_tw(src_dir, drops, english_skipped)
    gl_entries = read_glossary(glossary_path)
    dictionary = sorted(
        tw_entries + gl_entries,
        key=lambda e: (e[1], normalize_search(e[2]), e[0]),
    )

    if len(commentary) != len(commentary_raw):
        raise RuntimeError("contagem inesperada de comentários")
    # garante chaves únicas no dicionário
    if len({e[0] for e in dictionary}) != len(dictionary):
        raise RuntimeError("entryKey duplicada no dicionário")

    conn = create_db(out_path)
    try:
        populate(
            conn,
            {
                "commentary": commentary,
                "questions": questions,
                "crossrefs": xrefs,
                "dictionary": dictionary,
            },
        )
        conn.execute("PRAGMA journal_mode = DELETE")
        conn.execute("VACUUM")
        conn.commit()
    finally:
        conn.close()
    # Remove qualquer arquivo auxiliar que porventura tenha sobrado.
    for suffix in ("-wal", "-shm", "-journal"):
        p = Path(str(out_path) + suffix)
        if p.exists():
            p.unlink()

    # Relatório
    by_source_commentary = collections.Counter(r[1] for r in commentary)
    dict_by_source = collections.Counter(e[1] for e in dictionary)
    tyndale_books = {r[2] for r in commentary if r[1] == "tyndale"}
    no_tyndale = [bid for bid in order if bid not in tyndale_books]
    print(f"Gerado: {out_path} ({out_path.stat().st_size} bytes)")
    print(
        "Linhas: "
        f"StudySource={len(SOURCES)} Commentary={len(commentary)} "
        f"StudyQuestion={len(questions)} CrossReference={len(xrefs)} "
        f"DictionaryEntry={len(dictionary)}"
    )
    print("Commentary por fonte: " + ", ".join(f"{s['sourceId']}={by_source_commentary[s['sourceId']]}" for s in SOURCES if s["kind"] == "COMMENTARY"))
    print("DictionaryEntry por fonte: " + ", ".join(f"{s['sourceId']}={dict_by_source[s['sourceId']]}" for s in SOURCES if s["kind"] == "DICTIONARY"))
    print("StudyQuestion (tq)=" + str(len(questions)))
    print("CrossReference (openbible)=" + str(len(xrefs)))
    if drops:
        print("Descartados/ignorados: " + "; ".join(f"{k}={v}" for k, v in sorted(drops.items())))
    if adjustments:
        print("Ajustes: " + "; ".join(f"{k}={v}" for k, v in sorted(adjustments.items())))
    print("Livros sem comentário Tyndale (" + str(len(no_tyndale)) + "): " + ", ".join(no_tyndale))
    if english_skipped:
        print("tw ignorados por estarem em inglês: " + ", ".join(english_skipped))
    else:
        print("tw ignorados por estarem em inglês: 0")


if __name__ == "__main__":
    main()
