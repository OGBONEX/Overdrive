import hashlib, json, os, re, secrets, sqlite3, tempfile, uuid
from datetime import datetime, timedelta, timezone
from pathlib import Path
from contextlib import contextmanager
from typing import Iterator
from fastapi import FastAPI, Depends, File, Header, HTTPException, UploadFile, status
from pydantic import BaseModel, Field
from argon2 import PasswordHasher
from argon2.exceptions import VerifyMismatchError
from PIL import Image, UnidentifiedImageError
from io import BytesIO
from fastapi.responses import FileResponse

DATA=Path(os.getenv("OVERDRIVE_DATA_DIR","./data")).resolve()
FILES=DATA/"players"; DB=DATA/"overdrive.sqlite3"
DATA.mkdir(parents=True,exist_ok=True); FILES.mkdir(parents=True,exist_ok=True)
MAX_BYTES=1_000_000; TTL=timedelta(days=30)
HASHER=PasswordHasher(time_cost=3,memory_cost=65536,parallelism=2)
app=FastAPI(title="OverDrive Player Service",version="0.1.0")

@contextmanager
def db() -> Iterator[sqlite3.Connection]:
    c=sqlite3.connect(DB,timeout=15); c.row_factory=sqlite3.Row
    try:
        c.execute("PRAGMA foreign_keys=ON"); yield c; c.commit()
    finally: c.close()

with db() as c:
    c.execute("PRAGMA journal_mode=WAL")
    c.executescript("""
    CREATE TABLE IF NOT EXISTS players(id TEXT PRIMARY KEY,username TEXT NOT NULL COLLATE NOCASE UNIQUE,password_hash TEXT NOT NULL,created_at TEXT NOT NULL);
    CREATE TABLE IF NOT EXISTS sessions(token_hash TEXT PRIMARY KEY,player_id TEXT NOT NULL REFERENCES players(id) ON DELETE CASCADE,expires_at TEXT NOT NULL);
    CREATE TABLE IF NOT EXISTS server_tickets(ticket_hash TEXT PRIMARY KEY,player_id TEXT NOT NULL REFERENCES players(id) ON DELETE CASCADE,expires_at TEXT NOT NULL);
    """)

class Credentials(BaseModel):
    username:str=Field(min_length=3,max_length=16)
    password:str=Field(min_length=12,max_length=128)
class Login(BaseModel):
    username:str=Field(min_length=3,max_length=16)
    password:str=Field(min_length=1,max_length=128)

class TicketData(BaseModel):
    ticket:str=Field(min_length=40,max_length=200)

def digest(t:str)->str: return hashlib.sha256(t.encode()).hexdigest()
def profile(p:sqlite3.Row)->dict:
    folder=FILES/p["id"]
    return {"id":p["id"],"username":p["username"],"createdAt":p["created_at"],
            "hasSkin":(folder/"skin.png").is_file(),"hasCape":(folder/"cape.png").is_file()}
def auth(authorization:str|None=Header(default=None))->sqlite3.Row:
    if not authorization or not authorization.startswith("Bearer "): raise HTTPException(401,"Sign in required.")
    token=authorization[7:].strip()
    if len(token)<40 or len(token)>200: raise HTTPException(401,"Invalid session.")
    with db() as c:
        p=c.execute("SELECT p.* FROM players p JOIN sessions s ON p.id=s.player_id WHERE s.token_hash=? AND s.expires_at>?",
                    (digest(token),datetime.now(timezone.utc).isoformat())).fetchone()
    if p is None: raise HTTPException(401,"Session expired or invalid.")
    return p
def issue(pid:str)->dict:
    token=secrets.token_urlsafe(48); expires=datetime.now(timezone.utc)+TTL
    with db() as c:
        c.execute("DELETE FROM sessions WHERE expires_at<=?",(datetime.now(timezone.utc).isoformat(),))
        c.execute("INSERT INTO sessions VALUES(?,?,?)",(digest(token),pid,expires.isoformat()))
    return {"accessToken":token,"expiresAt":expires.isoformat()}

@app.get("/health")
def health(): return {"status":"ok"}
@app.post("/v1/accounts",status_code=201)
def register(data:Credentials):
    name=data.username.strip()
    if not re.fullmatch(r"[A-Za-z0-9_]{3,16}",name): raise HTTPException(422,"Username must be 3–16 letters, numbers or underscores.")
    pid=str(uuid.uuid4()); created=datetime.now(timezone.utc).isoformat()
    try:
        with db() as c: c.execute("INSERT INTO players VALUES(?,?,?,?)",(pid,name,HASHER.hash(data.password),created))
    except sqlite3.IntegrityError: raise HTTPException(409,"That OverDrive username is already taken.")
    return {"player":{"id":pid,"username":name,"createdAt":created},**issue(pid)}
