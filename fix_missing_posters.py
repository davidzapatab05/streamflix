import json, os, urllib.request, urllib.parse

pdir = r'c:\Users\David Zapata\Desktop\proyecto\streamflix-frontend\public\posters'
cat_path = r'c:\Users\David Zapata\Desktop\proyecto\streamflix-recommender\data\movies_catalog.json'
cat = json.load(open(cat_path, encoding='utf-8'))

ALT_TITLES = {
    "Your Name.": "Kimi no na wa",
    "WALL-E": "WALL·E",
    "It": "It",
    "Mission: Impossible - Fallout": "Mission: Impossible - Fallout",
    "Spider-Man: Into the Spider-Verse": "Spider-Man: Into the Spider-Verse",
    "Howl's Moving Castle": "Howl's Moving Castle",
}

for m in cat:
    f = os.path.join(pdir, f"{m['id']}.jpg")
    if not os.path.exists(f):
        print("Missing:", m["id"], m["title"])
        search_t = ALT_TITLES.get(m["title"], m["title"])
        q = urllib.parse.urlencode({"t": search_t, "apikey": "trilogy"})
        try:
            with urllib.request.urlopen(f"https://www.omdbapi.com/?{q}", timeout=8) as r:
                info = json.loads(r.read().decode("utf-8"))
            purl = info.get("Poster", "")
            if purl.startswith("http"):
                req = urllib.request.Request(purl, headers={"User-Agent": "Mozilla/5.0"})
                with urllib.request.urlopen(req, timeout=10) as ir:
                    open(f, "wb").write(ir.read())
                m["posterUrl"] = f"/posters/{m['id']}.jpg"
                print("  Fixed:", m["id"], m["title"])
        except Exception as e:
            print("  Still failed:", m["id"], e)

json.dump(cat, open(cat_path, "w", encoding="utf-8"), ensure_ascii=False, indent=2)
print("Total posters on disk:", len(os.listdir(pdir)))
