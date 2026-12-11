import json
import os
import time
import urllib.parse
import urllib.request

MOVIES_SPEC = [
    # Ciencia Ficcion (10)
    (1,  "Interstellar", "Ciencia Ficción", "Ópera Espacial", 2014),
    (2,  "Blade Runner 2049", "Ciencia Ficción", "Cyberpunk", 2017),
    (3,  "Inception", "Ciencia Ficción", "Cyberpunk", 2010),
    (4,  "The Matrix", "Ciencia Ficción", "Cyberpunk", 1999),
    (5,  "Dune", "Ciencia Ficción", "Ópera Espacial", 2021),
    (6,  "Arrival", "Ciencia Ficción", "Ópera Espacial", 2016),
    (7,  "Ex Machina", "Ciencia Ficción", "Cyberpunk", 2014),
    (8,  "The Martian", "Ciencia Ficción", "Ópera Espacial", 2015),
    (9,  "Gravity", "Ciencia Ficción", "Ópera Espacial", 2013),
    (10, "Minority Report", "Ciencia Ficción", "Cyberpunk", 2002),
    # Accion (10)
    (11, "The Dark Knight", "Acción", "Superhéroes", 2008),
    (12, "Mad Max: Fury Road", "Acción", "Supervivencia", 2015),
    (13, "John Wick", "Acción", "Espionaje", 2014),
    (14, "Gladiator", "Acción", "Épica", 2000),
    (15, "Top Gun: Maverick", "Acción", "Espionaje", 2022),
    (16, "Casino Royale", "Acción", "Espionaje", 2006),
    (17, "Skyfall", "Acción", "Espionaje", 2012),
    (18, "Die Hard", "Acción", "Supervivencia", 1988),
    (19, "The Bourne Identity", "Acción", "Espionaje", 2002),
    (20, "Mission: Impossible - Fallout", "Acción", "Espionaje", 2018),
    # Drama (10)
    (21, "Oppenheimer", "Drama", "Histórico", 2023),
    (22, "Parasite", "Drama", "Psicológico", 2019),
    (23, "The Godfather", "Drama", "Crimen", 1972),
    (24, "The Shawshank Redemption", "Drama", "Histórico", 1994),
    (25, "Whiplash", "Drama", "Psicológico", 2014),
    (26, "La La Land", "Drama", "Romance", 2016),
    (27, "Fight Club", "Drama", "Psicológico", 1999),
    (28, "Forrest Gump", "Drama", "Histórico", 1994),
    (29, "Goodfellas", "Drama", "Crimen", 1990),
    (30, "Shutter Island", "Drama", "Psicológico", 2010),
    # Comedia (10)
    (31, "The Grand Budapest Hotel", "Comedia", "Sátira", 2014),
    (32, "Knives Out", "Comedia", "Misterio", 2019),
    (33, "The Truman Show", "Comedia", "Sátira", 1998),
    (34, "Superbad", "Comedia", "Juvenil", 2007),
    (35, "Back to the Future", "Comedia", "Aventura", 1985),
    (36, "Groundhog Day", "Comedia", "Sátira", 1993),
    (37, "Shaun of the Dead", "Comedia", "Sátira", 2004),
    (38, "The Hangover", "Comedia", "Juvenil", 2009),
    (39, "Scott Pilgrim vs. the World", "Comedia", "Juvenil", 2010),
    (40, "Palm Springs", "Comedia", "Romance", 2020),
    # Terror (10)
    (41, "Get Out", "Terror", "Psicológico", 2017),
    (42, "The Shining", "Terror", "Psicológico", 1980),
    (43, "Hereditary", "Terror", "Sobrenatural", 2018),
    (44, "A Quiet Place", "Terror", "Supervivencia", 2018),
    (45, "Alien", "Terror", "Supervivencia", 1979),
    (46, "The Conjuring", "Terror", "Sobrenatural", 2013),
    (47, "Psycho", "Terror", "Psicológico", 1960),
    (48, "Scream", "Terror", "Slasher", 1996),
    (49, "It", "Terror", "Sobrenatural", 2017),
    (50, "The Exorcist", "Terror", "Sobrenatural", 1973),
    # Animacion (10)
    (51, "Spirited Away", "Animación", "Anime", 2001),
    (52, "Spider-Man: Into the Spider-Verse", "Animación", "Aventura", 2018),
    (53, "Your Name.", "Animación", "Anime", 2016),
    (54, "Coco", "Animación", "Familiar", 2017),
    (55, "WALL-E", "Animación", "Familiar", 2008),
    (56, "Toy Story", "Animación", "Familiar", 1995),
    (57, "Ratatouille", "Animación", "Familiar", 2007),
    (58, "Up", "Animación", "Familiar", 2009),
    (59, "Howl's Moving Castle", "Animación", "Anime", 2004),
    (60, "Inside Out", "Animación", "Familiar", 2015),
]

