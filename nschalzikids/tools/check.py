"""Periksa semua channel bawaan + cari video anak yang legal diunduh (lisensi bebas / domain publik)."""
import json, re, sys, urllib.error, urllib.parse, urllib.request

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
        try:
            _, _, lb = get("https://www.youtube.com/feeds/videos.xml?playlist_id=UULF" + cid[2:])
            long_n = lb.decode("utf-8", "ignore").count("<entry>")
        except Exception as e:
            long_n = f"ERR {e}"
        vids = re.findall(r"<yt:videoId>([^<]+)</yt:videoId>", lb.decode("utf-8", "ignore") if isinstance(long_n, int) else xml)[:3]
        emb = []
        for v in vids:
            try:
                c, _, _ = get("https://www.youtube.com/oembed?format=json&url=https://www.youtube.com/watch?v=" + v)
                emb.append("ok")
            except urllib.error.HTTPError as he:
                emb.append(str(he.code))
            except Exception:
                emb.append("err")
        status += f"long={long_n} embed={','.join(emb)} "
        print(f"{'OK  ' if n - shorts > 0 else 'WARN'}  | {cat:12} | {name:40} | {cid} | feed='{ch.group(1) if ch else ''}' "
              f"page='{real}' videos={n} shorts={shorts} {status}")
    except Exception as e:
        print(f"FAIL  | {cat:12} | {name:40} | {cid or '@' + handle} | {e}")

print()
print("=" * 70)
print("CATALOG CHECK (catalog.json)")
print("=" * 70)
for it in json.load(open("app/src/main/assets/catalog.json", encoding="utf-8")):
    try:
        code, h, _ = get(it["url"], head=True, timeout=30)
        print(f"{'OK  ' if code == 200 and (h.get('Content-Type','').startswith('video') or 'octet' in h.get('Content-Type','')) else 'WARN'} | "
              f"{it['t']} | {code} | {h.get('Content-Type')} | {int(h.get('Content-Length', 0) or 0) // 1048576}MB")
    except Exception as e:
        print(f"FAIL | {it['t']} | {e}")

print()
print("=" * 70)
print("MORE CANDIDATES")
print("=" * 70)

def archive(q, rows=12):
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

archive('mediatype:movies AND licenseurl:*creativecommons* AND creator:"ChildPathshala" AND (title:kindergarten OR title:"grade 1")', 20)
archive('mediatype:movies AND licenseurl:*creativecommons* AND (subject:"islamic kids" OR subject:"anak muslim" OR subject:"nasyid anak" OR subject:"kisah nabi")')
archive('mediatype:movies AND licenseurl:*creativecommons* AND (subject:"craft" OR subject:"crafts") AND (subject:"kids" OR subject:"children")')

for q in ["space place kids", "kids science", "solar system for kids", "earth science kids"]:
    try:
        _, _, body = get("https://images-api.nasa.gov/search?q=%s&media_type=video" % urllib.parse.quote(q))
        for it in json.loads(body)["collection"]["items"][:8]:
            d = it["data"][0]
            try:
                _, _, cb = get(it["href"])
                mp4s = sorted([x for x in json.loads(cb) if x.endswith("~mobile.mp4") or x.endswith("~small.mp4")])
                print(f"NASA | q={q} | {d.get('title')} | {d.get('description', '')[:90]!r} | {mp4s[0] if mp4s else '-'}")
            except Exception as e:
                print("NASA ITEM ERR", e)
    except Exception as e:
        print("NASA ERR", e)
