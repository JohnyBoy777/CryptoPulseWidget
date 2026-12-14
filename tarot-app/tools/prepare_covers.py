#!/usr/bin/env python3
"""Bundle compressed, instantly visible deck covers. Failures are nonfatal; online thumbnails remain fallback."""
import concurrent.futures
import io
import os
import urllib.request
from PIL import Image, ImageOps

BASE="https://raw.githubusercontent.com/mixvlad/TarotCards/main/tarot/"
SOURCES={
 "rws":"https://upload.wikimedia.org/wikipedia/commons/8/88/RWS_Tarot_02_High_Priestess.jpg",
 "marseille":BASE+"marseille/720px/02_La_Papesse.png",
 "soimoi":BASE+"soimoi/720px/02_High_Priestess.jpg",
 "sola":BASE+"sola-busca/720px/02.jpg",
 "etteilla":BASE+"etteilla/720px/01_Etteilla.jpg",
 "vieville":BASE+"vieville/720px/02_La_Papesse.jpg",
 "visconti":BASE+"visconti-sforza/720px/02_High_Priestess.jpg",
 "wirth":BASE+"oswald-wirth/720px/02_La_Papesse.jpg",
 "nouveau":BASE+"tarot-nouveau/720px/02_Atout.jpg",
}
DEST="tarot-app/src/main/assets/covers"
os.makedirs(DEST,exist_ok=True)
def process(item):
    key,url=item
    try:
        req=urllib.request.Request(url,headers={"User-Agent":"TarotAtlas-Android/0.6 (deck preview)"})
        with urllib.request.urlopen(req,timeout=22) as r:
            raw=r.read(8000000)
        img=Image.open(io.BytesIO(raw)).convert("RGB")
        img.thumbnail((350,460),Image.Resampling.LANCZOS)
        p=os.path.join(DEST,key+".webp")
        img.save(p,"WEBP",quality=78,method=4)
        return key,os.path.getsize(p)
    except Exception as e:
        return key,str(e)
with concurrent.futures.ThreadPoolExecutor(max_workers=5) as pool:
    print("Covers:",list(pool.map(process,SOURCES.items())))
