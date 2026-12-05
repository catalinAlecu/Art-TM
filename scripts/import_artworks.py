import os
import re
from pathlib import Path
import openpyxl
import psycopg
from dotenv import load_dotenv
from psycopg.types.json import Jsonb

load_dotenv()

DATA_DIR = Path(__file__).resolve().parent.parent / "data"
URL_RE = re.compile(r"https?://\S+|www\.\S+")

# (filename, sheet_name, collection_tag, header_row_1_based)
SOURCES = [
    ("ArtTM_date_pt_app_RO_si_EN.xlsx", "Arta contemporana", "arta_contemporana", 3),
    ("ArtTM_data_public_art ISTORIE LOCALA.xlsx", "Timisoara istorica", "istorie_locala", 5),
    ("ArtTM_data_public_art MEMORIALUL REVOLUTIEI.xlsx", "Memorialul Revolutiei", "memorialul_revolutiei", 3),
]


def clean(val: object) -> str | None:
    if val is None:
        return None
    if isinstance(val, float) and val.is_integer():
        return str(int(val))
    text = str(val).strip()
    return text or None


def split_items(val: object) -> list[str]:
    text = clean(val)
    if not text:
        return []
    sep = "\n" if "\n" in text else ","
    return [item.strip() for item in text.split(sep) if item.strip()]


def parse_web_links(val: object) -> list[str]:
    text = clean(val)
    if not text:
        return []
    links: list[str] = []
    for line in text.splitlines():
        line = line.strip()
        if not line:
            continue
        urls = [u.strip("(),;") for u in URL_RE.findall(line)]
        links.extend(urls if urls else [line])  # keeps book references intact
    return links


def parse_coord(val: object, low: float, high: float) -> float | None:
    if val is None:
        return None
    try:
        num = float(val) if isinstance(val, (int, float)) else float(str(val).strip().replace(",", "."))
        return num if low <= num <= high else None
    except ValueError:
        return None


def read_sheet(path: Path, sheet_name: str, header_row: int) -> list[dict[str, object]]:
    wb = openpyxl.load_workbook(path, read_only=True, data_only=True)
    try:
        ws = wb[sheet_name]
        it = ws.iter_rows(values_only=True)
        for _ in range(header_row - 1):
            next(it)
        headers = [("" if h is None else str(h).strip()) for h in next(it)]
        rows: list[dict[str, object]] = []
        for values in it:
            if not any(v is not None and str(v).strip() for v in values):
                continue
            rows.append({headers[i]: values[i] for i in range(min(len(headers), len(values))) if headers[i]})
        return rows
    finally:
        wb.close()


def build_en(row: dict[str, object]) -> dict[str, str]:
    fields = {
        "type": clean(row.get("Type")),
        "title": clean(row.get("Title")),
        "year": clean(row.get("Year")),
        "material": clean(row.get("Medium")),
        "dimensions": clean(row.get("Dimensions")),
        "context": clean(row.get("Context")),
        "address": clean(row.get("Location")),
        "entry_type": clean(row.get("Entrance")),
        "accessibility": clean(row.get("Accessibility")),
        "public_transport": clean(row.get("Public transportation")),
        "description": clean(row.get("Description")),
        "artist_bio": clean(row.get("Author bio")),
    }
    return {k: v for k, v in fields.items() if v is not None}


