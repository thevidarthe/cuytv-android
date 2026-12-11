import csv, hashlib, io, re, sys, zipfile
from pathlib import Path
from PIL import Image
apk, table, target = map(Path, sys.argv[1:])
mapping = {}
for line in table.read_text(encoding="utf-8-sig").splitlines():
    match = re.search(r"resource 0x[\da-f]+ (\S+)",line)
    if match:
        resource = match[1]
    match = re.search(r"\(([^)]*)\) \(file\) (res/\S+\.png) type=PNG",line)
    if match:
        mapping.setdefault(match[2], []).append((resource,match[1]))
with zipfile.ZipFile(apk) as archive, target.open("w",encoding="utf-8",newline="") as output:
    data = csv.writer(output)
    data.writerow(["archivo","recurso","configuracion","ancho","alto","bytes","sha256"])
    for entry in sorted(archive.namelist()):
        if not entry.lower().endswith(".png"):
            continue
        payload = archive.read(entry)
        with Image.open(io.BytesIO(payload)) as image:
            image.load()
            width,height=image.size
        refs=mapping.get(entry,[])
        data.writerow([entry,";".join(x[0] for x in refs),";".join(x[1] for x in refs),width,height,len(payload),hashlib.sha256(payload).hexdigest()])