POSTERS_DIR = r"c:\Users\David Zapata\Desktop\proyecto\streamflix-frontend\public\posters"
CATALOG_OUT = r"c:\Users\David Zapata\Desktop\proyecto\streamflix-recommender\data\movies_catalog.json"
os.makedirs(POSTERS_DIR, exist_ok=True)
os.makedirs(os.path.dirname(CATALOG_OUT), exist_ok=True)

catalog = []
ok_posters = 0

for mid, title, genre, subgenre, year in MOVIES_SPEC:
    q = urllib.parse.urlencode({"t": title, "y": year, "apikey": "trilogy"})
    url = f"https://www.omdbapi.com/?{q}"
    info = {}
    try:
        req = urllib.request.Request(url, headers={"User-Agent": "StreamFlix/1.0"})
        with urllib.request.urlopen(req, timeout=8) as r:
            info = json.loads(r.read().decode("utf-8"))
    except Exception as e:
        print(f"[WARN] OMDb failed for {title}: {e}")

    poster_url = info.get("Poster", "")
    local_poster = f"/posters/{mid}.jpg"
    poster_file = os.path.join(POSTERS_DIR, f"{mid}.jpg")

    if poster_url and poster_url.startswith("http"):
        try:
            req_img = urllib.request.Request(poster_url, headers={"User-Agent": "Mozilla/5.0"})
            with urllib.request.urlopen(req_img, timeout=10) as img_r:
                img_bytes = img_r.read()
                if len(img_bytes) > 3000:
                    with open(poster_file, "wb") as f:
                        f.write(img_bytes)
                    ok_posters += 1
        except Exception as e:
            print(f"[WARN] Poster download failed for {title}: {e}")

    runtime_str = info.get("Runtime", "120 min").split(" ")[0]
    duration = int(runtime_str) if runtime_str.isdigit() else 120
    try:
        imdb_rating = float(info.get("imdbRating", "8.0"))
        avg_rating = round(max(3.5, min(5.0, imdb_rating / 2.0)), 2)
    except Exception:
        avg_rating = 4.3

    director = info.get("Director", "Director Internacional").split(",")[0].strip()
    rated = info.get("Rated", "PG-13")
    if rated in ("N/A", ""):
        rated = "PG-13"
    plot = info.get("Plot", "")
    if plot in ("N/A", ""):
        plot = f"Película destacada de {genre} ({subgenre}) dirigida por {director}."

    actors = [a.strip() for a in info.get("Actors", "").split(",") if a.strip() and a.strip() != "N/A"][:2]
    tags = [genre.lower(), subgenre.lower()] + [a.lower() for a in actors]

    catalog.append({
        "id": mid,
        "title": info.get("Title", title) if info.get("Response") == "True" else title,
        "primaryGenre": genre,
        "subGenre": subgenre,
        "director": director,
        "releaseYear": year,
        "durationMinutes": duration,
        "ageRating": rated,
        "language": "Inglés / Español",
        "popularityScore": round(min(0.99, 0.72 + (avg_rating - 3.5) * 0.18), 2),
        "averageRating": avg_rating,
        "tags": tags,
        "synopsis": plot,
        "posterUrl": local_poster if os.path.exists(poster_file) else poster_url,
    })

with open(CATALOG_OUT, "w", encoding="utf-8") as f:
    json.dump(catalog, f, ensure_ascii=False, indent=2)

print(f"Done! Catalog entries: {len(catalog)} | Local posters downloaded: {ok_posters}/60")
