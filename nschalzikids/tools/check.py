"""Periksa semua channel bawaan + cari video anak yang legal diunduh (lisensi bebas / domain publik)."""
import json, re, sys, urllib.parse, urllib.request

UA = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0 Safari/537.36"

def get(url, timeout=20, head=False):
    req = urllib.request.Request(url, headers={"User-Agent": UA, "Accept-Language": "en-US,en;q=0.8",
                                               "Cookie": "CONSENT=YES+1; SOCS=CAI"}, method="HEAD" if head else "GET")
    with urllib.request.urlopen(req, timeout=timeout) as r:
        return r.status, r.headers, (b"" if head else r.read())

src = open("app/src/main/java/com/nschalzi/kids/MainActivity.java", encoding="utf-8").read()
presets = re.findall(r'\{"([^"]*)", "[^"]*", "([^"]*)", "([^"]*)", "([^"]*)", "([^"]*)"\}', src)

print("=" * 70)
print("CHANNEL CHECK")
print("=" * 70)
for cat, name, handle, cid, lang in presets:
    status = ""
    real = ""
    try:
        if handle:
            _, _, body = get("https://www.youtube.com/@" + urllib.parse.quote(handle))
            html = body.decode("utf-8", "ignore")
            m = re.search(r'<link rel="canonical" href="https://www\.youtube\.com/channel/(UC[\w-]{22})"', html) \
                or re.search(r'"externalId":"(UC[\w-]{22})"', html)
            t = re.search(r'<meta property="og:title" content="([^"]*)"', html)
            real = t.group(1) if t else ""
            hid = m.group(1) if m else ""
            if cid and hid and hid != cid:
                status += f"HANDLE->{hid} (beda dari ID {cid}) "
            if not cid:
                cid = hid
        if not cid:
            print(f"FAIL  | {cat:12} | {name:40} | handle @{handle} tidak ditemukan")
            continue
        code, _, body = get("https://www.youtube.com/feeds/videos.xml?channel_id=" + cid)
        xml = body.decode("utf-8", "ignore")
        n = xml.count("<entry>")
        shorts = xml.count("/shorts/")
        ch = re.search(r"<title>([^<]*)</title>", xml)
        print(f"{'OK  ' if n - shorts > 0 else 'WARN'}  | {cat:12} | {name:40} | {cid} | feed='{ch.group(1) if ch else ''}' "
              f"page='{real}' videos={n} shorts={shorts} {status}")
    except Exception as e:
        print(f"FAIL  | {cat:12} | {name:40} | {cid or '@' + handle} | {e}")

print()
print("=" * 70)
print("FREE / PUBLIC-DOMAIN KIDS VIDEOS (kandidat unduhan)")
print("=" * 70)

def commons(q, limit=12):
    api = ("https://commons.wikimedia.org/w/api.php?action=query&format=json&generator=search&gsrnamespace=6"
           "&gsrlimit=%d&gsrsearch=%s&prop=imageinfo&iiprop=url|size|mime|extmetadata" % (limit, urllib.parse.quote(q)))
    try:
        _, _, body = get(api)
        pages = json.loads(body).get("query", {}).get("pages", {})
        for p in pages.values():
            ii = (p.get("imageinfo") or [{}])[0]
            if not ii.get("mime", "").startswith("video"):
                continue
            meta = ii.get("extmetadata", {})
            lic = meta.get("LicenseShortName", {}).get("value", "?")
            print(f"COMMONS | q={q!r} | {p['title']} | {ii.get('size', 0) // 1048576}MB | {lic} | {ii.get('url')}")
    except Exception as e:
        print("COMMONS ERR", q, e)

for q in ["filetype:video children animation education", "filetype:video kids learning alphabet",
          "filetype:video counting numbers children", "filetype:video Arabic alphabet", "filetype:video origami tutorial",
          "filetype:video paper craft how to", "filetype:video animals for kids", "filetype:video solar system animation",
          "filetype:video Big Buck Bunny", "filetype:video nursery rhyme"]:
    commons(q)

def archive(q, rows=10):
    url = ("https://archive.org/advancedsearch.php?q=%s&fl[]=identifier&fl[]=title&fl[]=licenseurl&rows=%d&output=json"
           % (urllib.parse.quote(q), rows))
    try:
        _, _, body = get(url, timeout=30)
        for d in json.loads(body)["response"]["docs"]:
            ident = d["identifier"]
            try:
                _, _, mb = get("https://archive.org/metadata/" + ident, timeout=30)
                files = json.loads(mb).get("files", [])
                mp4 = [f for f in files if f.get("name", "").lower().endswith(".mp4")]
                mp4.sort(key=lambda f: int(f.get("size", 0) or 0))
                if mp4:
                    f = mp4[0]
                    print(f"ARCHIVE | {d.get('title')} | {int(f.get('size', 0) or 0) // 1048576}MB | {d.get('licenseurl', 'PD?')} | "
                          f"https://archive.org/download/{ident}/{urllib.parse.quote(f['name'])}")
            except Exception as e:
                print("ARCHIVE META ERR", ident, e)
    except Exception as e:
        print("ARCHIVE ERR", q, e)

archive('mediatype:movies AND licenseurl:*creativecommons* AND (subject:"children" OR subject:"kids") AND (subject:"education" OR subject:"educational")')
archive('mediatype:movies AND licenseurl:*creativecommons* AND subject:"origami"')
archive('mediatype:movies AND licenseurl:*creativecommons* AND (subject:"arabic alphabet" OR subject:"hijaiyah")')

for u in ["https://download.blender.org/peach/bigbuckbunny_movies/BigBuckBunny_320x180.mp4",
          "https://download.blender.org/peach/bigbuckbunny_movies/big_buck_bunny_480p_h264.mov"]:
    try:
        code, h, _ = get(u, head=True)
        print(f"BLENDER | {code} | {h.get('Content-Type')} | {int(h.get('Content-Length', 0)) // 1048576}MB | {u}")
    except Exception as e:
        print("BLENDER ERR", u, e)

try:
    _, _, body = get("https://images-api.nasa.gov/search?q=%s&media_type=video" % urllib.parse.quote("kids science"))
    for it in json.loads(body)["collection"]["items"][:12]:
        d = it["data"][0]
        try:
            _, _, cb = get(it["href"])
            mp4s = sorted([x for x in json.loads(cb) if x.endswith("~mobile.mp4") or x.endswith("~small.mp4")])
            print(f"NASA | {d.get('title')} | {mp4s[0] if mp4s else '-'}")
        except Exception as e:
            print("NASA ITEM ERR", e)
except Exception as e:
    print("NASA ERR", e)
