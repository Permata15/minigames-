"""Ambil 1 video panjang terbaru dari setiap channel bawaan (untuk uji pemutaran di emulator)."""
import re, urllib.request
src = open("app/src/main/java/com/nschalzi/kids/MainActivity.java", encoding="utf-8").read()
UA = {"User-Agent": "Mozilla/5.0", "Cookie": "CONSENT=YES+1; SOCS=CAI"}
def get(u):
    return urllib.request.urlopen(urllib.request.Request(u, headers=UA), timeout=20).read().decode("utf-8", "ignore")
for cat, name, handle, cid, lang in re.findall(r'\{"([^"]*)", "[^"]*", "([^"]*)", "([^"]*)", "([^"]*)", "([^"]*)"\}', src):
    try:
        if not cid:
            m = re.search(r'"externalId":"(UC[\w-]{22})"', get("https://www.youtube.com/@" + handle))
            cid = m.group(1) if m else ""
        xml = get("https://www.youtube.com/feeds/videos.xml?playlist_id=UULF" + cid[2:])
        ids = re.findall(r"<yt:videoId>([^<]+)</yt:videoId>", xml)
        if ids:
            print(ids[0], name.replace(" ", "_"))
    except Exception as e:
        print("#", name, e)
