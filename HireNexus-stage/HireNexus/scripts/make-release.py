from pathlib import Path
import sys, zipfile, subprocess
r=Path(__file__).resolve().parents[1]
sys.path.insert(0,str(r/"scripts"))
from importlib import import_module
scanner=import_module("secret-check")
out=Path(sys.argv[1]).resolve()
excluded=scanner.EXCLUDE
out.parent.mkdir(parents=True,exist_ok=True)
with zipfile.ZipFile(out,"w",zipfile.ZIP_DEFLATED,compresslevel=9) as z:
    for p in sorted(r.rglob("*")):
        rel=p.relative_to(r)
        if not p.is_file() or p.is_symlink() or p==out or excluded.intersection(rel.parts): continue
        if scanner.PRIVATE.match(p.name) and not scanner.allowed(p.name): continue
        if p.suffix.lower() in {".log",".pdf",".csv",".bak",".pyc",".iml"}: continue
        z.write(p,"HireNexus/"+rel.as_posix())
with zipfile.ZipFile(out) as z:
    if z.testzip(): raise SystemExit("CRC error")
if subprocess.call([sys.executable,str(r/"scripts/secret-check.py"),str(out)]):
    out.unlink()
    raise SystemExit("Release blocked by secret scan")
print("Created",out.name)
