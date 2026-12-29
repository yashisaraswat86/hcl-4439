"""Fail closed on private config and common literal credential patterns; never print values."""
from pathlib import Path
import re, sys, zipfile
ROOT = Path(__file__).resolve().parents[1]
EXCLUDE = {".git","node_modules","target","dist",".idea",".vscode","uploads","logs","__pycache__"}
PRIVATE = re.compile(r"(?i)^(?:\.env(?:\..*)?|.*\.(?:pem|key|p12|jks|pfx|sqlite3?|db|zip|jar|class))$")
SIGNATURES = [
    re.compile(rb"(?:AKIA|ASIA)[A-Z0-9]{16}"),
    re.compile(rb"AIza[0-9A-Za-z_-]{35}"),
    re.compile(rb"-----BEGIN (?:[A-Z ]+ )?PRIVATE KEY-----"),
    re.compile(rb"github_pat_[A-Za-z0-9_]{40,}|gh[pousr]_[A-Za-z0-9]{30,}"),
    re.compile(rb"(?im)^[ \t]*(?:AWS_SECRET_ACCESS_KEY|JWT_SECRET|DB_PASSWORD|MYSQL_ROOT_PASSWORD|SMTP_PASSWORD|GEMINI_API_KEY|NOTIFICATION_INTERNAL_TOKEN)[ \t]*=[ \t]*(?![A-Za-z0-9_-]*(?:replace|change|your|example|placeholder))[^\s$#]{12,}[ \t]*$")
]
def allowed(name):
    return Path(name).name in {".env.example", ".env.deploy.example"}
def inspect(name, data):
    if (PRIVATE.match(Path(name).name) and not allowed(name)):
        return "private/generated file"
    if any(p.search(data) for p in SIGNATURES):
        return "credential-like value"
    return None
def main():
    failures=[]
    count=0
    if len(sys.argv)>1:
        with zipfile.ZipFile(sys.argv[1]) as z:
            for name in z.namelist():
                if name.endswith("/"): continue
                count+=1
                reason=inspect(name,z.read(name))
                if reason: failures.append((name,reason))
    else:
        for f in ROOT.rglob("*"):
            if not f.is_file() or EXCLUDE.intersection(f.relative_to(ROOT).parts): continue
            if f==ROOT/".env": continue # local-only, never packaged
            count+=1
            reason=inspect(str(f.relative_to(ROOT)),f.read_bytes())
            if reason: failures.append((str(f.relative_to(ROOT)),reason))
    for n,r in failures: print(f"FLAG {n}: {r}")
    print(f"Scanned {count} files; {len(failures)} flagged")
    return bool(failures)
if __name__=="__main__": sys.exit(main())