@app.post("/v1/sessions")
def login(data:Login):
    with db() as c: p=c.execute("SELECT * FROM players WHERE username=? COLLATE NOCASE",(data.username.strip(),)).fetchone()
    if p is None: raise HTTPException(401,"Username or password is incorrect.")
    try: HASHER.verify(p["password_hash"],data.password)
    except VerifyMismatchError: raise HTTPException(401,"Username or password is incorrect.")
    if HASHER.check_needs_rehash(p["password_hash"]):
        with db() as c: c.execute("UPDATE players SET password_hash=? WHERE id=?",(HASHER.hash(data.password),p["id"]))
    return {"player":profile(p),**issue(p["id"])}
@app.get("/v1/me")
def me(p:sqlite3.Row=Depends(auth)): return {"player":profile(p)}
@app.delete("/v1/sessions/current",status_code=204)
def logout(p:sqlite3.Row=Depends(auth),authorization:str|None=Header(default=None)) -> None:
    with db() as c: c.execute("DELETE FROM sessions WHERE token_hash=? AND player_id=?",(digest(authorization[7:].strip()),p["id"]))
@app.post("/v1/me/{kind}",status_code=204)
def upload(kind:str,file:UploadFile=File(...),p:sqlite3.Row=Depends(auth)) -> None:
    if kind not in ("skin","cape"): raise HTTPException(404,"Unknown image type.")
    if file.content_type not in ("image/png","application/octet-stream"): raise HTTPException(415,"PNG files only.")
    raw=file.file.read(MAX_BYTES+1)
    if not raw or len(raw)>MAX_BYTES: raise HTTPException(413,"PNG must be no larger than 1 MB.")
    try:
        with Image.open(BytesIO(raw)) as im: im.verify()
        with Image.open(BytesIO(raw)) as im:
            ok=im.format=="PNG" and ((kind=="skin" and im.size in ((64,64),(64,32))) or (kind=="cape" and im.size==(64,32)))
    except (UnidentifiedImageError,OSError): ok=False
    if not ok: raise HTTPException(422,f"Invalid {kind} PNG dimensions.")
    folder=FILES/p["id"]; folder.mkdir(parents=True,exist_ok=True)
    fd,tmp=tempfile.mkstemp(dir=folder,prefix=".upload-")
    try:
        with os.fdopen(fd,"wb") as out: out.write(raw); out.flush(); os.fsync(out.fileno())
        os.replace(tmp,folder/f"{kind}.png")
    finally:
        if os.path.exists(tmp): os.unlink(tmp)
@app.delete("/v1/me/{kind}",status_code=204)
def remove(kind:str,p:sqlite3.Row=Depends(auth)) -> None:
    if kind not in ("skin","cape"): raise HTTPException(404,"Unknown image type.")
    (FILES/p["id"]/f"{kind}.png").unlink(missing_ok=True)
@app.get("/v1/players/{player_id}")
def get_player(player_id:str):
    try: pid=str(uuid.UUID(player_id))
    except ValueError: raise HTTPException(404,"Player not found.")
    with db() as c: p=c.execute("SELECT id,username,created_at FROM players WHERE id=?",(pid,)).fetchone()
    if p is None: raise HTTPException(404,"Player not found.")
    return profile(p)
@app.get("/v1/players/{player_id}/{kind}")
def get_image(player_id:str,kind:str):
    if kind not in ("skin","cape"): raise HTTPException(404,"Image not found.")
    try: pid=str(uuid.UUID(player_id))
    except ValueError: raise HTTPException(404,"Player not found.")
    path=FILES/pid/f"{kind}.png"
    if not path.is_file(): raise HTTPException(404,f"No {kind} uploaded.")
    return FileResponse(path,media_type="image/png")


@app.post("/v1/server-tickets")
def create_server_ticket(p:sqlite3.Row=Depends(auth)):
    """Issue a one-use, 60-second ticket for the optional Minecraft server bridge."""
    ticket=secrets.token_urlsafe(48)
    expires=datetime.now(timezone.utc)+timedelta(seconds=60)
    with db() as c:
        c.execute("DELETE FROM server_tickets WHERE expires_at<=?",(datetime.now(timezone.utc).isoformat(),))
        c.execute("INSERT INTO server_tickets VALUES(?,?,?)",(digest(ticket),p["id"],expires.isoformat()))
    return {"ticket":ticket,"expiresAt":expires.isoformat()}

@app.post("/v1/server-tickets/consume")
def consume_server_ticket(data:TicketData):
    """Consume a one-time ticket. The ticket is a short-lived bearer credential."""
    now=datetime.now(timezone.utc).isoformat()
    with db() as c:
        c.execute("BEGIN IMMEDIATE")
        row=c.execute("SELECT p.* FROM server_tickets t JOIN players p ON p.id=t.player_id WHERE t.ticket_hash=? AND t.expires_at>?",
                      (digest(data.ticket),now)).fetchone()
        if row is None:
            raise HTTPException(401,"Ticket expired, invalid, or already used.")
        c.execute("DELETE FROM server_tickets WHERE ticket_hash=?",(digest(data.ticket),))
    return {"player":profile(row)}