def load_records() -> list[dict[str, object]]:
    en_rows = read_sheet(DATA_DIR / "ArtTM_date_pt_app_RO_si_EN.xlsx", "EN", 1)
    by_key: dict[tuple[str, str], dict[str, object]] = {}

    for filename, sheet, collection, header_row in SOURCES:
        for pos, row in enumerate(read_sheet(DATA_DIR / filename, sheet, header_row)):
            title = clean(row.get("nume"))
            if not title:
                continue
            artist = clean(row.get("autor"))
            key = (title.lower(), (artist or "").lower())

            # Merge duplicates across files (e.g. Crucificare) into one row with multiple collections
            if key in by_key:
                cols = by_key[key]["collections"]
                if collection not in cols:
                    cols.append(collection)
                continue

            lat = parse_coord(row.get("locatie GPS Latitudine") or row.get("locatie GPS L"), -90, 90)
            lng = parse_coord(row.get("locatie GPS longitudine") or row.get("locatie GPS l"), -180, 180)
            en = build_en(en_rows[pos]) if collection == "arta_contemporana" and pos < len(en_rows) else None

            by_key[key] = {
                "collections": [collection],
                "type": clean(row.get("Tip")),
                "title": title,
                "artist": artist,
                "year": clean(row.get("an")),
                "material": clean(row.get("material")),
                "dimensions": clean(row.get("dimensiuni")),
                "context": clean(row.get("context")),
                "lat": lat,
                "lng": lng,
                "address": clean(row.get("locatie/strada nr")),
                "location_code": clean(row.get("locatie/cod")),
                "entry_type": clean(row.get("intrare")),
                "accessibility": clean(row.get("accesabilitate")),
                "public_transport": clean(row.get("transport public")),
                "web_links": parse_web_links(row.get("info web (autor/lucrare)")),
                "description": clean(row.get("Descriere (300-500caractere)")),
                "artist_bio": clean(row.get("bio autor")),
                "video_url": clean(row.get("video")),
                "en": en or None,
                "images": split_items(row.get("imagini")),
                "captions": split_items(row.get("titluri imagini")),
            }

    return list(by_key.values())


def main() -> None:
    # shortcut: not idempotent on re-run; truncate public.artworks cascade before re-importing
    records = load_records()
    missing_images: list[str] = []

    with psycopg.connect(os.environ["PYTHON_DATABASE_URL"], prepare_threshold=None) as conn:
        with conn.cursor() as cur:
            # Match CSV/Excel filenames against exact names in Storage (.jpg / .JPG / .jpeg)
            cur.execute("select name from storage.objects where bucket_id = 'artworks'")
            storage_names = [r[0] for r in cur.fetchall()]
            exact = set(storage_names)
            by_lower = {n.lower(): n for n in storage_names}
            by_stem = {Path(n).stem.lower(): n for n in storage_names}

            for rec in records:
                cur.execute(
                    """
                    insert into public.artworks (
                        collections, type, title, artist, year, material, dimensions, context,
                        location, address, location_code, entry_type, accessibility,
                        public_transport, web_links, description, artist_bio, video_url, en
                    )
                    values (
                               %s, %s, %s, %s, %s, %s, %s, %s,
                               st_setsrid(st_makepoint(%s::double precision, %s::double precision), 4326)::geography,
                               %s, %s, %s, %s, %s, %s, %s, %s, %s, %s
                           )
                        returning id
                    """,
                    (
                        rec["collections"],
                        rec["type"],
                        rec["title"],
                        rec["artist"],
                        rec["year"],
                        rec["material"],
                        rec["dimensions"],
                        rec["context"],
                        rec["lng"],  # PostGIS expects (lng, lat)
                        rec["lat"],
                        rec["address"],
                        rec["location_code"],
                        rec["entry_type"],
                        rec["accessibility"],
                        rec["public_transport"],
                        rec["web_links"],
                        rec["description"],
                        rec["artist_bio"],
                        rec["video_url"],
                        Jsonb(rec["en"]) if rec["en"] else None,
                    ),
                )
                artwork_id = cur.fetchone()[0]

                images = rec["images"]
                captions = rec["captions"]
                for order, raw_img in enumerate(images):
                    image_path = (
                        raw_img
                        if raw_img in exact
                        else by_lower.get(raw_img.lower())
                             or by_stem.get(Path(raw_img).stem.lower())
                    )
                    if image_path is None:
                        missing_images.append(f"{rec['title']}: {raw_img}")
                        image_path = raw_img

                    caption = captions[order] if order < len(captions) else None
                    cur.execute(
                        """
                        insert into public.artwork_images (artwork_id, image_path, caption, sort_order)
                        values (%s, %s, %s, %s)
                        """,
                        (artwork_id, image_path, caption, order),
                    )

            # self-check: verify DB totals match parsed records
            cur.execute("select count(*), count(location), count(en) from public.artworks")
            total_art, with_gps, with_en = cur.fetchone()
            cur.execute("select count(*) from public.artwork_images")
            total_img = cur.fetchone()[0]

    assert total_art == len(records), f"Expected {len(records)} artworks, got {total_art}"
    print(f"OK -> artworks: {total_art} (with GPS: {with_gps}, with EN: {with_en}) | images: {total_img}")
    if missing_images:
        print(f"Missing in Storage ({len(missing_images)}):")
        for msg in missing_images:
            print("  -", msg)


if __name__ == "__main__":
    main()