def build_release_manifest(releases:list,checksum_text:str)->dict:
    """Parse a GitHub release and its SHA256SUMS.txt into a verified update feed."""
    supported=("windows-x64","windows-arm64","macos-intel-x64","macos-arm64","linux-x64","linux-arm64")
    checksums={}
    for line in checksum_text.splitlines():
        parts=line.strip().split()
        if len(parts)>=2 and re.fullmatch(r"[a-fA-F0-9]{64}",parts[0]):
            checksums[parts[-1].lstrip("*")]=parts[0].lower()
    for release in releases:
        if release.get("draft"): continue
        assets={item.get("name"):item for item in release.get("assets",[])}
        if "SHA256SUMS.txt" not in assets: continue
        version=str(release.get("tag_name","")).removeprefix("v")
        if not re.fullmatch(r"[0-9A-Za-z.+_-]{1,64}",version): continue
        downloads={}
        for platform in supported:
            filename=f"AstraX-{version}-{platform}-update.zip"
            asset=assets.get(filename); digest=checksums.get(filename)
            url=asset.get("browser_download_url","") if asset else ""
            if url.startswith("https://github.com/OGBONEX/Overdrive/releases/download/") and digest:
                downloads[platform]={"downloadUrl":url,"sha256":digest}
        if downloads:
            return {"version":version,"notes":str(release.get("body") or "A new AstraX launcher version is available.")[:4000],"downloads":downloads}
    raise HTTPException(503,"No AstraX release with verified platform update packages is available yet.")

def release_download_manifest()->dict:
    import urllib.request
    api="https://api.github.com/repos/OGBONEX/Overdrive/releases?per_page=10"
    request=urllib.request.Request(api,headers={"Accept":"application/vnd.github+json","User-Agent":"AstraX-Launcher-Update-Feed","X-GitHub-Api-Version":"2022-11-28"})
    with urllib.request.urlopen(request,timeout=8) as response:
        releases=json.loads(response.read().decode("utf-8"))
    for release in releases:
        assets={item.get("name"):item for item in release.get("assets",[])}
        checksum=assets.get("SHA256SUMS.txt")
        if not checksum: continue
        url=checksum.get("browser_download_url","")
        if not url.startswith("https://github.com/OGBONEX/Overdrive/releases/download/"): continue
        req=urllib.request.Request(url,headers={"User-Agent":"AstraX-Launcher-Update-Feed"})
        with urllib.request.urlopen(req,timeout=8) as response:
            text=response.read(256_000).decode("utf-8")
        return build_release_manifest([release],text)
    raise HTTPException(503,"No AstraX release with verified platform update packages is available yet.")

@app.get("/v1/launcher/latest")
def launcher_latest():
    """Return configured packages or discover the newest verified GitHub release."""
    version=os.getenv("OVERDRIVE_LAUNCHER_VERSION","").strip()
    url=os.getenv("OVERDRIVE_LAUNCHER_URL","").strip()
    sha=os.getenv("OVERDRIVE_LAUNCHER_SHA256","").strip().lower()
    notes=os.getenv("OVERDRIVE_LAUNCHER_NOTES","A new AstraX launcher version is available.")
    downloads={}
    raw=os.getenv("OVERDRIVE_LAUNCHER_DOWNLOADS","").strip()
    if raw:
        try: configured=json.loads(raw)
        except json.JSONDecodeError: raise HTTPException(503,"Launcher platform download configuration is invalid JSON.")
        if not isinstance(configured,dict): raise HTTPException(503,"Launcher platform downloads must be a JSON object.")
        supported=("windows-x64","windows-arm64","macos-intel-x64","macos-arm64","linux-x64","linux-arm64")
        for platform,item in configured.items():
            if platform not in supported or not isinstance(item,dict): raise HTTPException(503,"Launcher platform download entry is invalid.")
            package_url=str(item.get("downloadUrl","")).strip(); package_sha=str(item.get("sha256","")).strip().lower()
            if not package_url.startswith("https://") or not re.fullmatch(r"[a-f0-9]{64}",package_sha): raise HTTPException(503,f"Invalid HTTPS URL or SHA-256 for {platform}.")
            downloads[platform]={"downloadUrl":package_url,"sha256":package_sha}
    legacy_valid=bool(url and re.fullmatch(r"[a-f0-9]{64}",sha))
    if legacy_valid and not url.startswith("https://"): raise HTTPException(503,"Launcher update downloads must use HTTPS.")
    if version and (legacy_valid or downloads):
        result={"version":version,"notes":notes}
        if legacy_valid: result.update({"downloadUrl":url,"sha256":sha})
        if downloads: result["downloads"]=downloads
        return result
    try: return release_download_manifest()
    except HTTPException: raise
    except Exception as ex: raise HTTPException(503,"Could not retrieve the latest verified AstraX GitHub release.") from ex
